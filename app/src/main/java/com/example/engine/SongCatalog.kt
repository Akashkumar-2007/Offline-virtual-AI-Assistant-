package com.example.engine

import com.example.data.DanceStyle
import com.example.data.NoteEvent
import com.example.data.SongTrack
import com.example.data.Viseme

/**
 * Four completely original offline songs written with vocal formant syllables,
 * chord progressions, BPM, and matched procedural dance styles.
 */
object SongCatalog {

    val tracks: List<SongTrack> = listOf(
        SongTrack(
            id = "starlight_bounce",
            title = "Starlight Bounce",
            mood = "Upbeat Pop",
            bpm = 124,
            keyLabel = "C Maj",
            danceStyle = DanceStyle.IDOL_POP,
            accentColorHex = 0xFF4DA8FF,
            chordProgression = listOf(
                intArrayOf(48, 52, 55), // C
                intArrayOf(43, 47, 50), // G
                intArrayOf(45, 48, 52), // Am
                intArrayOf(41, 45, 48)  // F
            ),
            melody = listOf(
                // Bar 1
                NoteEvent(72, 1f, Viseme.A, "La"),
                NoteEvent(76, 1f, Viseme.I, "li"),
                NoteEvent(79, 1f, Viseme.A, "la"),
                NoteEvent(76, 1f, Viseme.O, "oh"),
                // Bar 2
                NoteEvent(74, 1f, Viseme.E, "hey"),
                NoteEvent(71, 1f, Viseme.A, "star"),
                NoteEvent(74, 1.5f, Viseme.I, "shine"),
                NoteEvent(0, 0.5f, Viseme.CLOSED),
                // Bar 3
                NoteEvent(72, 0.5f, Viseme.U, "you"),
                NoteEvent(74, 0.5f, Viseme.E, "and"),
                NoteEvent(76, 1f, Viseme.I, "me"),
                NoteEvent(79, 1f, Viseme.A, "dance"),
                NoteEvent(76, 1f, Viseme.O, "now"),
                // Bar 4
                NoteEvent(77, 1f, Viseme.E, "feel"),
                NoteEvent(76, 0.5f, Viseme.A, "the"),
                NoteEvent(74, 0.5f, Viseme.I, "beat"),
                NoteEvent(72, 2f, Viseme.A, "glow!")
            ),
            lyrics = listOf(
                "La li la oh — lights up high!",
                "Hey starlight shine across the sky!",
                "You and me — dance right now!",
                "Feel the happy rhythm glow!"
            )
        ),
        SongTrack(
            id = "sakura_breeze",
            title = "Sakura Breeze",
            mood = "Dreamy Sway",
            bpm = 96,
            keyLabel = "G Maj",
            danceStyle = DanceStyle.SAKURA_SWAY,
            accentColorHex = 0xFF8FD3FF,
            chordProgression = listOf(
                intArrayOf(43, 47, 50), // G
                intArrayOf(40, 43, 47), // Em
                intArrayOf(48, 52, 55), // C
                intArrayOf(50, 54, 57)  // D
            ),
            melody = listOf(
                // Bar 1
                NoteEvent(71, 1f, Viseme.A, "Sa"),
                NoteEvent(74, 1f, Viseme.U, "ku"),
                NoteEvent(79, 1.5f, Viseme.A, "ra"),
                NoteEvent(78, 0.5f, Viseme.I, "drifts"),
                // Bar 2
                NoteEvent(76, 1f, Viseme.O, "soft"),
                NoteEvent(74, 1f, Viseme.E, "and"),
                NoteEvent(71, 2f, Viseme.A, "bright"),
                // Bar 3
                NoteEvent(72, 1f, Viseme.E, "pe"),
                NoteEvent(76, 1f, Viseme.A, "tals"),
                NoteEvent(79, 1f, Viseme.O, "float"),
                NoteEvent(76, 1f, Viseme.I, "in"),
                // Bar 4
                NoteEvent(74, 1.5f, Viseme.A, "warm"),
                NoteEvent(71, 0.5f, Viseme.U, "blue"),
                NoteEvent(67, 2f, Viseme.I, "light")
            ),
            lyrics = listOf(
                "Sakura drifts along the air",
                "Soft and bright beyond compare",
                "Petals float inside our song",
                "Warm blue light all evening long"
            )
        ),
        SongTrack(
            id = "neon_heartbeat",
            title = "Neon Heartbeat",
            mood = "High Energy",
            bpm = 138,
            keyLabel = "A Min",
            danceStyle = DanceStyle.CYBER_BOUNCE,
            accentColorHex = 0xFF38E4FF,
            chordProgression = listOf(
                intArrayOf(45, 48, 52), // Am
                intArrayOf(41, 45, 48), // F
                intArrayOf(48, 52, 55), // C
                intArrayOf(43, 47, 50)  // G
            ),
            melody = listOf(
                // Bar 1
                NoteEvent(69, 0.5f, Viseme.E, "Hey!"),
                NoteEvent(72, 0.5f, Viseme.O, "Go!"),
                NoteEvent(76, 1f, Viseme.A, "Flash"),
                NoteEvent(74, 0.5f, Viseme.I, "the"),
                NoteEvent(72, 0.5f, Viseme.E, "beat"),
                NoteEvent(76, 1f, Viseme.O, "on"),
                // Bar 2
                NoteEvent(77, 1f, Viseme.U, "Zoom"),
                NoteEvent(76, 1f, Viseme.I, "high"),
                NoteEvent(72, 1f, Viseme.A, "fast"),
                NoteEvent(0, 1f, Viseme.CLOSED),
                // Bar 3
                NoteEvent(79, 0.5f, Viseme.E, "Clap"),
                NoteEvent(79, 0.5f, Viseme.A, "clap"),
                NoteEvent(76, 1f, Viseme.O, "now"),
                NoteEvent(74, 1f, Viseme.I, "spin"),
                NoteEvent(72, 1f, Viseme.U, "through"),
                // Bar 4
                NoteEvent(74, 1f, Viseme.E, "ne"),
                NoteEvent(76, 1f, Viseme.O, "on"),
                NoteEvent(69, 2f, Viseme.A, "night!")
            ),
            lyrics = listOf(
                "Hey! Go! Flash the beat on!",
                "Zoom up high and move real fast!",
                "Clap clap now — spin right through!",
                "Glowing in the neon night!"
            )
        ),
        SongTrack(
            id = "midnight_lullaby",
            title = "Midnight Lullaby",
            mood = "Calm Night",
            bpm = 76,
            keyLabel = "F Maj",
            danceStyle = DanceStyle.LULLABY_DRIFT,
            accentColorHex = 0xFF6B8CFF,
            chordProgression = listOf(
                intArrayOf(41, 45, 48), // F
                intArrayOf(45, 48, 52), // Am
                intArrayOf(46, 50, 53), // Bb
                intArrayOf(48, 52, 55)  // C
            ),
            melody = listOf(
                // Bar 1
                NoteEvent(65, 1.5f, Viseme.O, "Close"),
                NoteEvent(69, 0.5f, Viseme.U, "your"),
                NoteEvent(72, 2f, Viseme.I, "eyes"),
                // Bar 2
                NoteEvent(72, 1f, Viseme.A, "stars"),
                NoteEvent(71, 1f, Viseme.E, "keep"),
                NoteEvent(69, 2f, Viseme.O, "watch"),
                // Bar 3
                NoteEvent(70, 1.5f, Viseme.U, "hum"),
                NoteEvent(69, 0.5f, Viseme.A, "la"),
                NoteEvent(67, 2f, Viseme.O, "low"),
                // Bar 4
                NoteEvent(65, 1f, Viseme.E, "rest"),
                NoteEvent(67, 1f, Viseme.I, "in"),
                NoteEvent(65, 2f, Viseme.U, "peace")
            ),
            lyrics = listOf(
                "Close your eyes and drift away",
                "Quiet stars keep gentle watch",
                "Hum a soft and soothing tune",
                "Rest in peace beneath the moon"
            )
        )
    )

    fun byId(id: String): SongTrack = tracks.firstOrNull { it.id == id } ?: tracks.first()
}
