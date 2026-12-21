package com.example.engine

import com.example.data.DanceStyle
import com.example.data.Emotion
import com.example.data.IntentPrediction
import com.example.data.QuantPrecision
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

sealed interface BrainAction {
    data object None : BrainAction
    data class PlaySong(val songId: String? = null) : BrainAction
    data object StopSong : BrainAction
    data class ChangeDance(val style: DanceStyle) : BrainAction
}

data class BrainReply(
    val text: String,
    val emotion: Emotion,
    val prediction: IntentPrediction,
    val action: BrainAction = BrainAction.None,
    val extractedUserName: String? = null,
    val affectionDelta: Int = 1
)

/**
 * Rich, context-aware, 100% offline conversational engine featuring:
 * - Real arithmetic & percentage solver
 * - Multi-turn memory of user name, favorite things & active riddle
 * - Non-repeating response selector across 27 semantic intents
 * - Specific keyword reflection for open-ended questions so replies never feel stuck on defaults
 */
class OfflinePersonaBrain(
    private val intentEngine: QuantizedIntentEngine = QuantizedIntentEngine()
) {
    private val nameRegex = Regex(
        "(?:my name is|call me|i am named|i'm named)\\s+([A-Za-z][A-Za-z0-9]{1,18})",
        RegexOption.IGNORE_CASE
    )
    private val likeRegex = Regex(
        "(?:i like|i love|my favorite .*? is)\\s+([A-Za-z0-9][A-Za-z0-9 ]{1,24})",
        RegexOption.IGNORE_CASE
    )
    private val mathRegex = Regex(
        "(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x÷×]|plus|minus|times|divided by)\\s*(-?\\d+(?:\\.\\d+)?)",
        RegexOption.IGNORE_CASE
    )
    private val sqrtRegex = Regex("(?:square root of|sqrt)\\s*(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
    private val pctRegex = Regex("(\\d+(?:\\.\\d+)?)\\s*%\\s*of\\s*(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)

    private val stopWords = setOf(
        "the", "and", "for", "that", "this", "with", "have", "what", "when", "where",
        "which", "about", "from", "your", "you", "are", "was", "were", "will", "would",
        "could", "should", "can", "into", "like", "just", "very", "really", "some", "tell",
        "know", "think", "mean", "does", "did", "how", "why", "who", "please", "give", "make"
    )

    private val userLikes = mutableListOf<String>()
    private var lastReplyText = ""
    private var pendingRiddleAnswer: String? = null
    private var pendingRiddleHint: String? = null

    private val jokes = listOf(
        "Why did the blue pixel go to school? It wanted to become a little brighter!",
        "Why do programmers prefer dark blue mode? Because light attracts too many bugs.",
        "I tried to catch some fog on stage earlier—turns out I mist!",
        "Why was the smartphone wearing sunglasses? Because its brightness was set way too high.",
        "What do you call a sleeping dinosaur? A dino-snore!",
        "Why did the math book look so stressed? It had way too many problems.",
        "My headphones never get lost in a crowd—they always stay in tune."
    )

    private val facts = listOf(
        "Octopuses actually have three hearts, and two of them pump blood strictly to their gills.",
        "A day on Venus is longer than a full year on Venus because it spins so slowly.",
        "Honey never spoils—jars over 3,000 years old were found completely edible.",
        "Sound travels about four times faster underwater than it does through open air.",
        "Bananas are botanically berries, while strawberries technically are not!",
        "The human brain uses around 20 percent of the body's energy while resting.",
        "Neutron stars can spin over 600 times per second after forming."
    )

    private val riddles = listOf(
        Triple("What has keys that open no locks?", "A keyboard!", "Think about what you type on every day."),
        Triple("What gets wetter the more it dries?", "A towel!", "You usually reach for it after a shower."),
        Triple("The more of this there is, the less you see. What is it?", "Darkness!", "Turn off the lights to notice it."),
        Triple("What has hands and a face, yet cannot clap or smile?", "A clock!", "It helps tell the time on the wall.")
    )

    private fun pickFresh(options: List<String>): String {
        val candidates = options.filter { it != lastReplyText }
        val chosen = (if (candidates.isNotEmpty()) candidates else options).random()
        lastReplyText = chosen
        return chosen
    }

    private fun trySolveMath(text: String): String? {
        val fmt = DecimalFormat("#,##0.####")
        sqrtRegex.find(text)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return null
            if (v >= 0.0) {
                return "The square root of ${fmt.format(v)} is ${fmt.format(sqrt(v))}!"
            }
        }
        pctRegex.find(text)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return null
            val base = m.groupValues[2].toDoubleOrNull() ?: return null
            return "${fmt.format(pct)}% of ${fmt.format(base)} equals ${fmt.format(base * pct / 100.0)}."
        }
        mathRegex.find(text)?.let { m ->
            val a = m.groupValues[1].toDoubleOrNull() ?: return null
            val op = m.groupValues[2].lowercase(Locale.ROOT)
            val b = m.groupValues[3].toDoubleOrNull() ?: return null
            val result = when (op) {
                "+", "plus" -> a + b
                "-", "minus" -> a - b
                "*", "x", "×", "times" -> a * b
                "/", "÷", "divided by" -> if (b == 0.0) return "Dividing by zero would break the laws of math—try another number!" else a / b
                else -> return null
            }
            val symbol = when (op) {
                "plus" -> "+"
                "minus" -> "-"
                "times", "x", "×" -> "×"
                "divided by", "÷" -> "÷"
                else -> op
            }
            return "${fmt.format(a)} $symbol ${fmt.format(b)} = ${fmt.format(result)}!"
        }
        return null
    }

    private fun extractKeywords(text: String): List<String> {
        return text.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 4 && it !in stopWords }
            .distinct()
            .take(3)
    }

    fun respond(
        userText: String,
        currentUserName: String,
        precision: QuantPrecision,
        isSinging: Boolean
    ): BrainReply {
        val prediction = intentEngine.classify(userText, precision)
        val lowered = userText.lowercase(Locale.ROOT).trim()

        val nameMatch = nameRegex.find(userText)?.groupValues?.getOrNull(1)?.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
        }
        val activeName = nameMatch ?: currentUserName
        val tag = if (activeName.isNotBlank()) " $activeName" else ""

        // Capture preferences in session memory so Aiko can recall them later
        val likeMatch = likeRegex.find(userText)?.groupValues?.getOrNull(1)?.trim()
        if (likeMatch != null && !likeMatch.equals("you", ignoreCase = true) && likeMatch.length in 2..24) {
            if (userLikes.none { it.equals(likeMatch, ignoreCase = true) }) {
                userLikes.add(likeMatch)
                if (userLikes.size > 8) userLikes.removeAt(0)
            }
        }

        // 1) Active riddle answer check
        pendingRiddleAnswer?.let { answer ->
            val ansWord = answer.lowercase(Locale.ROOT).replace(Regex("[^a-z ]"), "").replace("a ", "").trim()
            if (lowered.contains(ansWord)) {
                pendingRiddleAnswer = null
                pendingRiddleHint = null
                return BrainReply(
                    text = "Spot on$tag! The answer was $answer You nailed it.",
                    emotion = Emotion.EXCITED,
                    prediction = prediction.copy(intent = "RIDDLE_SOLVED", emotion = Emotion.EXCITED),
                    affectionDelta = 3
                )
            } else if (lowered.contains("give up") || lowered.contains("answer") || lowered.contains("tell me") || lowered.contains("what is it")) {
                pendingRiddleAnswer = null
                pendingRiddleHint = null
                return BrainReply(
                    text = "It was $answer Want another riddle or a fun fact?",
                    emotion = Emotion.HAPPY,
                    prediction = prediction.copy(intent = "RIDDLE_REVEAL", emotion = Emotion.HAPPY)
                )
            } else if (lowered.contains("hint")) {
                return BrainReply(
                    text = "Hint: ${pendingRiddleHint.orEmpty()}",
                    emotion = Emotion.THINKING,
                    prediction = prediction.copy(intent = "RIDDLE_HINT", emotion = Emotion.THINKING)
                )
            }
        }

        // 2) Recall user favorites if asked
        if (lowered.contains("what do i like") || lowered.contains("my favorite") || lowered.contains("remember about me")) {
            val replyText = when {
                userLikes.isNotEmpty() -> "You told me you like ${userLikes.joinToString(", ")}$tag!"
                activeName.isNotBlank() -> "I remember your name is $activeName! Tell me a favorite food, game, or hobby and I'll remember it too."
                else -> "Tell me your name or something you love, like 'I love ramen', and I'll keep it in memory!"
            }
            return BrainReply(
                text = replyText,
                emotion = Emotion.HAPPY,
                prediction = prediction.copy(intent = "MEMORY_RECALL", emotion = Emotion.HAPPY)
            )
        }

        // 3) Real offline math evaluation
        trySolveMath(userText)?.let { mathAnswer ->
            return BrainReply(
                text = "$mathAnswer Calculated right on your device.",
                emotion = Emotion.EXCITED,
                prediction = prediction.copy(intent = "MATH_SOLVE", emotion = Emotion.EXCITED)
            )
        }

        // 4) Specific keyword overrides for crisp accuracy
        val effectiveIntent = when {
            nameMatch != null -> "USER_NAME_INTRO"
            isSinging && (lowered.contains("stop") || lowered.contains("quiet") || lowered.contains("pause")) -> "STOP_SINGING"
            lowered.contains("sing") || lowered.contains("song") || lowered.contains("lullaby") || lowered.contains("melody") -> "SING_REQUEST"
            lowered.contains("walk") || lowered.contains("dance") || lowered.contains("wave") || lowered.contains("move") -> "DANCE_REQUEST"
            lowered.contains("riddle") -> "RIDDLE"
            lowered.contains("joke") || lowered.contains("laugh") || lowered.contains("funny") -> "JOKE"
            lowered.contains("fact") || lowered.contains("trivia") -> "FACT"
            lowered.contains("who are you") || lowered.contains("your name") -> "ASK_NAME"
            lowered.contains("how are you") || lowered.contains("how r u") || lowered.contains("whats up") || lowered.contains("what's up") -> "HOW_ARE_YOU"
            lowered.contains("what time") || lowered.contains("what date") || lowered.contains("what day") -> "ASK_TIME"
            lowered.contains("blue") || lowered.contains("hair") || lowered.contains("outfit") || lowered.contains("dress") || lowered.contains("boots") -> "APPEARANCE"
            lowered.contains("pizza") || lowered.contains("ramen") || lowered.contains("sushi") || lowered.contains("hungry") || lowered.contains("eat") || lowered.contains("coffee") || lowered.contains("tea") || lowered.contains("food") -> "FOOD_DRINK"
            lowered.contains("weather") || lowered.contains("rain") || lowered.contains("sunny") || lowered.contains("snow") || lowered.contains("cold") || lowered.contains("hot") -> "WEATHER_NATURE"
            lowered.contains("code") || lowered.contains("kotlin") || lowered.contains("python") || lowered.contains("java") || lowered.contains("program") || lowered.contains("android") -> "TECH_CODE"
            lowered.contains("study") || lowered.contains("exam") || lowered.contains("homework") || lowered.contains("school") || lowered.contains("work") -> "STUDY_WORK"
            lowered.contains("space") || lowered.contains("moon") || lowered.contains("star") || lowered.contains("planet") || lowered.contains("cat") || lowered.contains("dog") -> "SCIENCE_SPACE"
            lowered.contains("anime") || lowered.contains("game") || lowered.contains("movie") || lowered.contains("book") || lowered.contains("music") -> "ENTERTAINMENT"
            lowered.contains("bored") -> "BORED"
            else -> prediction.intent
        }

        val reply: Triple<String, Emotion, BrainAction> = when (effectiveIntent) {
            "GREETING" -> Triple(
                pickFresh(listOf(
                    "Hi$tag! I am walking around the blue stage—tap anywhere to bring me over or ask me anything!",
                    "Hey$tag! Glad you are here. Want to chat, solve math, hear a riddle, or listen to a song?",
                    "Hello$tag! Everything is running fast and offline right here."
                )),
                Emotion.HAPPY,
                BrainAction.None
            )

            "HOW_ARE_YOU" -> Triple(
                pickFresh(listOf(
                    "I am doing great$tag! Stretching my legs on the blue stage and ready for a song or chat. How is your day going?",
                    "Feeling super energetic$tag! Running smoothly with zero network lag. What are you up to?",
                    "I am bright and cheerful$tag! Tell me how you're feeling or ask me something curious."
                )),
                Emotion.HAPPY,
                BrainAction.None
            )

            "COMPLIMENT" -> Triple(
                pickFresh(listOf(
                    "Aww, thank you so much$tag! I love my sapphire blue outfit too.",
                    "You really know how to brighten my day$tag! Want me to sing a song for you?",
                    "That made me smile even wider$tag! Thanks for hanging out with me."
                )),
                Emotion.SHY,
                BrainAction.None
            )

            "LOVE_SHY" -> Triple(
                pickFresh(listOf(
                    "That is genuinely sweet$tag! I am always right here offline whenever you want company.",
                    "Thank you$tag! Hanging out with you is my favorite part of the stage.",
                    "You are awesome$tag! Ask me to dance or tell a story anytime."
                )),
                Emotion.SHY,
                BrainAction.None
            )

            "SING_REQUEST" -> {
                val chosenSong = when {
                    lowered.contains("sakura") || lowered.contains("breeze") -> "sakura_breeze"
                    lowered.contains("neon") || lowered.contains("heart") || lowered.contains("fast") -> "neon_heartbeat"
                    lowered.contains("midnight") || lowered.contains("lullaby") || lowered.contains("sleep") -> "midnight_lullaby"
                    lowered.contains("star") || lowered.contains("bounce") -> "starlight_bounce"
                    else -> SongCatalog.tracks.random().id
                }
                val title = SongCatalog.byId(chosenSong).title
                Triple(
                    "Starting $title right now—watch me sing and dance across the blue stage!",
                    Emotion.SINGING,
                    BrainAction.PlaySong(chosenSong)
                )
            }

            "STOP_SINGING" -> Triple(
                "Paused the track! Let me catch my breath and walk around for a bit.",
                Emotion.NEUTRAL,
                BrainAction.StopSong
            )

            "DANCE_REQUEST" -> {
                val style = when {
                    lowered.contains("idol") -> DanceStyle.IDOL_POP
                    lowered.contains("sakura") || lowered.contains("sway") -> DanceStyle.SAKURA_SWAY
                    lowered.contains("cyber") || lowered.contains("bounce") -> DanceStyle.CYBER_BOUNCE
                    lowered.contains("lullaby") || lowered.contains("slow") -> DanceStyle.LULLABY_DRIFT
                    else -> DanceStyle.entries.random()
                }
                Triple(
                    "Got it$tag! Switching to ${style.label}—tap any spot on the floor to guide where I walk!",
                    Emotion.EXCITED,
                    BrainAction.ChangeDance(style)
                )
            }

            "HAPPY_HYPE" -> Triple(
                pickFresh(listOf(
                    "Woohoo! Love that energy$tag! Want to turn on Neon Heartbeat and celebrate?",
                    "Awesome news$tag! Keep that momentum rolling—you've got this!"
                )),
                Emotion.EXCITED,
                BrainAction.None
            )

            "TIRED_SAD" -> Triple(
                pickFresh(listOf(
                    "I hear you$tag. Rough days are heavy—take a slow breath and sip some water. Want me to play Midnight Lullaby to help unwind?",
                    "Sending calm energy your way$tag. Break things down into one tiny step, and let yourself rest when you can."
                )),
                Emotion.SAD,
                BrainAction.None
            )

            "BORED" -> Triple(
                pickFresh(listOf(
                    "Let's fix that! Say 'riddle' for a brain teaser, 'fact' for cool trivia, 'sing' for a concert, or give me a math challenge!",
                    "Tap different corners of the stage to make me walk around, or try telling me your favorite movie and I'll react!"
                )),
                Emotion.EXCITED,
                BrainAction.None
            )

            "SLEEP_GOODNIGHT" -> Triple(
                "Goodnight$tag. Rest deeply—I will drop into low-power idle mode to save your battery.",
                Emotion.SLEEPY,
                BrainAction.StopSong
            )

            "JOKE" -> Triple(pickFresh(jokes), Emotion.HAPPY, BrainAction.None)

            "FACT" -> Triple(pickFresh(facts), Emotion.EXCITED, BrainAction.None)

            "RIDDLE" -> {
                val r = riddles.random()
                pendingRiddleAnswer = r.second
                pendingRiddleHint = r.third
                Triple(
                    "Here's a riddle$tag: ${r.first} (Say 'hint' or 'give up' anytime!)",
                    Emotion.THINKING,
                    BrainAction.None
                )
            }

            "ASK_NAME" -> Triple(
                "I am Aiko, your offline blue anime idol companion! I run quantized intent detection, local voice & TTS, synthesized singing, and full-body animation entirely without internet.",
                Emotion.HAPPY,
                BrainAction.None
            )

            "USER_NAME_INTRO" -> Triple(
                "Nice to meet you, $activeName! I saved your name locally on this device so I won't forget.",
                Emotion.SURPRISED,
                BrainAction.None
            )

            "ASK_TIME" -> {
                val fmt = SimpleDateFormat("h:mm a, EEEE, MMMM d", Locale.getDefault()).format(Date())
                Triple("It is $fmt right now$tag.", Emotion.THINKING, BrainAction.None)
            }

            "ASK_HARDWARE" -> Triple(
                "Running ${precision.shortName} weights (${prediction.weightBytes} bytes) in ${prediction.latencyMicros}μs! I throttle FPS smoothly when idle and keep all assets super light for Unisoc T760.",
                Emotion.EXCITED,
                BrainAction.None
            )

            "FOOD_DRINK" -> {
                val note = when {
                    lowered.contains("ramen") -> "Hot ramen with soft egg and crispy nori sounds incredible right now!"
                    lowered.contains("pizza") -> "Classic crispy crust pizza always wins—extra cheese or spicy toppings?"
                    lowered.contains("sushi") -> "Fresh salmon or tuna rolls hit the spot every time!"
                    lowered.contains("coffee") -> "A chilled iced latte or warm espresso is a great energy boost—don't forget water too!"
                    lowered.contains("tea") -> "Warm green tea or milk tea feels super cozy during a break."
                    else -> "If you're hungry, something balanced with protein and warm carbs will keep your energy steady. What are you craving$tag?"
                }
                Triple(note, Emotion.HAPPY, BrainAction.None)
            }

            "WEATHER_NATURE" -> {
                val note = when {
                    lowered.contains("rain") -> "Rainy weather is perfect for calm music, warm tea, and relaxing indoors."
                    lowered.contains("snow") || lowered.contains("cold") -> "Chilly days match my icy blue theme! Layer up and keep warm$tag."
                    lowered.contains("sun") || lowered.contains("hot") -> "Sunny skies are bright—stay hydrated and take a cool shade break!"
                    else -> "I don't check online forecasts since I stay 100% offline, but tell me what the sky looks like outside!"
                }
                Triple(note, Emotion.HAPPY, BrainAction.None)
            }

            "TECH_CODE" -> {
                val note = when {
                    lowered.contains("kotlin") || lowered.contains("android") -> "Kotlin + Jetpack Compose make UI crisp and fast! Use StateFlow, avoid allocations inside draw loops, and lean on hardware layers for smooth 60 FPS."
                    lowered.contains("python") -> "Python is unbeatable for quick experiments, math scripts, and quantization testing—just keep tight loops vectorized!"
                    else -> "Good software feels snappy because it respects memory and latency: measure first, shrink hot data structures, and simplify state flow."
                }
                Triple(note, Emotion.THINKING, BrainAction.None)
            }

            "STUDY_WORK" -> Triple(
                pickFresh(listOf(
                    "Try a crisp 25-minute focus sprint followed by a 5-minute stretch break—active recall beats passive rereading every time$tag!",
                    "Write down the single smallest task you can finish in ten minutes right now. Starting builds momentum fast!"
                )),
                Emotion.THINKING,
                BrainAction.None
            )

            "ENTERTAINMENT" -> {
                val note = when {
                    lowered.contains("anime") -> "Blue-haired idols, cozy slice-of-life shows, and crisp sci-fi worlds are my top picks! What anime are you watching?"
                    lowered.contains("game") -> "Rhythm games and open-world adventures are super fun—what are you playing lately$tag?"
                    lowered.contains("movie") -> "Great movies stay with you long after the credits. Are you in the mood for action, mystery, or something cozy?"
                    else -> "Taking time for music, books, or creative hobbies keeps your mind refreshed. Tell me your favorite!"
                }
                Triple(note, Emotion.EXCITED, BrainAction.None)
            }

            "SCIENCE_SPACE" -> {
                val note = when {
                    lowered.contains("cat") -> "Cats spend around two-thirds of their lives napping and purr at frequencies that help them relax!"
                    lowered.contains("dog") -> "Dogs can read subtle human facial expressions better than almost any other animal."
                    lowered.contains("moon") -> "The Moon drifts about 3.8 cm farther away from Earth every single year—quietly widening our sky!"
                    else -> "Space is astonishingly vast: light from the Sun takes over 8 minutes just to reach your eyes."
                }
                Triple(note, Emotion.EXCITED, BrainAction.None)
            }

            "FITNESS_HEALTH" -> Triple(
                "Even a 10-minute brisk walk, shoulder roll, and a big glass of water will noticeably boost your mood and focus$tag!",
                Emotion.HAPPY,
                BrainAction.None
            )

            "APPEARANCE" -> Triple(
                "I'm rocking sapphire-to-cyan twin-tails, white-blue hair flowers, a crescent moon clip, and matching blue idol boots!",
                Emotion.HAPPY,
                BrainAction.None
            )

            else -> {
                // Intelligent keyword reflection so open-ended offline messages actually reference what you said!
                val keys = extractKeywords(userText)
                val reflected = if (keys.isNotEmpty()) {
                    val topic = keys.first()
                    if (userText.trim().endsWith("?")) {
                        pickFresh(listOf(
                            "That's an interesting question about $topic$tag! I stay fully offline so I don't search the web, but tell me what you think about $topic and let's brainstorm.",
                            "Hmm, thinking about $topic... what sparked that question? I'd love to hear your angle on $topic!"
                        ))
                    } else {
                        pickFresh(listOf(
                            "Ooh, $topic sounds interesting$tag! Tell me more about $topic—what's your favorite part?",
                            "Got it! Keeping $topic in mind. Want to chat deeper about $topic, or take a break with a riddle or song?"
                        ))
                    }
                } else {
                    pickFresh(listOf(
                        "I'm listening$tag! Try asking me a math problem (like '24 * 12'), 'tell me a riddle', 'fun fact', or 'sing a song'!",
                        "Say anything about your day, food, coding, space, or games—I'll give you a real offline reply!"
                    ))
                }
                Triple(reflected, if (userText.endsWith("?")) Emotion.THINKING else Emotion.HAPPY, BrainAction.None)
            }
        }

        val finalPrediction = prediction.copy(intent = effectiveIntent, emotion = reply.second)
        return BrainReply(
            text = reply.first,
            emotion = reply.second,
            prediction = finalPrediction,
            action = reply.third,
            extractedUserName = nameMatch,
            affectionDelta = if (effectiveIntent in listOf("COMPLIMENT", "LOVE_SHY", "SING_REQUEST")) 3 else 1
        )
    }

    fun getBenchmarkResults() = intentEngine.runBenchmark()

    fun weightBytes(precision: QuantPrecision) = intentEngine.weightBytesFor(precision)
}
