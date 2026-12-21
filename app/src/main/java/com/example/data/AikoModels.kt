package com.example.data

enum class Emotion(
    val label: String,
    val emojiHint: String,
    val blush: Float,
    val browTilt: Float,     // negative = worried/sad, positive = happy/up
    val browLift: Float,     // -1..1
    val eyeOpenBias: Float,  // 0..1.2
    val smileCurve: Float,   // -1..1
    val sparkle: Float,      // 0..1
    val ttsPitch: Float,
    val ttsRate: Float
) {
    NEUTRAL("Calm", "·", 0.12f, 0.0f, 0.0f, 1.0f, 0.25f, 0.3f, 1.15f, 1.0f),
    HAPPY("Happy", "♪", 0.38f, 0.15f, 0.35f, 1.0f, 0.85f, 0.85f, 1.24f, 1.05f),
    EXCITED("Excited", "✦", 0.50f, 0.28f, 0.65f, 1.15f, 1.0f, 1.0f, 1.32f, 1.12f),
    SHY("Shy", "♥", 0.88f, -0.35f, -0.1f, 0.84f, 0.35f, 0.55f, 1.20f, 0.92f),
    SURPRISED("Surprised", "!", 0.28f, 0.0f, 0.95f, 1.22f, 0.0f, 0.7f, 1.35f, 1.08f),
    THINKING("Thinking", "?", 0.10f, -0.18f, 0.2f, 0.92f, 0.05f, 0.2f, 1.08f, 0.95f),
    SAD("Gentle", "…", 0.15f, -0.65f, -0.2f, 0.78f, -0.45f, 0.15f, 1.04f, 0.88f),
    SLEEPY("Sleepy", "z", 0.18f, -0.15f, -0.35f, 0.42f, 0.15f, 0.2f, 1.00f, 0.84f),
    SINGING("Singing", "♫", 0.46f, 0.2f, 0.45f, 0.96f, 0.9f, 1.0f, 1.26f, 1.02f),
    WINK("Cheerful", "★", 0.45f, 0.22f, 0.3f, 1.0f, 0.88f, 0.9f, 1.28f, 1.06f)
}

enum class Viseme(val openAmount: Float, val widthScale: Float) {
    CLOSED(0.0f, 0.75f),
    SMILE(0.18f, 1.12f),
    A(0.95f, 0.86f),
    E(0.55f, 1.10f),
    I(0.32f, 1.20f),
    O(0.82f, 0.62f),
    U(0.45f, 0.50f)
}

enum class QuantPrecision(
    val shortName: String,
    val bitsPerWeight: Int,
    val description: String
) {
    INT4("INT4", 4, "Packed 4-bit nibbles · smallest RAM"),
    INT8("INT8", 8, "Symmetric 8-bit · best T760 balance"),
    FP32("FP32", 32, "Full 32-bit float · reference baseline")
}

enum class PowerProfile(
    val title: String,
    val shortLabel: String,
    val activeFpsCap: Int,
    val idleFpsCap: Int,
    val listeningFpsCap: Int,
    val particlesEnabled: Boolean,
    val glowPasses: Int
) {
    ECO_BATTERY("Eco Saver", "Eco 24", 30, 12, 20, false, 1),
    BALANCED_T760("T760 Balanced", "T760", 60, 20, 30, true, 1),
    PERFORMANCE_60("Stage 60 FPS", "60 FPS", 60, 30, 45, true, 2)
}

enum class DanceStyle(val label: String) {
    IDOL_POP("Idol Pop"),
    SAKURA_SWAY("Sakura Sway"),
    CYBER_BOUNCE("Cyber Bounce"),
    LULLABY_DRIFT("Lullaby Drift")
}

data class NoteEvent(
    val midiNote: Int,     // 0 = rest
    val durationBeats: Float,
    val vowel: Viseme,
    val lyricChunk: String = ""
)

data class SongTrack(
    val id: String,
    val title: String,
    val mood: String,
    val bpm: Int,
    val keyLabel: String,
    val danceStyle: DanceStyle,
    val accentColorHex: Long,
    val chordProgression: List<IntArray>, // MIDI notes per 4-beat bar
    val melody: List<NoteEvent>,
    val lyrics: List<String>
)

data class SynthState(
    val isPlaying: Boolean = false,
    val activeSongId: String? = null,
    val songTitle: String = "",
    val bpm: Int = 120,
    val beatPhase: Float = 0f,        // 0..1 within current beat
    val beatIndex: Int = 0,
    val vocalAmplitude: Float = 0f,   // 0..1
    val activeViseme: Viseme = Viseme.CLOSED,
    val activeLyric: String = "",
    val progress: Float = 0f,         // 0..1
    val danceStyle: DanceStyle = DanceStyle.IDOL_POP
)

data class IntentPrediction(
    val intent: String,
    val confidence: Float,
    val emotion: Emotion,
    val latencyMicros: Long,
    val precision: QuantPrecision,
    val weightBytes: Int,
    val cosineVsFp32: Float
)

data class QuantBenchmarkResult(
    val precision: QuantPrecision,
    val avgLatencyMicros: Long,
    val weightBytes: Int,
    val cosineSimilarity: Float,
    val compressionRatio: Float,
    val sampleIntent: String
)

data class HardwareTelemetry(
    val socLabel: String = "ARMv8",
    val isT760Detected: Boolean = false,
    val cpuCores: Int = 8,
    val jvmUsedMb: Float = 0f,
    val jvmMaxMb: Float = 256f,
    val nativeHeapMb: Float = 0f,
    val systemAvailMb: Long = 0L,
    val systemTotalMb: Long = 0L,
    val batteryPercent: Int = 100,
    val batteryTempC: Float = 30.0f,
    val isCharging: Boolean = false,
    val isSystemPowerSave: Boolean = false,
    val measuredFps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val targetFps: Int = 60,
    val isIdleThrottled: Boolean = false
)

enum class AppTab { STAGE, MODELS, SONGS, CHAT, PERF }
