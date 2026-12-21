package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.engine.Model3DParser
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Local zero-permission model storage under app-private filesDir.
 * Supports importing .glb, .vrm, .gltf, .obj 3D models via SAF OpenDocument
 * and custom 2D anime PNG/WebP/JPG sprites via Android Photo Picker.
 */
class CustomModelRepository(private val context: Context) {

    private val rootDir: File = File(context.filesDir, "custom_models").apply { mkdirs() }
    private val registryFile: File = File(rootDir, "registry.json")
    private val prefs = context.getSharedPreferences("aiko_model_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ACTIVE_MODEL_ID = "active_model_id"
        private const val MAX_IMAGE_BYTES = 12L * 1024L * 1024L
        private const val MAX_SPRITE_HEIGHT = 960
    }

    fun getActiveModelId(): String {
        return prefs.getString(KEY_ACTIVE_MODEL_ID, CharacterModelInfo.BUILTIN_2D_ID)
            ?: CharacterModelInfo.BUILTIN_2D_ID
    }

    fun setActiveModelId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_MODEL_ID, id).apply()
    }

    fun loadAllModels(): List<CharacterModelInfo> {
        val list = mutableListOf(CharacterModelInfo.builtIn2D, CharacterModelInfo.builtIn3D)
        val custom = readRegistry().filter { info ->
            info.primaryPath?.let { File(it).exists() } == true
        }
        list.addAll(custom)
        return list
    }

    fun import3DModel(uri: Uri): Result<CharacterModelInfo> {
        return runCatching {
            val displayName = resolveDisplayName(uri) ?: "custom_model.glb"
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val cleanBase = displayName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9 _-]"), "")
                .trim()
                .ifEmpty { "Custom 3D" }
                .take(36)

            val id = "m3d_${UUID.randomUUID().toString().take(8)}"
            val modelDir = File(rootDir, id).apply { mkdirs() }

            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                Model3DParser.copyLimited(stream, Model3DParser.MAX_FILE_BYTES)
            } ?: throw IllegalArgumentException("Could not open selected file.")

            // Auto-detect GLB/VRM header even if provider omits file extension
            val resolvedExt = when {
                ext == "vrm" -> "vrm"
                ext == "glb" -> "glb"
                ext == "gltf" -> "gltf"
                ext == "obj" -> "obj"
                Model3DParser.isGlbHeader(bytes) -> "glb"
                else -> throw IllegalArgumentException("Please select a .vrm, .glb, .gltf, or .obj 3D model file.")
            }

            val destFile = File(modelDir, "model.$resolvedExt")
            destFile.writeBytes(bytes)

            val parsed = Model3DParser.parseFile(destFile, fallbackTitle = cleanBase).getOrElse { err ->
                modelDir.deleteRecursively()
                throw err
            }

            val kind = when (resolvedExt) {
                "vrm" -> CharacterModelKind.CUSTOM_3D_VRM
                "glb" -> CharacterModelKind.CUSTOM_3D_GLB
                "gltf" -> CharacterModelKind.CUSTOM_3D_GLTF
                else -> CharacterModelKind.CUSTOM_3D_OBJ
            }

            val info = CharacterModelInfo(
                id = id,
                name = parsed.title.ifBlank { cleanBase }.take(36),
                kind = kind,
                primaryPath = destFile.absolutePath,
                subtitle = "${parsed.triangleCount} tris · ${if (parsed.hasTexture) "Textured" else "Cel-shaded"}",
                author = parsed.author,
                fileSizeBytes = destFile.length(),
                vertexCount = parsed.vertexCount,
                triangleCount = parsed.triangleCount,
                hasTexture = parsed.hasTexture,
                isBuiltIn = false,
                createdAtMs = System.currentTimeMillis()
            )

            val current = readRegistry().toMutableList()
            current.add(0, info)
            writeRegistry(current)
            info
        }
    }

    fun import2DModel(uri: Uri, nameHint: String? = null): Result<CharacterModelInfo> {
        return runCatching {
            val rawName = nameHint ?: resolveDisplayName(uri)?.substringBeforeLast('.') ?: "Custom 2D"
            val cleanName = rawName.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifEmpty { "Custom 2D" }.take(32)
            val id = "m2d_${UUID.randomUUID().toString().take(8)}"
            val modelDir = File(rootDir, id).apply { mkdirs() }
            val destFile = File(modelDir, "idle.png")

            val dims = saveResizedPng(uri, destFile).getOrElse { err ->
                modelDir.deleteRecursively()
                throw err
            }

            val info = CharacterModelInfo(
                id = id,
                name = cleanName,
                kind = CharacterModelKind.CUSTOM_2D,
                primaryPath = destFile.absolutePath,
                subtitle = "Custom 2D sprite · ${dims.first}×${dims.second}",
                fileSizeBytes = destFile.length(),
                isBuiltIn = false,
                createdAtMs = System.currentTimeMillis()
            )

            val current = readRegistry().toMutableList()
            current.add(0, info)
            writeRegistry(current)
            info
        }
    }

    fun update2DPoseSlot(modelId: String, slot: SpritePoseSlot, uri: Uri): Result<CharacterModelInfo> {
        return runCatching {
            val current = readRegistry().toMutableList()
            val idx = current.indexOfFirst { it.id == modelId }
            require(idx >= 0) { "Model not found." }
            val existing = current[idx]
            require(existing.kind == CharacterModelKind.CUSTOM_2D) { "Pose slots are only for 2D models." }

            val modelDir = File(rootDir, modelId).apply { mkdirs() }
            val fileName = when (slot) {
                SpritePoseSlot.IDLE -> "idle.png"
                SpritePoseSlot.WALK -> "walk.png"
                SpritePoseSlot.SING -> "sing.png"
            }
            val destFile = File(modelDir, fileName)
            saveResizedPng(uri, destFile).getOrThrow()

            val updated = when (slot) {
                SpritePoseSlot.IDLE -> existing.copy(primaryPath = destFile.absolutePath)
                SpritePoseSlot.WALK -> existing.copy(walkSpritePath = destFile.absolutePath)
                SpritePoseSlot.SING -> existing.copy(singSpritePath = destFile.absolutePath)
            }
            val poseCount = listOfNotNull(updated.primaryPath, updated.walkSpritePath, updated.singSpritePath).size
            val finalItem = updated.copy(subtitle = "Custom 2D sprite · $poseCount ${if (poseCount == 1) "pose" else "poses"}")
            current[idx] = finalItem
            writeRegistry(current)
            finalItem
        }
    }

    fun renameModel(modelId: String, newName: String): List<CharacterModelInfo> {
        val clean = newName.trim().take(36)
        if (clean.isEmpty()) return loadAllModels()
        val current = readRegistry().map { if (it.id == modelId) it.copy(name = clean) else it }
        writeRegistry(current)
        return loadAllModels()
    }

    fun deleteModel(modelId: String): List<CharacterModelInfo> {
        val current = readRegistry().filterNot { it.id == modelId }
        writeRegistry(current)
        val dir = File(rootDir, modelId)
        if (dir.exists() && dir.canonicalPath.startsWith(rootDir.canonicalPath)) {
            dir.deleteRecursively()
        }
        if (getActiveModelId() == modelId) {
            setActiveModelId(CharacterModelInfo.BUILTIN_2D_ID)
        }
        return loadAllModels()
    }

    private fun saveResizedPng(uri: Uri, destFile: File): Result<Pair<Int, Int>> = runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            Model3DParser.copyLimited(stream, MAX_IMAGE_BYTES)
        } ?: throw IllegalArgumentException("Could not open selected image.")

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        require(boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) { "Selected file is not a valid image." }

        var sample = 1
        while (boundsOpts.outHeight / sample > MAX_SPRITE_HEIGHT * 2 || boundsOpts.outWidth / sample > MAX_SPRITE_HEIGHT * 2) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: throw IllegalArgumentException("Failed to decode image.")

        val finalBmp = if (decoded.height > MAX_SPRITE_HEIGHT) {
            val ratio = MAX_SPRITE_HEIGHT.toFloat() / decoded.height.toFloat()
            val tw = (decoded.width * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, tw, MAX_SPRITE_HEIGHT, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else decoded

        FileOutputStream(destFile).use { fos ->
            finalBmp.compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        val dims = finalBmp.width to finalBmp.height
        finalBmp.recycle()
        dims
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun readRegistry(): List<CharacterModelInfo> {
        if (!registryFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(registryFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val kind = runCatching { CharacterModelKind.valueOf(o.getString("kind")) }
                        .getOrDefault(CharacterModelKind.CUSTOM_3D_GLB)
                    add(
                        CharacterModelInfo(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            kind = kind,
                            primaryPath = o.optString("primaryPath").takeIf { it.isNotBlank() },
                            walkSpritePath = o.optString("walkSpritePath").takeIf { it.isNotBlank() },
                            singSpritePath = o.optString("singSpritePath").takeIf { it.isNotBlank() },
                            subtitle = o.optString("subtitle", ""),
                            author = o.optString("author", ""),
                            fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                            vertexCount = o.optInt("vertexCount", 0),
                            triangleCount = o.optInt("triangleCount", 0),
                            hasTexture = o.optBoolean("hasTexture", false),
                            isBuiltIn = false,
                            createdAtMs = o.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeRegistry(items: List<CharacterModelInfo>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("kind", item.kind.name)
                    put("primaryPath", item.primaryPath ?: "")
                    put("walkSpritePath", item.walkSpritePath ?: "")
                    put("singSpritePath", item.singSpritePath ?: "")
                    put("subtitle", item.subtitle)
                    put("author", item.author)
                    put("fileSizeBytes", item.fileSizeBytes)
                    put("vertexCount", item.vertexCount)
                    put("triangleCount", item.triangleCount)
                    put("hasTexture", item.hasTexture)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        registryFile.writeText(arr.toString(), Charsets.UTF_8)
    }
}
