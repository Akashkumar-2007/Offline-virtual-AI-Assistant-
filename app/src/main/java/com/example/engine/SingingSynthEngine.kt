package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.example.data.DanceStyle
import com.example.data.SongTrack
import com.example.data.SynthState
import com.example.data.Viseme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Low-footprint offline formant singing synthesizer & backing rhythm generator.
 * Uses 22.05 kHz mono 16-bit PCM with a single pre-allocated buffer so GC churn stays zero
 * on Unisoc T760 Cortex-A55/A76 cores. Beat phase and mouth visemes are locked directly to
 * the audio sample cursor for zero-drift dancing and lip-sync.
 */
class SingingSynthEngine {

    private val sampleRate = 22050
    private val chunkSamples = 512 // ~23 ms update window
    private val twoPi = (2.0 * PI)

    private val _state = MutableStateFlow(SynthState())
    val state: StateFlow<SynthState> = _state.asStateFlow()

    @Volatile
    private var running = false

    @Volatile
    private var activeTrack: SongTrack? = null

    @Volatile
    private var overrideDanceStyle: DanceStyle? = null

    private var audioThread: Thread? = null

    // Two-resonator formant frequencies (F1, F2 in Hz) for unmistakable vowel singing timbre
    private fun formantsFor(v: Viseme): Pair<Double, Double> = when (v) {
        Viseme.A -> 820.0 to 1320.0
        Viseme.E -> 560.0 to 2100.0
        Viseme.I -> 360.0 to 2480.0
        Viseme.O -> 520.0 to 940.0
        Viseme.U -> 340.0 to 820.0
        Viseme.SMILE -> 480.0 to 1900.0
        Viseme.CLOSED -> 300.0 to 700.0
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun play(track: SongTrack, danceOverride: DanceStyle? = null) {
        stop()
        activeTrack = track
        overrideDanceStyle = danceOverride
        running = true

        _state.value = SynthState(
            isPlaying = true,
            activeSongId = track.id,
            songTitle = track.title,
            bpm = track.bpm,
            activeLyric = track.lyrics.firstOrNull().orEmpty(),
            danceStyle = danceOverride ?: track.danceStyle
        )

        val thread = Thread({ renderLoop(track) }, "AikoSynthAudio")
        thread.priority = Thread.MAX_PRIORITY - 1
        audioThread = thread
        thread.start()
    }

    fun setDanceOverride(style: DanceStyle) {
        overrideDanceStyle = style
        _state.value = _state.value.copy(danceStyle = style)
    }

    fun stop() {
        running = false
        audioThread?.let { t ->
            try {
                t.join(250L)
            } catch (_: InterruptedException) {
            }
        }
        audioThread = null
        activeTrack = null
        _state.value = SynthState(isPlaying = false, danceStyle = overrideDanceStyle ?: DanceStyle.IDOL_POP)
    }

    private fun renderLoop(track: SongTrack) {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkSamples * 4)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            // If emulator/device has no audio sink, still advance beat clock visually!
            runSilentClock(track)
            return
        }

        val pcm = ShortArray(chunkSamples)
        val beatsPerSec = track.bpm / 60.0
        val totalBeats = track.melody.sumOf { it.durationBeats.toDouble() }.coerceAtLeast(4.0)
        val totalBars = track.chordProgression.size.coerceAtLeast(1)

        // Precompute note start beat offsets once
        val noteStarts = DoubleArray(track.melody.size)
        var cursor = 0.0
        for (i in track.melody.indices) {
            noteStarts[i] = cursor
            cursor += track.melody[i].durationBeats
        }

        // Loop melody twice per playback so user gets a satisfying ~16-24s performance
        val totalPlaybackBeats = totalBeats * 2.0

        var sampleCursor = 0L
        var vocalPhase = 0.0
        var f1Phase = 0.0
        var f2Phase = 0.0
        var bassPhase = 0.0
        var padPhase0 = 0.0
        var padPhase1 = 0.0
        var padPhase2 = 0.0
        var smoothFreq = 440.0
        var noiseSeed = 0x13579BDF

        try {
            audioTrack.play()
        } catch (_: Throwable) {
            audioTrack.release()
            runSilentClock(track)
            return
        }

        try {
            while (running) {
                val loopStartBeat = (sampleCursor.toDouble() / sampleRate) * beatsPerSec
                if (loopStartBeat >= totalPlaybackBeats) {
                    break
                }

                var chunkAmpAcc = 0.0
                var currentViseme = Viseme.CLOSED
                var currentLyric = track.lyrics.firstOrNull().orEmpty()
                var currentBeatPhase = 0f
                var currentBeatIndex = 0

                for (s in 0 until chunkSamples) {
                    val globalBeat = (sampleCursor.toDouble() / sampleRate) * beatsPerSec
                    val cycleBeat = globalBeat % totalBeats
                    val beatInBar = cycleBeat % 4.0
                    val barIdx = ((cycleBeat / 4.0).toInt()) % totalBars
                    val beatFrac = (cycleBeat % 1.0)

                    currentBeatPhase = beatFrac.toFloat()
                    currentBeatIndex = globalBeat.toInt()

                    // Locate current melody event
                    var noteIdx = 0
                    for (i in track.melody.indices) {
                        if (cycleBeat >= noteStarts[i]) noteIdx = i else break
                    }
                    val ev = track.melody[noteIdx]
                    val localBeat = (cycleBeat - noteStarts[noteIdx]).coerceAtLeast(0.0)
                    val noteFrac = (localBeat / ev.durationBeats.toDouble().coerceAtLeast(0.05)).coerceIn(0.0, 1.0)

                    val lyricIdx = barIdx.coerceIn(0, (track.lyrics.size - 1).coerceAtLeast(0))
                    currentLyric = track.lyrics.getOrElse(lyricIdx) { "" }

                    // --- Vocal formant voice ---
                    var vocal = 0.0
                    if (ev.midiNote > 0) {
                        currentViseme = ev.vowel
                        val targetHz = midiToHz(ev.midiNote)
                        smoothFreq += (targetHz - smoothFreq) * 0.015 // soft portamento
                        val vibrato = 1.0 + 0.008 * sin(twoPi * 5.6 * (sampleCursor.toDouble() / sampleRate))
                        val f0 = smoothFreq * vibrato
                        val (f1, f2) = formantsFor(ev.vowel)

                        // Soft attack / smooth release envelope
                        val atk = (noteFrac * 8.0).coerceAtMost(1.0)
                        val rel = ((1.0 - noteFrac) * 6.0).coerceAtMost(1.0)
                        val env = atk * rel

                        vocalPhase += twoPi * f0 / sampleRate
                        f1Phase += twoPi * f1 / sampleRate
                        f2Phase += twoPi * f2 / sampleRate
                        if (vocalPhase > twoPi) vocalPhase -= twoPi
                        if (f1Phase > twoPi) f1Phase -= twoPi
                        if (f2Phase > twoPi) f2Phase -= twoPi

                        // Glottal pulse + dual formant bell modulation -> cute anime idol voice tone
                        val glottal = 0.65 * sin(vocalPhase) + 0.25 * sin(vocalPhase * 2.0) + 0.12 * sin(vocalPhase * 3.0)
                        val formant1 = sin(f1Phase) * (0.45 + 0.55 * sin(vocalPhase))
                        val formant2 = sin(f2Phase) * (0.28 + 0.35 * sin(vocalPhase * 2.0))
                        vocal = (0.45 * glottal + 0.38 * formant1 + 0.22 * formant2) * env * 0.52
                        chunkAmpAcc += kotlin.math.abs(vocal)
                    } else {
                        currentViseme = Viseme.SMILE
                    }

                    // --- Backing chord pad & warm bass ---
                    val chord = track.chordProgression[barIdx]
                    val bassHz = midiToHz(chord[0] - 12)
                    val bassEnv = exp(-beatFrac * 3.2)
                    bassPhase += twoPi * bassHz / sampleRate
                    if (bassPhase > twoPi) bassPhase -= twoPi
                    val bass = sin(bassPhase) * bassEnv * 0.20

                    padPhase0 += twoPi * midiToHz(chord[0]) / sampleRate
                    padPhase1 += twoPi * midiToHz(chord[1]) / sampleRate
                    padPhase2 += twoPi * midiToHz(chord[2]) / sampleRate
                    if (padPhase0 > twoPi) padPhase0 -= twoPi
                    if (padPhase1 > twoPi) padPhase1 -= twoPi
                    if (padPhase2 > twoPi) padPhase2 -= twoPi
                    val pad = (sin(padPhase0) + sin(padPhase1) + sin(padPhase2)) * 0.048

                    // --- Soft kick & crisp off-beat hat ---
                    val isLullaby = track.danceStyle == DanceStyle.LULLABY_DRIFT
                    var drum = 0.0
                    if (!isLullaby) {
                        val kickEnv = exp(-beatFrac * 18.0)
                        val kickHz = 52.0 + 95.0 * kickEnv
                        val kick = sin(twoPi * kickHz * (beatFrac / beatsPerSec)) * kickEnv * 0.26

                        val hatBeat = (beatInBar + 0.5) % 1.0
                        val hatEnv = exp(-hatBeat * 45.0)
                        noiseSeed = noiseSeed * 1103515245 + 12345
                        val noise = ((noiseSeed shr 16) and 0x7FFF) / 16384.0 - 1.0
                        val hat = noise * hatEnv * 0.075
                        drum = kick + hat
                    }

                    val mixed = (vocal + bass + pad + drum).coerceIn(-0.98, 0.98)
                    pcm[s] = (mixed * 32767.0).toInt().toShort()
                    sampleCursor++
                }

                try {
                    audioTrack.write(pcm, 0, chunkSamples)
                } catch (_: Throwable) {
                    break
                }

                val ampNorm = ((chunkAmpAcc / chunkSamples) * 3.4).toFloat().coerceIn(0f, 1f)
                val progress = ((sampleCursor.toDouble() / sampleRate) * beatsPerSec / totalPlaybackBeats)
                    .toFloat()
                    .coerceIn(0f, 1f)

                _state.value = SynthState(
                    isPlaying = true,
                    activeSongId = track.id,
                    songTitle = track.title,
                    bpm = track.bpm,
                    beatPhase = currentBeatPhase,
                    beatIndex = currentBeatIndex,
                    vocalAmplitude = ampNorm,
                    activeViseme = if (ampNorm < 0.04f) Viseme.SMILE else currentViseme,
                    activeLyric = currentLyric,
                    progress = progress,
                    danceStyle = overrideDanceStyle ?: track.danceStyle
                )
            }
        } finally {
            try {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
            } catch (_: Throwable) {
            }
            if (running) {
                running = false
                _state.value = SynthState(
                    isPlaying = false,
                    danceStyle = overrideDanceStyle ?: track.danceStyle
                )
            }
        }
    }

    private fun runSilentClock(track: SongTrack) {
        val beatsPerSec = track.bpm / 60.0
        val totalBeats = track.melody.sumOf { it.durationBeats.toDouble() }.coerceAtLeast(4.0) * 2.0
        val t0 = System.nanoTime()
        while (running) {
            val elapsedSec = (System.nanoTime() - t0) / 1_000_000_000.0
            val globalBeat = elapsedSec * beatsPerSec
            if (globalBeat >= totalBeats) break
            val beatIdx = globalBeat.toInt()
            val barIdx = (beatIdx / 4) % track.lyrics.size.coerceAtLeast(1)
            val amp = (0.35f + 0.5f * kotlin.math.abs(sin(globalBeat * PI)).toFloat()).coerceIn(0f, 1f)
            _state.value = SynthState(
                isPlaying = true,
                activeSongId = track.id,
                songTitle = track.title,
                bpm = track.bpm,
                beatPhase = (globalBeat % 1.0).toFloat(),
                beatIndex = beatIdx,
                vocalAmplitude = amp,
                activeViseme = listOf(Viseme.A, Viseme.E, Viseme.I, Viseme.O)[beatIdx % 4],
                activeLyric = track.lyrics.getOrElse(barIdx) { "" },
                progress = (globalBeat / totalBeats).toFloat().coerceIn(0f, 1f),
                danceStyle = overrideDanceStyle ?: track.danceStyle
            )
            try {
                Thread.sleep(24L)
            } catch (_: InterruptedException) {
                break
            }
        }
        running = false
        _state.value = SynthState(isPlaying = false, danceStyle = overrideDanceStyle ?: track.danceStyle)
    }
}
