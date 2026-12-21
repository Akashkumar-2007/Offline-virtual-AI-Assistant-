package com.example.engine

import com.example.data.Emotion
import com.example.data.IntentPrediction
import com.example.data.QuantBenchmarkResult
import com.example.data.QuantPrecision
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Fully offline, low-footprint quantized intent & emotion classifier using signed feature
 * hashing (word unigrams + character trigrams) in a 256-dim embedding space.
 * Native FP32, symmetric INT8, and packed INT4 nibble kernels run directly on device.
 */
class QuantizedIntentEngine {

    private data class IntentPrototype(
        val id: String,
        val emotion: Emotion,
        val samples: List<String>
    )

    private val dim = 256

    private val prototypes = listOf(
        IntentPrototype(
            id = "GREETING",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "hello hi hey yo greetings good morning good afternoon good evening konnichiwa ohayo hey there",
                "hi aiko hello aiko nice to see you wassup howdy"
            )
        ),
        IntentPrototype(
            id = "HOW_ARE_YOU",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "how are you doing how is your day how do you feel whats up what is up how have you been",
                "are you okay are you happy how are things going"
            )
        ),
        IntentPrototype(
            id = "COMPLIMENT",
            emotion = Emotion.SHY,
            samples = listOf(
                "you are cute adorable pretty sweet awesome smart amazing talented best kawaii gorgeous lovely",
                "nice voice great singing cool blue hair pretty outfit awesome animation good job well done"
            )
        ),
        IntentPrototype(
            id = "LOVE_SHY",
            emotion = Emotion.SHY,
            samples = listOf(
                "i love you miss you hug cuddle headpat pat head blush marry me adore you favorite person",
                "you make me happy you are the best friend thank you so much thanks"
            )
        ),
        IntentPrototype(
            id = "SING_REQUEST",
            emotion = Emotion.SINGING,
            samples = listOf(
                "sing a song sing for me play music vocal idol melody concert track lullaby karaoke tune",
                "starlight bounce sakura breeze neon heartbeat midnight lullaby sing something"
            )
        ),
        IntentPrototype(
            id = "STOP_SINGING",
            emotion = Emotion.NEUTRAL,
            samples = listOf(
                "stop singing pause music quiet silence stop song stop dancing enough music mute"
            )
        ),
        IntentPrototype(
            id = "DANCE_REQUEST",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "dance for me show moves groove choreography bounce spin jump walk around move freely wave hand",
                "switch dance style idol pop sakura sway cyber bounce lullaby drift"
            )
        ),
        IntentPrototype(
            id = "HAPPY_HYPE",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "yay hype awesome great excited party celebrate woohoo happy joyful fun cool let us go win"
            )
        ),
        IntentPrototype(
            id = "TIRED_SAD",
            emotion = Emotion.SAD,
            samples = listOf(
                "sad lonely tired exhausted stressed rough day bad day hurt crying depressed anxious overwhelmed",
                "feeling down need comfort cheer me up rough week angry frustrated mad upset nervous worried sick"
            )
        ),
        IntentPrototype(
            id = "BORED",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "im bored i am bored nothing to do entertain me suggest something fun activity idea"
            )
        ),
        IntentPrototype(
            id = "SLEEP_GOODNIGHT",
            emotion = Emotion.SLEEPY,
            samples = listOf(
                "goodnight good night sleepy bedtime going to sleep sweet dreams oyasumi take a nap rest"
            )
        ),
        IntentPrototype(
            id = "JOKE",
            emotion = Emotion.WINK,
            samples = listOf(
                "tell me a joke make me laugh funny pun humor giggle meme silly crack a joke"
            )
        ),
        IntentPrototype(
            id = "FACT",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "fun fact tell me a fact trivia did you know interesting fact teach me something random fact"
            )
        ),
        IntentPrototype(
            id = "RIDDLE",
            emotion = Emotion.THINKING,
            samples = listOf(
                "tell me a riddle quiz brain teaser puzzle challenge me question game"
            )
        ),
        IntentPrototype(
            id = "ASK_NAME",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "who are you what is your name tell me about yourself introduce yourself who made you what are you"
            )
        ),
        IntentPrototype(
            id = "USER_NAME_INTRO",
            emotion = Emotion.SURPRISED,
            samples = listOf(
                "my name is call me i am named people call me"
            )
        ),
        IntentPrototype(
            id = "ASK_TIME",
            emotion = Emotion.THINKING,
            samples = listOf(
                "what time is it clock date today what day month year morning evening schedule"
            )
        ),
        IntentPrototype(
            id = "ASK_HARDWARE",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "unisoc t760 chip cpu gpu battery ram memory fps quantization int8 int4 fp32 offline latency optimize performance"
            )
        ),
        IntentPrototype(
            id = "FOOD_DRINK",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "food eat hungry dinner lunch breakfast pizza ramen sushi burger pasta cake ice cream cookie coffee tea drink snack cook recipe"
            )
        ),
        IntentPrototype(
            id = "WEATHER_NATURE",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "weather rain sunny snow storm hot cold warm cloud sky wind season summer winter spring autumn ocean mountain forest flower"
            )
        ),
        IntentPrototype(
            id = "TECH_CODE",
            emotion = Emotion.THINKING,
            samples = listOf(
                "code coding programming software app android kotlin python java javascript computer algorithm bug neural ai model data"
            )
        ),
        IntentPrototype(
            id = "STUDY_WORK",
            emotion = Emotion.THINKING,
            samples = listOf(
                "study school homework exam test class college university learn focus tips work job project office career"
            )
        ),
        IntentPrototype(
            id = "ENTERTAINMENT",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "anime manga movie film show game gaming play video game book read novel music rock pop song favorite hobby draw art sport"
            )
        ),
        IntentPrototype(
            id = "SCIENCE_SPACE",
            emotion = Emotion.EXCITED,
            samples = listOf(
                "space star moon planet sun galaxy earth universe science physics gravity black hole atom chemistry biology animal cat dog"
            )
        ),
        IntentPrototype(
            id = "FITNESS_HEALTH",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "workout exercise gym run walk stretch health water drink water posture energy routine"
            )
        ),
        IntentPrototype(
            id = "APPEARANCE",
            emotion = Emotion.HAPPY,
            samples = listOf(
                "your hair blue color outfit dress boots headphones eyes style look fashion"
            )
        ),
        IntentPrototype(
            id = "GENERAL_CHAT",
            emotion = Emotion.THINKING,
            samples = listOf(
                "what do you think tell me something chat talk with me question opinion idea"
            )
        )
    )

    private val numIntents = prototypes.size

    private val fp32Weights = FloatArray(numIntents * dim)
    private val int8Weights = ByteArray(numIntents * dim)
    private val int8Scales = FloatArray(numIntents)
    private val int4PackedWeights = ByteArray((numIntents * dim) / 2)
    private val int4Scales = FloatArray(numIntents)

    private val inputVec = FloatArray(dim)
    private val scoreBuf = FloatArray(numIntents)
    private val fp32ScoreBuf = FloatArray(numIntents)

    init {
        buildAndQuantizeWeights()
    }

    private fun buildAndQuantizeWeights() {
        for (i in 0 until numIntents) {
            val rowOffset = i * dim
            for (sample in prototypes[i].samples) {
                encodeInto(sample, fp32Weights, rowOffset, addMode = true)
            }
            var normSq = 0f
            for (j in 0 until dim) {
                val v = fp32Weights[rowOffset + j]
                normSq += v * v
            }
            val norm = sqrt(normSq.coerceAtLeast(1e-6f))
            var maxAbs = 0f
            for (j in 0 until dim) {
                val nv = fp32Weights[rowOffset + j] / norm
                fp32Weights[rowOffset + j] = nv
                maxAbs = max(maxAbs, abs(nv))
            }

            val scale8 = if (maxAbs > 1e-6f) maxAbs / 127f else 1f
            int8Scales[i] = scale8
            for (j in 0 until dim) {
                int8Weights[rowOffset + j] = (fp32Weights[rowOffset + j] / scale8)
                    .roundToInt()
                    .coerceIn(-127, 127)
                    .toByte()
            }

            val scale4 = if (maxAbs > 1e-6f) maxAbs / 7f else 1f
            int4Scales[i] = scale4
            var j = 0
            while (j < dim) {
                val q0 = ((fp32Weights[rowOffset + j] / scale4).roundToInt().coerceIn(-7, 7) + 8) and 0x0F
                val q1 = ((fp32Weights[rowOffset + j + 1] / scale4).roundToInt().coerceIn(-7, 7) + 8) and 0x0F
                int4PackedWeights[(rowOffset + j) / 2] = ((q0 shl 4) or q1).toByte()
                j += 2
            }
        }
    }

    fun weightBytesFor(precision: QuantPrecision): Int = when (precision) {
        QuantPrecision.FP32 -> fp32Weights.size * 4
        QuantPrecision.INT8 -> int8Weights.size + int8Scales.size * 4
        QuantPrecision.INT4 -> int4PackedWeights.size + int4Scales.size * 4
    }

    private fun hashMix(h: Int): Int {
        var x = h
        x = x xor (x ushr 16)
        x *= 0x7feb352d
        x = x xor (x ushr 15)
        x *= -0x7b935975
        x = x xor (x ushr 16)
        return x
    }

    private fun encodeInto(text: String, out: FloatArray, offset: Int, addMode: Boolean) {
        if (!addMode) {
            for (j in 0 until dim) out[offset + j] = 0f
        }
        val clean = text.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .trim()
        if (clean.isEmpty()) return

        val tokens = clean.split(Regex("\\s+"))
        for (tok in tokens) {
            if (tok.isEmpty()) continue
            val hWord = hashMix(tok.hashCode())
            val idxWord = (hWord and 0x7FFFFFFF) % dim
            val signWord = if ((hWord and 0x80000000.toInt()) == 0) 2.2f else -2.2f
            out[offset + idxWord] += signWord

            if (tok.length >= 3) {
                for (k in 0..tok.length - 3) {
                    val triHash = hashMix(
                        (tok[k].code * 92821) xor (tok[k + 1].code * 68917) xor tok[k + 2].code
                    )
                    val idxTri = (triHash and 0x7FFFFFFF) % dim
                    val signTri = if ((triHash and 0x80000000.toInt()) == 0) 0.45f else -0.45f
                    out[offset + idxTri] += signTri
                }
            }
        }

        if (!addMode) {
            var normSq = 0f
            for (j in 0 until dim) {
                val v = out[offset + j]
                normSq += v * v
            }
            if (normSq > 1e-6f) {
                val inv = 1f / sqrt(normSq)
                for (j in 0 until dim) out[offset + j] *= inv
            }
        }
    }

    private fun computeScores(precision: QuantPrecision, outScores: FloatArray) {
        when (precision) {
            QuantPrecision.FP32 -> {
                for (i in 0 until numIntents) {
                    val row = i * dim
                    var acc = 0f
                    for (j in 0 until dim) {
                        acc += fp32Weights[row + j] * inputVec[j]
                    }
                    outScores[i] = acc
                }
            }
            QuantPrecision.INT8 -> {
                for (i in 0 until numIntents) {
                    val row = i * dim
                    var acc = 0f
                    for (j in 0 until dim) {
                        acc += int8Weights[row + j].toInt() * inputVec[j]
                    }
                    outScores[i] = acc * int8Scales[i]
                }
            }
            QuantPrecision.INT4 -> {
                for (i in 0 until numIntents) {
                    val row = i * dim
                    val packedRow = row / 2
                    var acc = 0f
                    var p = 0
                    var j = 0
                    while (j < dim) {
                        val b = int4PackedWeights[packedRow + p].toInt() and 0xFF
                        val q0 = ((b ushr 4) and 0x0F) - 8
                        val q1 = (b and 0x0F) - 8
                        acc += q0 * inputVec[j] + q1 * inputVec[j + 1]
                        p++
                        j += 2
                    }
                    outScores[i] = acc * int4Scales[i]
                }
            }
        }
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        var na = 0f
        var nb = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na * nb)
        return if (denom > 1e-6f) (dot / denom).coerceIn(-1f, 1f) else 1f
    }

    @Synchronized
    fun classify(text: String, precision: QuantPrecision): IntentPrediction {
        val t0 = System.nanoTime()
        encodeInto(text, inputVec, 0, addMode = false)
        computeScores(precision, scoreBuf)
        val elapsedMicros = ((System.nanoTime() - t0) / 1000L).coerceAtLeast(1L)

        if (precision == QuantPrecision.FP32) {
            System.arraycopy(scoreBuf, 0, fp32ScoreBuf, 0, numIntents)
        } else {
            computeScores(QuantPrecision.FP32, fp32ScoreBuf)
        }
        val simVsFp32 = cosine(scoreBuf, fp32ScoreBuf)

        var bestIdx = numIntents - 1
        var bestScore = -2f
        for (i in 0 until numIntents - 1) { // check specific intents first
            if (scoreBuf[i] > bestScore) {
                bestScore = scoreBuf[i]
                bestIdx = i
            }
        }

        val proto = if (bestScore < 0.06f) prototypes.last() else prototypes[bestIdx]
        val conf = ((bestScore + 0.12f) * 1.55f).coerceIn(0.32f, 0.99f)
        return IntentPrediction(
            intent = proto.id,
            confidence = conf,
            emotion = proto.emotion,
            latencyMicros = elapsedMicros,
            precision = precision,
            weightBytes = weightBytesFor(precision),
            cosineVsFp32 = simVsFp32
        )
    }

    @Synchronized
    fun runBenchmark(sampleText: String = "sing me a happy starlight song and dance offline on t760"): List<QuantBenchmarkResult> {
        encodeInto(sampleText, inputVec, 0, addMode = false)
        computeScores(QuantPrecision.FP32, fp32ScoreBuf)
        val fp32Bytes = weightBytesFor(QuantPrecision.FP32).toFloat()
        val iterations = 250

        return QuantPrecision.entries.map { prec ->
            repeat(30) { computeScores(prec, scoreBuf) }
            val start = System.nanoTime()
            repeat(iterations) { computeScores(prec, scoreBuf) }
            val avgMicros = ((System.nanoTime() - start) / 1000L / iterations).coerceAtLeast(1L)
            val sim = if (prec == QuantPrecision.FP32) 1f else cosine(scoreBuf, fp32ScoreBuf)

            var bestIdx = 0
            var bestScore = -2f
            for (i in 0 until numIntents) {
                if (scoreBuf[i] > bestScore) {
                    bestScore = scoreBuf[i]
                    bestIdx = i
                }
            }
            val bytes = weightBytesFor(prec)
            QuantBenchmarkResult(
                precision = prec,
                avgLatencyMicros = avgMicros,
                weightBytes = bytes,
                cosineSimilarity = sim,
                compressionRatio = fp32Bytes / bytes.toFloat(),
                sampleIntent = prototypes[bestIdx].id
            )
        }
    }
}
