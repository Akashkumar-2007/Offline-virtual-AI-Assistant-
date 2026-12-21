package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.getSystemService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AikoDatabase
import com.example.data.AppTab
import com.example.data.CharacterModelInfo
import com.example.data.CharacterModelKind
import com.example.data.ChatEntity
import com.example.data.ChatRepository
import com.example.data.CustomModelRepository
import com.example.data.DanceStyle
import com.example.data.Emotion
import com.example.data.HardwareTelemetry
import com.example.data.IntentPrediction
import com.example.data.ModelImportState
import com.example.data.PowerProfile
import com.example.data.QuantBenchmarkResult
import com.example.data.QuantPrecision
import com.example.data.SpritePoseSlot
import com.example.data.SynthState
import com.example.data.UserProfileEntity
import com.example.data.Viseme
import com.example.engine.BrainAction
import com.example.engine.BuiltInAnime3DBuilder
import com.example.engine.HardwareMonitor
import com.example.engine.Model3DAsset
import com.example.engine.Model3DParser
import com.example.engine.OfflinePersonaBrain
import com.example.engine.SingingSynthEngine
import com.example.engine.SongCatalog
import com.example.engine.VoiceController
import com.example.engine.VoiceUiState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val activeTab: AppTab = AppTab.STAGE,
    val emotion: Emotion = Emotion.HAPPY,
    val subtitle: String = "Hi! I am Aiko. Talk, tap my head, or pick a song to hear me sing offline.",
    val activeViseme: Viseme = Viseme.SMILE,
    val activeAudioAmp: Float = 0f,
    val patTriggerId: Int = 0,
    val precision: QuantPrecision = QuantPrecision.INT8,
    val powerProfile: PowerProfile = PowerProfile.BALANCED_T760,
    val idleDropEnabled: Boolean = true,
    val particlesEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val ttsPitchScale: Float = 1.0f,
    val ttsRateScale: Float = 1.0f,
    val lastPrediction: IntentPrediction? = null,
    val benchmarks: List<QuantBenchmarkResult> = emptyList(),
    val isBenchmarking: Boolean = false,
    val danceStyle: DanceStyle = DanceStyle.IDOL_POP,
    val synth: SynthState = SynthState(),
    val voice: VoiceUiState = VoiceUiState(),
    val telemetry: HardwareTelemetry = HardwareTelemetry(),
    val profile: UserProfileEntity = UserProfileEntity(),
    val messages: List<ChatEntity> = emptyList(),
    val draftText: String = "",
    val micPermissionDeniedNotice: Boolean = false,
    val models: List<CharacterModelInfo> = listOf(CharacterModelInfo.builtIn2D, CharacterModelInfo.builtIn3D),
    val activeModelId: String = CharacterModelInfo.BUILTIN_2D_ID,
    val active3DAsset: Model3DAsset? = null,
    val custom2DIdleBitmap: Bitmap? = null,
    val custom2DWalkBitmap: Bitmap? = null,
    val custom2DSingBitmap: Bitmap? = null,
    val outline3DEnabled: Boolean = true,
    val autoWalk3DEnabled: Boolean = true,
    val resetCameraToken: Int = 0,
    val importState: ModelImportState = ModelImportState()
) {
    val activeModel: CharacterModelInfo
        get() = models.firstOrNull { it.id == activeModelId } ?: CharacterModelInfo.builtIn2D
}

class AikoViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AikoDatabase.getInstance(application)
    private val repository = ChatRepository(db.chatDao())
    private val modelRepository = CustomModelRepository(application)
    private val brain = OfflinePersonaBrain()
    private val synthEngine = SingingSynthEngine()
    private val hardwareMonitor = HardwareMonitor(application)
    private var cachedBuiltIn3D: Model3DAsset? = null

    private val voiceController = VoiceController(
        context = application,
        scope = viewModelScope,
        onFinalTranscript = { spoken -> handleUserMessage(spoken) }
    )

    private val _localState = MutableStateFlow(
        MainUiState(
            powerProfile = if (hardwareMonitor.isT760Detected) PowerProfile.BALANCED_T760 else PowerProfile.BALANCED_T760
        )
    )

    @Volatile
    private var lastInteractionMs: Long = System.currentTimeMillis()

    @Volatile
    private var measuredFps: Float = 60f

    @Volatile
    private var measuredFrameMs: Float = 16.6f

    private var lastPatEmotionResetJob: kotlinx.coroutines.Job? = null

    val uiState: StateFlow<MainUiState> = combine(
        _localState,
        synthEngine.state,
        voiceController.state,
        repository.messages,
        repository.profile
    ) { local, synth, voice, messages, profile ->
        val effectiveEmotion = if (synth.isPlaying) Emotion.SINGING else local.emotion
        val effectiveViseme = when {
            synth.isPlaying -> synth.activeViseme
            voice.isSpeaking -> voice.speechViseme
            else -> if (effectiveEmotion == Emotion.HAPPY || effectiveEmotion == Emotion.EXCITED) Viseme.SMILE else Viseme.CLOSED
        }
        val effectiveAmp = when {
            synth.isPlaying -> synth.vocalAmplitude
            voice.isSpeaking -> voice.speechAmplitude
            voice.isListening -> voice.micRmsLevel
            else -> 0f
        }
        val activeSubtitle = when {
            synth.isPlaying && synth.activeLyric.isNotBlank() -> "♪ ${synth.activeLyric}"
            voice.isListening && voice.partialTranscript.isNotBlank() -> "“${voice.partialTranscript}”"
            else -> local.subtitle
        }
        val effectiveDance = if (synth.isPlaying) synth.danceStyle else local.danceStyle

        local.copy(
            emotion = effectiveEmotion,
            subtitle = activeSubtitle,
            activeViseme = effectiveViseme,
            activeAudioAmp = effectiveAmp,
            danceStyle = effectiveDance,
            synth = synth,
            voice = voice,
            messages = messages,
            profile = profile ?: UserProfileEntity()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        // Seed initial greeting once if DB is empty
        viewModelScope.launch(Dispatchers.IO) {
            val profile = repository.getProfile()
            if (profile.totalInteractions == 0) {
                repository.addMessage(
                    isUser = false,
                    text = "Hi! I am Aiko. I run completely offline with low-latency quantized inference, singing synthesis, and procedural dancing.",
                    emotion = Emotion.HAPPY,
                    intent = "GREETING",
                    latencyMicros = 0L,
                    precision = QuantPrecision.INT8
                )
            }
            val initialBench = brain.getBenchmarkResults()
            val allModels = modelRepository.loadAllModels()
            val savedId = modelRepository.getActiveModelId().let { id ->
                if (allModels.any { it.id == id }) id else CharacterModelInfo.BUILTIN_2D_ID
            }
            _localState.value = _localState.value.copy(
                benchmarks = initialBench,
                models = allModels,
                activeModelId = savedId
            )
            loadModelPayload(allModels.firstOrNull { it.id == savedId } ?: CharacterModelInfo.builtIn2D)
        }

        // Low-overhead hardware telemetry + adaptive FPS governor loop (polls every 1.6s)
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val local = _localState.value
                val synthPlaying = synthEngine.state.value.isPlaying
                val voiceState = voiceController.state.value
                val idleForMs = System.currentTimeMillis() - lastInteractionMs

                val isIdle = local.idleDropEnabled &&
                    !synthPlaying &&
                    !voiceState.isSpeaking &&
                    !voiceState.isListening &&
                    idleForMs > 7_000L

                val targetFps = when {
                    synthPlaying || voiceState.isSpeaking -> local.powerProfile.activeFpsCap
                    voiceState.isListening -> local.powerProfile.listeningFpsCap
                    isIdle -> local.powerProfile.idleFpsCap
                    else -> local.powerProfile.activeFpsCap
                }

                val snap = hardwareMonitor.snapshot(
                    measuredFps = measuredFps,
                    frameTimeMs = measuredFrameMs,
                    targetFps = targetFps,
                    isIdleThrottled = isIdle
                )

                val nextEmotion = if (isIdle && !synthPlaying && local.emotion == Emotion.NEUTRAL && idleForMs > 22_000L) {
                    Emotion.SLEEPY
                } else {
                    local.emotion
                }

                _localState.value = local.copy(
                    telemetry = snap,
                    emotion = nextEmotion
                )
                delay(1_600L)
            }
        }
    }

    private fun markInteraction() {
        lastInteractionMs = System.currentTimeMillis()
        if (_localState.value.emotion == Emotion.SLEEPY) {
            _localState.value = _localState.value.copy(emotion = Emotion.HAPPY)
        }
    }

    fun selectTab(tab: AppTab) {
        markInteraction()
        _localState.value = _localState.value.copy(activeTab = tab)
    }

    fun updateDraftText(value: String) {
        markInteraction()
        _localState.value = _localState.value.copy(draftText = value)
    }

    fun sendDraftMessage() {
        val text = _localState.value.draftText.trim()
        if (text.isEmpty()) return
        _localState.value = _localState.value.copy(draftText = "")
        handleUserMessage(text)
    }

    fun handleUserMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        markInteraction()

        val precision = _localState.value.precision
        val userName = uiState.value.profile.userName
        val isSinging = synthEngine.state.value.isPlaying

        viewModelScope.launch {
            repository.addMessage(isUser = true, text = text, emotion = Emotion.NEUTRAL, precision = precision)

            val reply = withContext(Dispatchers.Default) {
                brain.respond(
                    userText = text,
                    currentUserName = userName,
                    precision = precision,
                    isSinging = isSinging
                )
            }

            repository.recordInteraction(
                userNameUpdate = reply.extractedUserName,
                affectionDelta = reply.affectionDelta
            )
            repository.addMessage(
                isUser = false,
                text = reply.text,
                emotion = reply.emotion,
                intent = reply.prediction.intent,
                latencyMicros = reply.prediction.latencyMicros,
                precision = reply.prediction.precision
            )

            _localState.value = _localState.value.copy(
                emotion = reply.emotion,
                subtitle = reply.text,
                lastPrediction = reply.prediction
            )

            when (val action = reply.action) {
                is BrainAction.PlaySong -> {
                    val track = if (action.songId != null) SongCatalog.byId(action.songId) else SongCatalog.tracks.first()
                    playSong(track.id)
                }
                is BrainAction.StopSong -> {
                    stopSong()
                    voiceController.speak(reply.text, reply.emotion)
                }
                is BrainAction.ChangeDance -> {
                    setDanceStyle(action.style)
                    voiceController.speak(reply.text, reply.emotion)
                }
                BrainAction.None -> {
                    voiceController.speak(reply.text, reply.emotion)
                }
            }
        }
    }

    fun onHeadPat() {
        markInteraction()
        triggerLightHaptic()
        val nextPat = _localState.value.patTriggerId + 1
        val line = listOf(
            "Hehe, thanks for the headpat!",
            "Yay! That makes me feel super cheerful.",
            "Oh! Warm headpats boost my sparkle level."
        ).random()
        _localState.value = _localState.value.copy(
            patTriggerId = nextPat,
            emotion = Emotion.SHY,
            subtitle = line
        )
        if (!synthEngine.state.value.isPlaying) {
            voiceController.speak(line, Emotion.SHY)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordInteraction(affectionDelta = 2)
        }
        lastPatEmotionResetJob?.cancel()
        lastPatEmotionResetJob = viewModelScope.launch {
            delay(3200L)
            if (!synthEngine.state.value.isPlaying && _localState.value.emotion == Emotion.SHY) {
                _localState.value = _localState.value.copy(emotion = Emotion.HAPPY)
            }
        }
    }

    fun onFaceTap() {
        markInteraction()
        triggerLightHaptic()
        val playful = listOf(Emotion.WINK, Emotion.SURPRISED, Emotion.EXCITED).random()
        val line = when (playful) {
            Emotion.WINK -> "Boop! Caught you smiling!"
            Emotion.SURPRISED -> "Eep! Sneaky cheek poke!"
            else -> "Hey, want to hear me sing a tune?"
        }
        _localState.value = _localState.value.copy(emotion = playful, subtitle = line)
        if (!synthEngine.state.value.isPlaying) {
            voiceController.speak(line, playful)
        }
    }

    fun playSong(songId: String) {
        markInteraction()
        voiceController.stopSpeaking()
        val track = SongCatalog.byId(songId)
        _localState.value = _localState.value.copy(
            danceStyle = track.danceStyle,
            emotion = Emotion.SINGING,
            subtitle = "♪ Singing ${track.title} (${track.bpm} BPM)"
        )
        synthEngine.play(track, danceOverride = track.danceStyle)
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveFavoriteSong(songId)
        }
    }

    fun stopSong() {
        markInteraction()
        synthEngine.stop()
        _localState.value = _localState.value.copy(
            emotion = Emotion.HAPPY,
            subtitle = "Paused the stage track. Ready to chat again!"
        )
    }

    fun setDanceStyle(style: DanceStyle) {
        markInteraction()
        _localState.value = _localState.value.copy(danceStyle = style)
        synthEngine.setDanceOverride(style)
    }

    fun toggleMicListening() {
        markInteraction()
        if (voiceController.state.value.isListening) {
            voiceController.stopListening()
        } else {
            if (synthEngine.state.value.isPlaying) stopSong()
            voiceController.startListening()
        }
    }

    fun setMicPermissionDenied(denied: Boolean) {
        _localState.value = _localState.value.copy(micPermissionDeniedNotice = denied)
    }

    fun toggleTts() {
        markInteraction()
        val next = !_localState.value.ttsEnabled
        voiceController.voiceEnabled = next
        if (!next) voiceController.stopSpeaking()
        _localState.value = _localState.value.copy(ttsEnabled = next)
    }

    fun setTtsPitch(scale: Float) {
        voiceController.pitchScale = scale
        _localState.value = _localState.value.copy(ttsPitchScale = scale)
    }

    fun setTtsRate(scale: Float) {
        voiceController.rateScale = scale
        _localState.value = _localState.value.copy(ttsRateScale = scale)
    }

    fun testVoice() {
        markInteraction()
        stopSong()
        val line = "Voice check complete! Running offline with expressive pitch control."
        _localState.value = _localState.value.copy(emotion = Emotion.HAPPY, subtitle = line)
        voiceController.speak(line, Emotion.HAPPY)
    }

    fun setPrecision(precision: QuantPrecision) {
        markInteraction()
        _localState.value = _localState.value.copy(precision = precision)
        runQuantBenchmark()
    }

    fun setPowerProfile(profile: PowerProfile) {
        markInteraction()
        _localState.value = _localState.value.copy(
            powerProfile = profile,
            particlesEnabled = profile.particlesEnabled
        )
    }

    fun toggleIdleDrop() {
        markInteraction()
        _localState.value = _localState.value.copy(idleDropEnabled = !_localState.value.idleDropEnabled)
    }

    fun toggleParticles() {
        markInteraction()
        _localState.value = _localState.value.copy(particlesEnabled = !_localState.value.particlesEnabled)
    }

    fun runQuantBenchmark() {
        if (_localState.value.isBenchmarking) return
        _localState.value = _localState.value.copy(isBenchmarking = true)
        viewModelScope.launch(Dispatchers.Default) {
            val results = brain.getBenchmarkResults()
            _localState.value = _localState.value.copy(
                benchmarks = results,
                isBenchmarking = false
            )
        }
    }

    fun clearChatHistory() {
        markInteraction()
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAll()
        }
    }

    fun selectModel(modelId: String) {
        markInteraction()
        val target = _localState.value.models.firstOrNull { it.id == modelId } ?: return
        modelRepository.setActiveModelId(target.id)
        _localState.value = _localState.value.copy(
            activeModelId = target.id,
            subtitle = if (target.is3D) {
                "Loaded ${target.name} in 3D! Drag to orbit 360° or pinch to zoom."
            } else {
                "Switched to ${target.name}! Tap the floor to walk or pat my head."
            }
        )
        viewModelScope.launch(Dispatchers.IO) {
            loadModelPayload(target)
        }
    }

    fun quickToggle2D3D() {
        val current = _localState.value.activeModel
        if (current.is3D) {
            selectModel(CharacterModelInfo.BUILTIN_2D_ID)
        } else {
            selectModel(CharacterModelInfo.BUILTIN_3D_ID)
        }
    }

    fun import3DUri(uri: Uri) {
        markInteraction()
        _localState.value = _localState.value.copy(
            importState = ModelImportState(isImporting = true, message = "Parsing 3D model offline…")
        )
        viewModelScope.launch(Dispatchers.IO) {
            val res = modelRepository.import3DModel(uri)
            val all = modelRepository.loadAllModels()
            res.onSuccess { info ->
                modelRepository.setActiveModelId(info.id)
                _localState.value = _localState.value.copy(
                    models = all,
                    activeModelId = info.id,
                    importState = ModelImportState(
                        isImporting = false,
                        message = "Imported ${info.name} (${info.triangleCount} tris). Ready on Stage!",
                        isError = false
                    ),
                    subtitle = "Loaded ${info.name} (${info.kind.formatBadge})! Drag to orbit 360°."
                )
                loadModelPayload(info)
            }.onFailure { err ->
                _localState.value = _localState.value.copy(
                    models = all,
                    importState = ModelImportState(
                        isImporting = false,
                        message = err.message ?: "Failed to parse 3D model.",
                        isError = true
                    )
                )
            }
        }
    }

    fun import2DUri(uri: Uri) {
        markInteraction()
        _localState.value = _localState.value.copy(
            importState = ModelImportState(isImporting = true, message = "Importing 2D sprite offline…")
        )
        viewModelScope.launch(Dispatchers.IO) {
            val res = modelRepository.import2DModel(uri)
            val all = modelRepository.loadAllModels()
            res.onSuccess { info ->
                modelRepository.setActiveModelId(info.id)
                _localState.value = _localState.value.copy(
                    models = all,
                    activeModelId = info.id,
                    importState = ModelImportState(
                        isImporting = false,
                        message = "Imported ${info.name}. You can add optional Walk & Sing poses too!",
                        isError = false
                    ),
                    subtitle = "Switched to ${info.name}!"
                )
                loadModelPayload(info)
            }.onFailure { err ->
                _localState.value = _localState.value.copy(
                    models = all,
                    importState = ModelImportState(
                        isImporting = false,
                        message = err.message ?: "Failed to import image.",
                        isError = true
                    )
                )
            }
        }
    }

    fun update2DPose(modelId: String, slot: SpritePoseSlot, uri: Uri) {
        markInteraction()
        _localState.value = _localState.value.copy(
            importState = ModelImportState(isImporting = true, message = "Saving ${slot.name.lowercase()} pose…")
        )
        viewModelScope.launch(Dispatchers.IO) {
            val res = modelRepository.update2DPoseSlot(modelId, slot, uri)
            val all = modelRepository.loadAllModels()
            res.onSuccess { updated ->
                _localState.value = _localState.value.copy(
                    models = all,
                    importState = ModelImportState(
                        isImporting = false,
                        message = "Saved ${slot.name.lowercase()} pose for ${updated.name}.",
                        isError = false
                    )
                )
                if (_localState.value.activeModelId == updated.id) {
                    loadModelPayload(updated)
                }
            }.onFailure { err ->
                _localState.value = _localState.value.copy(
                    importState = ModelImportState(
                        isImporting = false,
                        message = err.message ?: "Could not save pose image.",
                        isError = true
                    )
                )
            }
        }
    }

    fun renameModel(modelId: String, newName: String) {
        markInteraction()
        viewModelScope.launch(Dispatchers.IO) {
            val all = modelRepository.renameModel(modelId, newName)
            _localState.value = _localState.value.copy(models = all)
        }
    }

    fun deleteModel(modelId: String) {
        markInteraction()
        viewModelScope.launch(Dispatchers.IO) {
            val wasActive = _localState.value.activeModelId == modelId
            val all = modelRepository.deleteModel(modelId)
            val nextId = if (wasActive) CharacterModelInfo.BUILTIN_2D_ID else _localState.value.activeModelId
            _localState.value = _localState.value.copy(
                models = all,
                activeModelId = nextId,
                importState = ModelImportState(isImporting = false, message = "Removed custom model from library.")
            )
            if (wasActive) {
                loadModelPayload(CharacterModelInfo.builtIn2D)
            }
        }
    }

    fun dismissImportNotice() {
        _localState.value = _localState.value.copy(importState = ModelImportState())
    }

    fun toggleOutline3D() {
        markInteraction()
        _localState.value = _localState.value.copy(outline3DEnabled = !_localState.value.outline3DEnabled)
    }

    fun toggleAutoWalk3D() {
        markInteraction()
        _localState.value = _localState.value.copy(autoWalk3DEnabled = !_localState.value.autoWalk3DEnabled)
    }

    fun resetCamera3D() {
        markInteraction()
        _localState.value = _localState.value.copy(resetCameraToken = _localState.value.resetCameraToken + 1)
    }

    private fun loadModelPayload(info: CharacterModelInfo) {
        when (info.kind) {
            CharacterModelKind.BUILTIN_2D -> {
                _localState.value = _localState.value.copy(
                    active3DAsset = null,
                    custom2DIdleBitmap = null,
                    custom2DWalkBitmap = null,
                    custom2DSingBitmap = null
                )
            }
            CharacterModelKind.BUILTIN_3D -> {
                val built = cachedBuiltIn3D ?: BuiltInAnime3DBuilder.build().also { cachedBuiltIn3D = it }
                _localState.value = _localState.value.copy(
                    active3DAsset = built,
                    custom2DIdleBitmap = null,
                    custom2DWalkBitmap = null,
                    custom2DSingBitmap = null
                )
            }
            CharacterModelKind.CUSTOM_2D -> {
                val idleBmp = info.primaryPath?.let { decodeSafeBitmap(it) }
                val walkBmp = info.walkSpritePath?.let { decodeSafeBitmap(it) }
                val singBmp = info.singSpritePath?.let { decodeSafeBitmap(it) }
                _localState.value = _localState.value.copy(
                    active3DAsset = null,
                    custom2DIdleBitmap = idleBmp,
                    custom2DWalkBitmap = walkBmp,
                    custom2DSingBitmap = singBmp
                )
            }
            CharacterModelKind.CUSTOM_3D_GLB,
            CharacterModelKind.CUSTOM_3D_VRM,
            CharacterModelKind.CUSTOM_3D_OBJ,
            CharacterModelKind.CUSTOM_3D_GLTF -> {
                val f = info.primaryPath?.let { File(it) }
                if (f != null && f.exists()) {
                    val parsed = Model3DParser.parseFile(f, fallbackTitle = info.name)
                    parsed.onSuccess { asset ->
                        _localState.value = _localState.value.copy(
                            active3DAsset = asset,
                            custom2DIdleBitmap = null,
                            custom2DWalkBitmap = null,
                            custom2DSingBitmap = null
                        )
                    }.onFailure { err ->
                        _localState.value = _localState.value.copy(
                            importState = ModelImportState(
                                isImporting = false,
                                message = err.message ?: "Failed to load 3D model.",
                                isError = true
                            ),
                            activeModelId = CharacterModelInfo.BUILTIN_2D_ID,
                            active3DAsset = null
                        )
                    }
                }
            }
        }
    }

    private fun decodeSafeBitmap(path: String): Bitmap? {
        return runCatching {
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        }.getOrNull()
    }

    fun onFrameTelemetry(fps: Float, frameMs: Float) {
        measuredFps = fps
        measuredFrameMs = frameMs
    }

    private fun triggerLightHaptic() {
        try {
            val context = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService<VibratorManager>()?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService<Vibrator>()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(22L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Throwable) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        synthEngine.stop()
        voiceController.release()
    }
}
