package com.example

import com.example.engine.BuiltInAnime3DBuilder
import com.example.engine.Model3DParser
import com.example.engine.PartRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
class Model3DParserTest {

    @Test
    fun builtInAnime3DRigHasArticulatedPartsAndFiniteNormals() {
        val asset = BuiltInAnime3DBuilder.build()
        assertTrue("Expected rich non-chibi mesh triangle count, got ${asset.triangleCount}", asset.triangleCount in 4000..45000)
        val roles = asset.parts.map { it.role }.toSet()
        assertTrue(roles.contains(PartRole.HEAD))
        assertTrue(roles.contains(PartRole.EYELID_LEFT))
        assertTrue(roles.contains(PartRole.EYELID_RIGHT))
        assertTrue(roles.contains(PartRole.MOUTH))
        assertTrue(roles.contains(PartRole.LEFT_ARM))
        assertTrue(roles.contains(PartRole.RIGHT_ARM))
        assertTrue(roles.contains(PartRole.LEFT_LEG))
        assertTrue(roles.contains(PartRole.RIGHT_LEG))
        assertTrue(roles.contains(PartRole.HAIR_LEFT))
        assertTrue(roles.contains(PartRole.HAIR_RIGHT))
        assertTrue(roles.contains(PartRole.SKIRT))
        assertTrue(roles.contains(PartRole.COAT_TAIL))

        var minY = Float.POSITIVE_INFINITY
        for (part in asset.parts) {
            assertEquals(part.positions.size, part.normals.size)
            for (v in part.positions) assertTrue("Position must be finite", v.isFinite())
            for (n in part.normals) assertTrue("Normal must be finite", n.isFinite())
            var i = 1
            while (i < part.positions.size) {
                if (part.positions[i] < minY) minY = part.positions[i]
                i += 3
            }
            var t = 0
            while (t + 8 < part.positions.size) {
                val p = part.positions; val n = part.normals
                val ux = p[t + 3] - p[t]; val uy = p[t + 4] - p[t + 1]; val uz = p[t + 5] - p[t + 2]
                val vx = p[t + 6] - p[t]; val vy = p[t + 7] - p[t + 1]; val vz = p[t + 8] - p[t + 2]
                val gx = uy * vz - uz * vy; val gy = uz * vx - ux * vz; val gz = ux * vy - uy * vx
                val nx = n[t] + n[t + 3] + n[t + 6]; val ny = n[t + 1] + n[t + 4] + n[t + 7]; val nz = n[t + 2] + n[t + 5] + n[t + 8]
                assertTrue("Part ${part.name} has inward-wound triangle at $t", gx * nx + gy * ny + gz * nz >= -1e-6f)
                t += 9
            }
        }
        assertTrue("Character boots should rest near y = 0, got $minY", minY in -0.02f..0.05f)
    }

    @Test
    fun objParserHandlesQuadsAndNormalizesToStage() {
        val obj = """
            # simple quad box front/back
            v 0 10 0
            v 2 10 0
            v 2 14 0
            v 0 14 0
            f 1 2 3 4
        """.trimIndent()

        val asset = Model3DParser.parseObj(obj, "TestQuad")
        assertEquals(2, asset.triangleCount)
        assertEquals(6, asset.vertexCount)
        val pos = asset.parts.first().positions
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 1
        while (i < pos.size) {
            if (pos[i] < minY) minY = pos[i]
            if (pos[i] > maxY) maxY = pos[i]
            i += 3
        }
        assertEquals(0f, minY, 0.001f)
        assertEquals(1.92f, maxY, 0.005f)
    }

    @Test
    fun glbParserReadsBinaryTriangleAndVrmMetadata() {
        // 3 vertices (36 bytes) + 3 ushort indices (6 bytes, padded to 8)
        val bin = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(0f); putFloat(0f); putFloat(0f)
            putFloat(1f); putFloat(0f); putFloat(0f)
            putFloat(0f); putFloat(2f); putFloat(0f)
            putShort(0); putShort(1); putShort(2); putShort(0)
        }.array()

        val json = """
            {
              "asset": { "version": "2.0" },
              "extensions": { "VRM": { "meta": { "title": "Sapphire Idol", "author": "StudioBlue" } } },
              "buffers": [ { "byteLength": 44 } ],
              "bufferViews": [
                { "buffer": 0, "byteOffset": 0, "byteLength": 36 },
                { "buffer": 0, "byteOffset": 36, "byteLength": 6 }
              ],
              "accessors": [
                { "bufferView": 0, "componentType": 5126, "count": 3, "type": "VEC3" },
                { "bufferView": 1, "componentType": 5123, "count": 3, "type": "SCALAR" }
              ],
              "meshes": [
                { "name": "body", "primitives": [ { "attributes": { "POSITION": 0 }, "indices": 1, "mode": 4 } ] }
              ],
              "nodes": [ { "mesh": 0 } ],
              "scenes": [ { "nodes": [ 0 ] } ],
              "scene": 0
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val jsonPad = (4 - (json.size % 4)) % 4
        val jsonPadded = ByteArray(json.size + jsonPad) { idx ->
            if (idx < json.size) json[idx] else ' '.code.toByte()
        }

        val totalLen = 12 + 8 + jsonPadded.size + 8 + bin.size
        val glb = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x46546C67) // glTF
            putInt(2)
            putInt(totalLen)
            putInt(jsonPadded.size)
            putInt(0x4E4F534A) // JSON
            put(jsonPadded)
            putInt(bin.size)
            putInt(0x004E4942) // BIN\0
            put(bin)
        }.array()

        val asset = Model3DParser.parseGlb(glb, "Fallback")
        assertEquals("Sapphire Idol", asset.title)
        assertEquals("StudioBlue", asset.author)
        assertEquals(1, asset.triangleCount)
        assertEquals(3, asset.vertexCount)
    }
}
