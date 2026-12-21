package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PowerProfile
import com.example.ui.MainUiState
import com.example.ui.stage.Aiko3DStageView
import com.example.ui.stage.AikoAvatarCanvas
import com.example.ui.stage.MicroWaveformBar
import com.example.ui.stage.StatusPill
import com.example.ui.stage.VoiceComposerBar
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.LavenderStar
import com.example.ui.theme.MintSafe
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StageCard
import com.example.ui.theme.StageOutlineSubtle
import com.example.ui.theme.StarGold
import kotlin.math.roundToInt

@Composable
fun StageScreen(
    state: MainUiState,
    onHeadPat: () -> Unit,
    onFaceTap: () -> Unit,
    onQuickAction: (String) -> Unit,
    onStopSong: () -> Unit,
    onToggleTts: () -> Unit,
    onMicClick: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendDraft: () -> Unit,
    onOpenPerf: () -> Unit,
    onOpenModels: () -> Unit,
    onQuickToggle2D3D: () -> Unit,
    onResetCamera3D: () -> Unit,
    onToggleOutline3D: () -> Unit,
    onToggleAutoWalk3D: () -> Unit,
    onGrantMicClick: () -> Unit,
    onFrameTelemetry: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val active3D = state.active3DAsset
    val is3DMode = state.activeModel.is3D && active3D != null

    val customIdlePainter = remember(state.custom2DIdleBitmap) {
        state.custom2DIdleBitmap?.let { BitmapPainter(it.asImageBitmap()) }
    }
    val customWalkPainter = remember(state.custom2DWalkBitmap) {
        state.custom2DWalkBitmap?.let { BitmapPainter(it.asImageBitmap()) }
    }
    val customSingPainter = remember(state.custom2DSingBitmap) {
        state.custom2DSingBitmap?.let { BitmapPainter(it.asImageBitmap()) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Optimized pre-bundled stage backdrop
        Image(
            painter = painterResource(id = R.drawable.img_stage_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (state.powerProfile == PowerProfile.ECO_BATTERY) 0.55f else 0.85f)
        )

        // Stage renderer: real-time GLES2 3D anime/custom model OR full-body 2D anime sprites
        if (is3DMode && active3D != null) {
            Aiko3DStageView(
                asset = active3D,
                emotion = state.emotion,
                viseme = state.activeViseme,
                audioAmplitude = state.activeAudioAmp,
                isListening = state.voice.isListening,
                isSinging = state.synth.isPlaying,
                beatPhase = state.synth.beatPhase,
                beatIndex = state.synth.beatIndex,
                danceStyle = state.danceStyle,
                targetFps = state.telemetry.targetFps,
                outlineEnabled = state.outline3DEnabled,
                autoWalkEnabled = state.autoWalk3DEnabled,
                resetCameraToken = state.resetCameraToken,
                patTriggerId = state.patTriggerId,
                onHeadPat = onHeadPat,
                onFaceTap = onFaceTap,
                onFrameTelemetry = onFrameTelemetry,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 48.dp, bottom = 188.dp)
            )
        } else {
            AikoAvatarCanvas(
                emotion = state.emotion,
                viseme = state.activeViseme,
                audioAmplitude = state.activeAudioAmp,
                isListening = state.voice.isListening,
                isSinging = state.synth.isPlaying,
                beatPhase = state.synth.beatPhase,
                beatIndex = state.synth.beatIndex,
                danceStyle = state.danceStyle,
                targetFps = state.telemetry.targetFps,
                particlesEnabled = state.particlesEnabled,
                glowPasses = state.powerProfile.glowPasses,
                patTriggerId = state.patTriggerId,
                onHeadPat = onHeadPat,
                onFaceTap = onFaceTap,
                onFrameTelemetry = onFrameTelemetry,
                customIdlePainter = customIdlePainter,
                customWalkPainter = customWalkPainter,
                customSingPainter = customSingPainter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 48.dp, bottom = 188.dp)
            )
        }

        // Compact floating 3D camera & shader controls when viewing any 3D model
        if (is3DMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 66.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onResetCamera3D,
                    modifier = Modifier.testTag("btn_3d_reset_cam"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = StageCard.copy(alpha = 0.78f),
                        contentColor = CyberCyan
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = stringResource(R.string.action_reset_3d_view),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleOutline3D,
                    modifier = Modifier.testTag("btn_3d_outline"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (state.outline3DEnabled) SakuraPink.copy(alpha = 0.30f) else StageCard.copy(alpha = 0.78f),
                        contentColor = if (state.outline3DEnabled) SakuraPink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Draw,
                        contentDescription = stringResource(R.string.action_toggle_outline),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleAutoWalk3D,
                    modifier = Modifier.testTag("btn_3d_autowalk"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (state.autoWalk3DEnabled) MintSafe.copy(alpha = 0.25f) else StageCard.copy(alpha = 0.78f),
                        contentColor = if (state.autoWalk3DEnabled) MintSafe else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsWalk,
                        contentDescription = stringResource(R.string.action_toggle_walk),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Top lightweight HUD overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = stringResource(R.string.mode_offline_badge),
                    accent = MintSafe
                )
                StatusPill(
                    label = "${state.emotion.emojiHint} ${state.emotion.label}",
                    accent = SakuraPink
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val fpsLabel = if (state.telemetry.isIdleThrottled) {
                    "IDLE ${state.telemetry.targetFps}F"
                } else {
                    "${state.telemetry.measuredFps.roundToInt().coerceAtLeast(1)} FPS"
                }
                StatusPill(
                    label = "${state.precision.shortName} · $fpsLabel",
                    accent = if (state.telemetry.isIdleThrottled) StarGold else CyberCyan,
                    onClick = onOpenPerf
                )
                IconButton(
                    onClick = onToggleTts,
                    modifier = Modifier.testTag("tts_mute_button"),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = StageCard.copy(alpha = 0.72f),
                        contentColor = if (state.ttsEnabled) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = if (state.ttsEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = if (state.ttsEnabled) {
                            stringResource(R.string.action_mute_tts)
                        } else {
                            stringResource(R.string.action_unmute_tts)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Bottom dock: live subtitle / singing progress + quick actions + voice composer
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.micPermissionDeniedNotice) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StageCard.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, StarGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.mic_permission_needed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        TextButton(onClick = onGrantMicClick) {
                            Text(stringResource(R.string.grant_mic), color = StarGold)
                        }
                    }
                }
            }

            // Dialogue / Lyric frosted bubble
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = StageCard.copy(alpha = 0.86f),
                border = BorderStroke(
                    1.dp,
                    if (state.synth.isPlaying) SakuraPink.copy(alpha = 0.55f) else StageOutlineSubtle
                )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (state.synth.isPlaying) state.synth.songTitle else state.activeModel.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (state.synth.isPlaying) SakuraPink else CyberCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.lastPrediction != null && !state.synth.isPlaying) {
                                Text(
                                    text = "${state.lastPrediction.latencyMicros}μs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintSafe
                                )
                            }
                        }

                        if (state.activeAudioAmp > 0.03f || state.voice.isListening) {
                            MicroWaveformBar(
                                amplitude = if (state.voice.isListening) state.voice.micRmsLevel.coerceAtLeast(0.2f) else state.activeAudioAmp,
                                color = if (state.voice.isListening) CyberCyan else SakuraPink
                            )
                        }
                        if (state.synth.isPlaying) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = onStopSong,
                                modifier = Modifier.testTag("stage_stop_song_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.action_stop_song),
                                    tint = SakuraPink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = state.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (state.synth.isPlaying) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { state.synth.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = SakuraPink,
                            trackColor = StageOutlineSubtle
                        )
                    } else if (state.voice.statusNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.voice.statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = StarGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Quick reaction & voice prompt chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = onQuickToggle2D3D,
                    modifier = Modifier.testTag("chip_toggle_3d"),
                    label = {
                        Text(
                            if (state.activeModel.is3D) "2D Mode" else "3D Mode",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.ViewInAr,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = CyberCyan
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (state.activeModel.is3D) CyberCyan.copy(alpha = 0.22f) else StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, if (state.activeModel.is3D) CyberCyan.copy(alpha = 0.65f) else StageOutlineSubtle)
                )
                AssistChip(
                    onClick = onOpenModels,
                    modifier = Modifier.testTag("chip_models"),
                    label = { Text("Models", maxLines = 1, softWrap = false) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                )
                AssistChip(
                    onClick = onHeadPat,
                    modifier = Modifier.testTag("chip_headpat"),
                    label = { Text("Headpat", maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.SentimentSatisfiedAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = SakuraPink
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                )
                AssistChip(
                    onClick = { onQuickAction("Sing Starlight Bounce") },
                    modifier = Modifier.testTag("chip_sing"),
                    label = { Text("Sing", maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = CyberCyan
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                )
                AssistChip(
                    onClick = { onQuickAction("Switch dance style") },
                    modifier = Modifier.testTag("chip_dance"),
                    label = { Text("Dance", maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = LavenderStar
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                )
                AssistChip(
                    onClick = { onQuickAction("Tell me a joke") },
                    modifier = Modifier.testTag("chip_joke"),
                    label = { Text("Joke", maxLines = 1, softWrap = false) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                )
                AssistChip(
                    onClick = onOpenPerf,
                    modifier = Modifier.testTag("chip_t760_tune"),
                    label = { Text("T760", maxLines = 1, softWrap = false) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.BatterySaver,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MintSafe
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = StageCard.copy(alpha = 0.85f),
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                )
            }

            VoiceComposerBar(
                text = state.draftText,
                onTextChange = onDraftChange,
                onSend = onSendDraft,
                isListening = state.voice.isListening,
                onMicClick = onMicClick
            )
        }
    }
}
