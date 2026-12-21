package com.example.engine

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Pure-Kotlin offline 3D model parser supporting:
 * - Binary glTF 2.0 (.glb) & VRM 0.x / 1.0 (.vrm) with embedded textures and node hierarchy
 * - Self-contained text glTF 2.0 (.gltf with embedded data: URIs)
 * - Wavefront OBJ (.obj) with triangles, quads, n-gons, normals, and UVs
 *
 * Enforces vertex/triangle budgets so Unisoc T760 RAM stays low and responsive.
 */
object Model3DParser {

    const val MAX_TRIANGLES = 110_000
    const val MAX_FILE_BYTES = 28L * 1024L * 1024L

    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"

    fun parseFile(file: File, fallbackTitle: String = file.nameWithoutExtension): Result<Model3DAsset> {
        if (!file.exists() || file.length() == 0L) {
            return Result.failure(IllegalArgumentException("Model file is empty or missing."))
        }
        if (file.length() > MAX_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("Model exceeds 28 MB mobile budget for Unisoc T760."))
        }
        return runCatching {
            val ext = file.extension.lowercase()
            val bytes = file.readBytes()
            when {
                ext == "glb" || ext == "vrm" || isGlbHeader(bytes) -> parseGlb(bytes, fallbackTitle)
                ext == "gltf" -> parseGltfJson(bytes.toString(Charsets.UTF_8), fallbackTitle)
                ext == "obj" -> parseObj(bytes.toString(Charsets.UTF_8), fallbackTitle)
                else -> throw IllegalArgumentException("Unsupported 3D format .$ext. Use .vrm, .glb, .gltf, or .obj.")
            }
        }
    }

    fun isGlbHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val bb = ByteBuffer.wrap(bytes, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        return bb.int == GLB_MAGIC && bb.int == 2
    }

    fun parseObj(text: String, title: String): Model3DAsset {
        val verts = ArrayList<Float>(1024)
        val norms = ArrayList<Float>(1024)
        val uvs = ArrayList<Float>(1024)

        val outPos = ArrayList<Float>(3072)
        val outNorm = ArrayList<Float>(3072)
        val outUv = ArrayList<Float>(2048)

        var hasAnyNormal = false
        var hasAnyUv = false
        var triCount = 0

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            val tokens = line.split(Regex("\\s+"))
            when (tokens[0]) {
                "v" -> if (tokens.size >= 4) {
                    verts.add(tokens[1].toFloatOrNull() ?: 0f)
                    verts.add(tokens[2].toFloatOrNull() ?: 0f)
                    verts.add(tokens[3].toFloatOrNull() ?: 0f)
                }
                "vn" -> if (tokens.size >= 4) {
                    norms.add(tokens[1].toFloatOrNull() ?: 0f)
                    norms.add(tokens[2].toFloatOrNull() ?: 0f)
                    norms.add(tokens[3].toFloatOrNull() ?: 0f)
                }
                "vt" -> if (tokens.size >= 3) {
                    uvs.add(tokens[1].toFloatOrNull() ?: 0f)
                    uvs.add(1f - (tokens[2].toFloatOrNull() ?: 0f))
                }
                "f" -> {
                    if (tokens.size >= 4 && triCount < MAX_TRIANGLES) {
                        val corners = tokens.drop(1)
                        val vCount = verts.size / 3
                        val nCount = norms.size / 3
                        val tCount = uvs.size / 2
                        // Fan triangulation for triangles, quads, and convex n-gons
                        for (i in 1 until corners.size - 1) {
                            if (triCount >= MAX_TRIANGLES) break
                            val tri = arrayOf(corners[0], corners[i], corners[i + 1])
                            for (c in tri) {
                                val parts = c.split('/')
                                val vi = resolveObjIndex(parts[0].toIntOrNull() ?: 0, vCount)
                                if (vi in 0 until vCount) {
                                    outPos.add(verts[vi * 3])
                                    outPos.add(verts[vi * 3 + 1])
                                    outPos.add(verts[vi * 3 + 2])
                                } else {
                                    outPos.add(0f); outPos.add(0f); outPos.add(0f)
                                }

                                val ti = if (parts.size >= 2) resolveObjIndex(parts[1].toIntOrNull() ?: 0, tCount) else -1
                                if (ti in 0 until tCount) {
                                    hasAnyUv = true
                                    outUv.add(uvs[ti * 2])
                                    outUv.add(uvs[ti * 2 + 1])
                                } else {
                                    outUv.add(0f); outUv.add(0f)
                                }

                                val ni = if (parts.size >= 3) resolveObjIndex(parts[2].toIntOrNull() ?: 0, nCount) else -1
                                if (ni in 0 until nCount) {
                                    hasAnyNormal = true
                                    outNorm.add(norms[ni * 3])
                                    outNorm.add(norms[ni * 3 + 1])
                                    outNorm.add(norms[ni * 3 + 2])
                                } else {
                                    outNorm.add(0f); outNorm.add(1f); outNorm.add(0f)
                                }
                            }
                            triCount++
                        }
                    }
                }
            }
        }

        require(triCount > 0) { "No valid triangles found in OBJ file." }

        val posArr = outPos.toFloatArray()
        val normArr = if (hasAnyNormal) outNorm.toFloatArray() else MeshGeometryUtils.computeNormals(posArr, smooth = true)
        MeshGeometryUtils.ensureOutwardWinding(posArr, normArr)
        val uvArr = if (hasAnyUv) outUv.toFloatArray() else FloatArray(0)

        val part = MeshPart(
            name = title,
            positions = posArr,
            normals = normArr,
            texCoords = uvArr,
            baseColor = floatArrayOf(0.84f, 0.91f, 1.0f, 1.0f),
            role = PartRole.BODY,
            outlineEnabled = true,
            outlineThickness = 0.008f
        )
        val normalized = MeshGeometryUtils.normalizeToStage(listOf(part))
        return Model3DAsset(
            title = title,
            author = "",
            parts = normalized,
            vertexCount = posArr.size / 3,
            triangleCount = triCount,
            hasTexture = false
        )
    }

    private fun resolveObjIndex(raw: Int, count: Int): Int {
        return when {
            raw > 0 -> raw - 1
            raw < 0 -> count + raw
            else -> -1
        }
    }

    fun parseGlb(bytes: ByteArray, fallbackTitle: String): Model3DAsset {
        require(bytes.size >= 20) { "Invalid GLB/VRM header (too small)." }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.int
        val version = bb.int
        val totalLen = bb.int
        require(magic == GLB_MAGIC && version == 2) { "Not a valid glTF 2.0 binary (.glb/.vrm) file." }
        val endOffset = minOf(bytes.size, totalLen)

        var jsonStr: String? = null
        var binChunk: ByteArray? = null

        var offset = 12
        while (offset + 8 <= endOffset) {
            bb.position(offset)
            val chunkLen = bb.int
            val chunkType = bb.int
            val dataStart = offset + 8
            val dataEnd = (dataStart + chunkLen).coerceAtMost(bytes.size)
            if (chunkType == CHUNK_JSON) {
                jsonStr = String(bytes, dataStart, dataEnd - dataStart, Charsets.UTF_8)
            } else if (chunkType == CHUNK_BIN && binChunk == null) {
                binChunk = bytes.copyOfRange(dataStart, dataEnd)
            }
            offset = dataEnd
        }

        require(jsonStr != null) { "GLB/VRM is missing JSON chunk." }
        return buildFromGltf(JSONObject(jsonStr), listOfNotNull(binChunk), fallbackTitle)
    }

    fun parseGltfJson(jsonText: String, fallbackTitle: String): Model3DAsset {
        val root = JSONObject(jsonText)
        val buffersArr = root.optJSONArray("buffers") ?: JSONArray()
        val buffers = ArrayList<ByteArray>(buffersArr.length())
        for (i in 0 until buffersArr.length()) {
            val buf = buffersArr.getJSONObject(i)
            val uri = buf.optString("uri", "")
            if (uri.startsWith("data:")) {
                val base64 = uri.substringAfter(",")
                buffers.add(Base64.decode(base64, Base64.DEFAULT))
            } else {
                throw IllegalArgumentException(
                    "External .bin buffer '$uri' not bundled. Export as single-file .glb or .vrm instead."
                )
            }
        }
        return buildFromGltf(root, buffers, fallbackTitle)
    }

    private fun buildFromGltf(root: JSONObject, buffers: List<ByteArray>, fallbackTitle: String): Model3DAsset {
        // Extract VRM 0.x or 1.0 title/author metadata when available
        var title = fallbackTitle
        var author = ""
        val extensions = root.optJSONObject("extensions")
        extensions?.optJSONObject("VRM")?.optJSONObject("meta")?.let { meta ->
            val t = meta.optString("title", "").trim()
            val a = meta.optString("author", "").trim()
            if (t.isNotEmpty()) title = t
            if (a.isNotEmpty()) author = a
        }
        extensions?.optJSONObject("VRMC_vrm")?.optJSONObject("meta")?.let { meta ->
            val t = meta.optString("name", "").trim()
            val authors = meta.optJSONArray("authors")
            val a = if (authors != null && authors.length() > 0) authors.optString(0, "").trim() else ""
            if (t.isNotEmpty()) title = t
            if (a.isNotEmpty()) author = a
        }

        val bufferViews = root.optJSONArray("bufferViews") ?: JSONArray()
        val accessors = root.optJSONArray("accessors") ?: JSONArray()
        val meshes = root.optJSONArray("meshes") ?: JSONArray()
        val materials = root.optJSONArray("materials") ?: JSONArray()
        val textures = root.optJSONArray("textures") ?: JSONArray()
        val images = root.optJSONArray("images") ?: JSONArray()
        val nodes = root.optJSONArray("nodes") ?: JSONArray()

        val imageCache = HashMap<Int, ByteArray?>()
        val parts = ArrayList<MeshPart>()
        var totalTris = 0

        fun readImageBytes(imageIndex: Int): ByteArray? {
            if (imageCache.containsKey(imageIndex)) return imageCache[imageIndex]
            val imgObj = images.optJSONObject(imageIndex) ?: return null
            val result: ByteArray? = when {
                imgObj.has("bufferView") -> {
                    val bvIdx = imgObj.getInt("bufferView")
                    val bv = bufferViews.optJSONObject(bvIdx)
                    if (bv != null) {
                        val bIdx = bv.optInt("buffer", 0)
                        val buf = buffers.getOrNull(bIdx)
                        if (buf != null) {
                            val off = bv.optInt("byteOffset", 0)
                            val len = bv.optInt("byteLength", 0)
                            if (off >= 0 && len > 0 && off + len <= buf.size) {
                                buf.copyOfRange(off, off + len)
                            } else null
                        } else null
                    } else null
                }
                imgObj.optString("uri", "").startsWith("data:") -> {
                    runCatching {
                        Base64.decode(imgObj.getString("uri").substringAfter(","), Base64.DEFAULT)
                    }.getOrNull()
                }
                else -> null
            }
            imageCache[imageIndex] = result
            return result
        }

        fun visitNode(nodeIdx: Int, parentMat: FloatArray) {
            if (totalTris >= MAX_TRIANGLES) return
            val node = nodes.optJSONObject(nodeIdx) ?: return
            val localMat = computeNodeMatrix(node)
            val worldMat = multiplyMat4(parentMat, localMat)

            if (node.has("mesh")) {
                val meshObj = meshes.optJSONObject(node.getInt("mesh"))
                val primitives = meshObj?.optJSONArray("primitives")
                if (primitives != null) {
                    for (pi in 0 until primitives.length()) {
                        if (totalTris >= MAX_TRIANGLES) break
                        val prim = primitives.optJSONObject(pi) ?: continue
                        val mode = prim.optInt("mode", 4) // 4 = TRIANGLES
                        if (mode != 4) continue
                        val attrs = prim.optJSONObject("attributes") ?: continue
                        if (!attrs.has("POSITION")) continue

                        val posRaw = readFloatAccessor(attrs.getInt("POSITION"), accessors, bufferViews, buffers, 3) ?: continue
                        val normRaw = if (attrs.has("NORMAL")) {
                            readFloatAccessor(attrs.getInt("NORMAL"), accessors, bufferViews, buffers, 3)
                        } else null
                        val uvRaw = if (attrs.has("TEXCOORD_0")) {
                            readFloatAccessor(attrs.getInt("TEXCOORD_0"), accessors, bufferViews, buffers, 2)
                        } else null

                        val vCount = posRaw.size / 3
                        val indices = if (prim.has("indices")) {
                            readIndexAccessor(prim.getInt("indices"), accessors, bufferViews, buffers)
                        } else {
                            IntArray(vCount) { it }
                        } ?: continue

                        val maxAllowedTris = MAX_TRIANGLES - totalTris
                        val usableTris = minOf(indices.size / 3, maxAllowedTris)
                        if (usableTris <= 0) continue

                        val outPos = FloatArray(usableTris * 9)
                        val outNorm = FloatArray(usableTris * 9)
                        val outUv = if (uvRaw != null) FloatArray(usableTris * 6) else FloatArray(0)

                        for (t in 0 until usableTris) {
                            for (c in 0 until 3) {
                                val idx = indices[t * 3 + c]
                                if (idx !in 0 until vCount) continue
                                val px = posRaw[idx * 3]
                                val py = posRaw[idx * 3 + 1]
                                val pz = posRaw[idx * 3 + 2]
                                val di = t * 9 + c * 3
                                outPos[di] = worldMat[0] * px + worldMat[4] * py + worldMat[8] * pz + worldMat[12]
                                outPos[di + 1] = worldMat[1] * px + worldMat[5] * py + worldMat[9] * pz + worldMat[13]
                                outPos[di + 2] = worldMat[2] * px + worldMat[6] * py + worldMat[10] * pz + worldMat[14]

                                if (normRaw != null && idx * 3 + 2 < normRaw.size) {
                                    val nx = normRaw[idx * 3]
                                    val ny = normRaw[idx * 3 + 1]
                                    val nz = normRaw[idx * 3 + 2]
                                    val wnx = worldMat[0] * nx + worldMat[4] * ny + worldMat[8] * nz
                                    val wny = worldMat[1] * nx + worldMat[5] * ny + worldMat[9] * nz
                                    val wnz = worldMat[2] * nx + worldMat[6] * ny + worldMat[10] * nz
                                    val len = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-6f)
                                    outNorm[di] = wnx / len
                                    outNorm[di + 1] = wny / len
                                    outNorm[di + 2] = wnz / len
                                }

                                if (uvRaw != null && idx * 2 + 1 < uvRaw.size) {
                                    val uvi = t * 6 + c * 2
                                    outUv[uvi] = uvRaw[idx * 2]
                                    outUv[uvi + 1] = uvRaw[idx * 2 + 1]
                                }
                            }
                        }

                        val finalNorm = if (normRaw != null) outNorm else MeshGeometryUtils.computeNormals(outPos, smooth = true)

                        var baseColor = floatArrayOf(0.88f, 0.93f, 1.0f, 1.0f)
                        var texBytes: ByteArray? = null
                        if (prim.has("material")) {
                            val mat = materials.optJSONObject(prim.getInt("material"))
                            val pbr = mat?.optJSONObject("pbrMetallicRoughness")
                            pbr?.optJSONArray("baseColorFactor")?.let { cf ->
                                if (cf.length() >= 4) {
                                    baseColor = floatArrayOf(
                                        cf.optDouble(0, 1.0).toFloat(),
                                        cf.optDouble(1, 1.0).toFloat(),
                                        cf.optDouble(2, 1.0).toFloat(),
                                        cf.optDouble(3, 1.0).toFloat()
                                    )
                                }
                            }
                            pbr?.optJSONObject("baseColorTexture")?.let { texRef ->
                                val texIdx = texRef.optInt("index", -1)
                                val srcImgIdx = textures.optJSONObject(texIdx)?.optInt("source", -1) ?: -1
                                if (srcImgIdx >= 0 && uvRaw != null) {
                                    texBytes = readImageBytes(srcImgIdx)
                                }
                            }
                        }

                        parts.add(
                            MeshPart(
                                name = meshObj.optString("name", "part_${parts.size}"),
                                positions = outPos,
                                normals = finalNorm,
                                texCoords = if (texBytes != null) outUv else FloatArray(0),
                                baseColor = baseColor,
                                textureBytes = texBytes,
                                role = PartRole.BODY,
                                outlineEnabled = true,
                                outlineThickness = 0.0065f
                            )
                        )
                        totalTris += usableTris
                    }
                }
            }

            val children = node.optJSONArray("children")
            if (children != null) {
                for (i in 0 until children.length()) {
                    visitNode(children.getInt(i), worldMat)
                }
            }
        }

        val identity = identityMat4()
        val scenes = root.optJSONArray("scenes")
        val sceneIdx = root.optInt("scene", 0)
        val sceneNodes = scenes?.optJSONObject(sceneIdx)?.optJSONArray("nodes")
        if (sceneNodes != null) {
            for (i in 0 until sceneNodes.length()) {
                visitNode(sceneNodes.getInt(i), identity)
            }
        } else {
            for (i in 0 until nodes.length()) {
                visitNode(i, identity)
            }
        }

        require(parts.isNotEmpty() && totalTris > 0) { "No drawable triangle meshes found in file." }
        val normalized = MeshGeometryUtils.normalizeToStage(parts)
        return Model3DAsset(
            title = title,
            author = author,
            parts = normalized,
            vertexCount = normalized.sumOf { it.vertexCount },
            triangleCount = totalTris,
            hasTexture = normalized.any { it.textureBytes != null }
        )
    }

    private fun readFloatAccessor(
        accessorIdx: Int,
        accessors: JSONArray,
        bufferViews: JSONArray,
        buffers: List<ByteArray>,
        components: Int
    ): FloatArray? {
        val acc = accessors.optJSONObject(accessorIdx) ?: return null
        val compType = acc.optInt("componentType", 0)
        if (compType != 5126) return null // FLOAT
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val bvIdx = acc.optInt("bufferView", -1)
        val bv = bufferViews.optJSONObject(bvIdx) ?: return null
        val buf = buffers.getOrNull(bv.optInt("buffer", 0)) ?: return null

        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", components * 4).coerceAtLeast(components * 4)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * components)

        for (i in 0 until count) {
            val pos = baseOffset + i * stride
            if (pos + components * 4 > buf.size) break
            bb.position(pos)
            for (c in 0 until components) {
                out[i * components + c] = bb.float
            }
        }
        return out
    }

    private fun readIndexAccessor(
        accessorIdx: Int,
        accessors: JSONArray,
        bufferViews: JSONArray,
        buffers: List<ByteArray>
    ): IntArray? {
        val acc = accessors.optJSONObject(accessorIdx) ?: return null
        val compType = acc.optInt("componentType", 0)
        val count = acc.optInt("count", 0)
        if (count <= 0) return null
        val bvIdx = acc.optInt("bufferView", -1)
        val bv = bufferViews.optJSONObject(bvIdx) ?: return null
        val buf = buffers.getOrNull(bv.optInt("buffer", 0)) ?: return null

        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        bb.position(baseOffset)

        when (compType) {
            5121 -> { // UNSIGNED_BYTE
                for (i in 0 until count) {
                    if (bb.remaining() < 1) break
                    out[i] = bb.get().toInt() and 0xFF
                }
            }
            5123 -> { // UNSIGNED_SHORT
                for (i in 0 until count) {
                    if (bb.remaining() < 2) break
                    out[i] = bb.short.toInt() and 0xFFFF
                }
            }
            5125 -> { // UNSIGNED_INT
                for (i in 0 until count) {
                    if (bb.remaining() < 4) break
                    out[i] = bb.int
                }
            }
            else -> return null
        }
        return out
    }

    private fun identityMat4(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )

    private fun computeNodeMatrix(node: JSONObject): FloatArray {
        node.optJSONArray("matrix")?.let { m ->
            if (m.length() == 16) {
                return FloatArray(16) { m.optDouble(it, if (it % 5 == 0) 1.0 else 0.0).toFloat() }
            }
        }
        val t = node.optJSONArray("translation")
        val tx = t?.optDouble(0, 0.0)?.toFloat() ?: 0f
        val ty = t?.optDouble(1, 0.0)?.toFloat() ?: 0f
        val tz = t?.optDouble(2, 0.0)?.toFloat() ?: 0f

        val s = node.optJSONArray("scale")
        val sx = s?.optDouble(0, 1.0)?.toFloat() ?: 1f
        val sy = s?.optDouble(1, 1.0)?.toFloat() ?: 1f
        val sz = s?.optDouble(2, 1.0)?.toFloat() ?: 1f

        val r = node.optJSONArray("rotation")
        val qx = r?.optDouble(0, 0.0)?.toFloat() ?: 0f
        val qy = r?.optDouble(1, 0.0)?.toFloat() ?: 0f
        val qz = r?.optDouble(2, 0.0)?.toFloat() ?: 0f
        val qw = r?.optDouble(3, 1.0)?.toFloat() ?: 1f

        val x2 = qx + qx; val y2 = qy + qy; val z2 = qz + qz
        val xx = qx * x2; val xy = qx * y2; val xz = qx * z2
        val yy = qy * y2; val yz = qy * z2; val zz = qz * z2
        val wx = qw * x2; val wy = qw * y2; val wz = qw * z2

        return floatArrayOf(
            (1f - (yy + zz)) * sx, (xy + wz) * sx, (xz - wy) * sx, 0f,
            (xy - wz) * sy, (1f - (xx + zz)) * sy, (yz + wx) * sy, 0f,
            (xz + wy) * sz, (yz - wx) * sz, (1f - (xx + yy)) * sz, 0f,
            tx, ty, tz, 1f
        )
    }

    private fun multiplyMat4(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) {
                    sum += a[k * 4 + row] * b[col * 4 + k]
                }
                out[col * 4 + row] = sum
            }
        }
        return out
    }

    fun copyLimited(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalArgumentException("File exceeds ${maxBytes / (1024 * 1024)} MB safety limit.")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
