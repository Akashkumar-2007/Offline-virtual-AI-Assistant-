package com.example

import com.example.data.QuantPrecision
import com.example.engine.OfflinePersonaBrain
import com.example.engine.QuantizedIntentEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuantizedIntentEngineTest {

    @Test
    fun quantizationReducesMemoryAndPreservesIntent() {
        val engine = QuantizedIntentEngine()
        val fp32Bytes = engine.weightBytesFor(QuantPrecision.FP32)
        val int8Bytes = engine.weightBytesFor(QuantPrecision.INT8)
        val int4Bytes = engine.weightBytesFor(QuantPrecision.INT4)

        assertTrue("INT8 must be smaller than FP32", int8Bytes < fp32Bytes / 3)
        assertTrue("INT4 must be smaller than INT8", int4Bytes < int8Bytes * 3 / 4)

        val singFp32 = engine.classify("please sing a happy song for me", QuantPrecision.FP32)
        val singInt8 = engine.classify("please sing a happy song for me", QuantPrecision.INT8)
        val singInt4 = engine.classify("please sing a happy song for me", QuantPrecision.INT4)

        assertEquals("SING_REQUEST", singFp32.intent)
        assertEquals("SING_REQUEST", singInt8.intent)
        assertEquals("SING_REQUEST", singInt4.intent)
        assertTrue("INT8 cosine similarity should remain high", singInt8.cosineVsFp32 > 0.95f)
        assertTrue("INT4 cosine similarity should remain accurate", singInt4.cosineVsFp32 > 0.85f)
    }

    @Test
    fun offlineBrainSolvesMathAndRecallsMemory() {
        val brain = OfflinePersonaBrain()
        val mathReply = brain.respond("what is 24 * 12", "", QuantPrecision.INT8, false)
        assertTrue("Math answer should include 288: ${mathReply.text}", mathReply.text.contains("288"))

        brain.respond("I love spicy ramen", "", QuantPrecision.INT8, false)
        val recall = brain.respond("what do I like?", "", QuantPrecision.INT8, false)
        assertTrue("Should recall ramen: ${recall.text}", recall.text.lowercase().contains("ramen"))

        val foodReply = brain.respond("I want pizza for dinner", "", QuantPrecision.INT8, false)
        assertTrue("Should give specific pizza reply: ${foodReply.text}", foodReply.text.lowercase().contains("pizza"))
    }

    @Test
    fun benchmarkProducesValidResultsForAllPrecisions() {
        val engine = QuantizedIntentEngine()
        val results = engine.runBenchmark()
        assertEquals(3, results.size)
        results.forEach { r ->
            assertTrue(r.avgLatencyMicros >= 1L)
            assertTrue(r.compressionRatio >= 1f)
        }
    }
}
