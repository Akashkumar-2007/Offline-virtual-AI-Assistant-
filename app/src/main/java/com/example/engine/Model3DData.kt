package com.example.engine

import kotlin.math.sqrt

enum class PartRole {
    STATIC,
    BODY,
    HEAD,
    MOUTH,
    EYELID_LEFT,
    EYELID_RIGHT,
    LEFT_ARM,
    RIGHT_ARM,
    LEFT_LEG,
    RIGHT_LEG,
    HAIR_LEFT,
    HAIR_RIGHT,
    SKIRT,
    COAT_TAIL
}

/**
 * Pure JVM mesh representation shared by the built-in 3D anime rig,
 * offline GLB/VRM/GLTF/OBJ parser, and OpenGL ES 2.0 cel-shaded renderer.
 */
class MeshPart(
    val name: String,
    val positions: FloatArray, // xyz * vertexCount (unindexed triangles)
    val normals: FloatArray,   // xyz * vertexCount
    val texCoords: FloatArray, // uv * vertexCount (may be empty if no texture)
    val baseColor: FloatArray, // rgba (0..1)
    val textureBytes: ByteArray? = null,
    val role: PartRole = PartRole.STATIC,
    val pivotX: Float = 0f,
    val pivotY: Float = 0f,
    val pivotZ: Float = 0f,
    val outlineEnabled: Boolean = true,
    val outlineThickness: Float = 0.0055f,
    val specStrength: Float = 0.16f,
    val isUnlit: Boolean = false,
    val metallic: Float = 0f,
    val hairSheen: Float = 0f
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = positions.size / 9
}

class Model3DAsset(
    val title: String,
    val author: String = "",
    val parts: List<MeshPart>,
    val vertexCount: Int,
    val triangleCount: Int,
    val hasTexture: Boolean,
    val normHeight: Float = 1.92f
)

object MeshGeometryUtils {

    /**
     * Generates smooth area-weighted vertex normals (grouped by quantized position)
     * so toon shading and inverted-hull outlines look crisp even on imported OBJ/GLB meshes.
     */
    fun computeNormals(positions: FloatArray, smooth: Boolean = true): FloatArray {
        val out = FloatArray(positions.size)
        val triCount = positions.size / 9
        if (triCount == 0) return out

        val accum = if (smooth) HashMap<Long, FloatArray>(triCount) else null

        for (t in 0 until triCount) {
            val i = t * 9
            val ax = positions[i]
            val ay = positions[i + 1]
            val az = positions[i + 2]
            val bx = positions[i + 3]
            val by = positions[i + 4]
            val bz = positions[i + 5]
            val cx = positions[i + 6]
            val cy = positions[i + 7]
            val cz = positions[i + 8]

            val ux = bx - ax
            val uy = by - ay
            val uz = bz - az
            val vx = cx - ax
            val vy = cy - ay
            val vz = cz - az

            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx

            if (smooth && accum != null) {
                for (v in 0 until 3) {
                    val vi = i + v * 3
                    val key = quantizeKey(positions[vi], positions[vi + 1], positions[vi + 2])
                    val acc = accum[key] ?: FloatArray(3).also { accum[key] = it }
                    acc[0] += nx
                    acc[1] += ny
                    acc[2] += nz
                }
            } else {
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
                val nnx = nx / len
                val nny = ny / len
                val nnz = nz / len
                for (v in 0 until 3) {
                    val vi = i + v * 3
                    out[vi] = nnx
                    out[vi + 1] = nny
                    out[vi + 2] = nnz
                }
            }
        }

        if (smooth && accum != null) {
            for (t in 0 until triCount) {
                val i = t * 9
                for (v in 0 until 3) {
                    val vi = i + v * 3
                    val acc = accum[quantizeKey(positions[vi], positions[vi + 1], positions[vi + 2])]
                    if (acc != null) {
                        val len = sqrt(acc[0] * acc[0] + acc[1] * acc[1] + acc[2] * acc[2]).coerceAtLeast(1e-6f)
                        out[vi] = acc[0] / len
                        out[vi + 1] = acc[1] / len
                        out[vi + 2] = acc[2] / len
                    } else {
                        out[vi + 1] = 1f
                    }
                }
            }
        }

        return out
    }

    /**
     * Guarantees every triangle's geometric winding (CCW) agrees with the average
     * vertex normal direction. Prevents inverted-hull outlines (GL_CULL_FACE GL_FRONT)
     * from rendering over the front face and creating blank/dark patches.
     */
    fun ensureOutwardWinding(positions: FloatArray, normals: FloatArray) {
        val triCount = positions.size / 9
        for (t in 0 until triCount) {
            val i = t * 9
            val ax = positions[i]; val ay = positions[i + 1]; val az = positions[i + 2]
            val bx = positions[i + 3]; val by = positions[i + 4]; val bz = positions[i + 5]
            val cx = positions[i + 6]; val cy = positions[i + 7]; val cz = positions[i + 8]

            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az

            // Geometric face normal (CCW)
            val gx = uy * vz - uz * vy
            val gy = uz * vx - ux * vz
            val gz = ux * vy - uy * vx

            val nx = normals[i] + normals[i + 3] + normals[i + 6]
            val ny = normals[i + 1] + normals[i + 4] + normals[i + 7]
            val nz = normals[i + 2] + normals[i + 5] + normals[i + 8]

            if (gx * nx + gy * ny + gz * nz < 0f) {
                // Swap vertices B and C (positions and normals)
                positions[i + 3] = cx; positions[i + 4] = cy; positions[i + 5] = cz
                positions[i + 6] = bx; positions[i + 7] = by; positions[i + 8] = bz

                val nbx = normals[i + 3]; val nby = normals[i + 4]; val nbz = normals[i + 5]
                normals[i + 3] = normals[i + 6]; normals[i + 4] = normals[i + 7]; normals[i + 5] = normals[i + 8]
                normals[i + 6] = nbx; normals[i + 7] = nby; normals[i + 8] = nbz
            }
        }
    }

    private fun quantizeKey(x: Float, y: Float, z: Float): Long {
        val qx = (x * 1000f).toInt().toLong() and 0x1FFFFFL
        val qy = (y * 1000f).toInt().toLong() and 0x1FFFFFL
        val qz = (z * 1000f).toInt().toLong() and 0x1FFFFFL
        return (qx shl 42) or (qy shl 21) or qz
    }

    /**
     * Centers model horizontally on X/Z, rests its lowest vertex cleanly on y = 0,
     * and scales its total height to [targetHeight] stage units.
     */
    fun normalizeToStage(parts: List<MeshPart>, targetHeight: Float = 1.92f): List<MeshPart> {
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (p in parts) {
            val pos = p.positions
            var i = 0
            while (i + 2 < pos.size) {
                val x = pos[i]
                val y = pos[i + 1]
                val z = pos[i + 2]
                if (x.isFinite() && y.isFinite() && z.isFinite()) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    if (z < minZ) minZ = z
                    if (z > maxZ) maxZ = z
                }
                i += 3
            }
        }

        if (!minY.isFinite() || !maxY.isFinite()) return parts
        val h = (maxY - minY).coerceAtLeast(1e-4f)
        val w = (maxX - minX).coerceAtLeast(1e-4f)
        val d = (maxZ - minZ).coerceAtLeast(1e-4f)
        val maxSpan = maxOf(h, w * 0.9f, d * 0.9f)
        val scale = targetHeight / maxSpan
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f

        return parts.map { p ->
            val src = p.positions
            val dst = FloatArray(src.size)
            var i = 0
            while (i + 2 < src.size) {
                dst[i] = (src[i] - cx) * scale
                dst[i + 1] = (src[i + 1] - minY) * scale
                dst[i + 2] = (src[i + 2] - cz) * scale
                i += 3
            }
            MeshPart(
                name = p.name,
                positions = dst,
                normals = p.normals,
                texCoords = p.texCoords,
                baseColor = p.baseColor,
                textureBytes = p.textureBytes,
                role = p.role,
                pivotX = (p.pivotX - cx) * scale,
                pivotY = (p.pivotY - minY) * scale,
                pivotZ = (p.pivotZ - cz) * scale,
                outlineEnabled = p.outlineEnabled,
                outlineThickness = p.outlineThickness,
                specStrength = p.specStrength,
                isUnlit = p.isUnlit,
                metallic = p.metallic,
                hairSheen = p.hairSheen
            )
        }
    }
}
