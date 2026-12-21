package com.example.data

enum class CharacterModelKind(val formatBadge: String, val is3D: Boolean) {
    BUILTIN_2D("2D", false),
    BUILTIN_3D("3D", true),
    CUSTOM_2D("PNG", false),
    CUSTOM_3D_GLB("GLB", true),
    CUSTOM_3D_VRM("VRM", true),
    CUSTOM_3D_OBJ("OBJ", true),
    CUSTOM_3D_GLTF("GLTF", true)
}

enum class SpritePoseSlot {
    IDLE,
    WALK,
    SING
}

data class CharacterModelInfo(
    val id: String,
    val name: String,
    val kind: CharacterModelKind,
    val primaryPath: String? = null,
    val walkSpritePath: String? = null,
    val singSpritePath: String? = null,
    val subtitle: String = "",
    val author: String = "",
    val fileSizeBytes: Long = 0L,
    val vertexCount: Int = 0,
    val triangleCount: Int = 0,
    val hasTexture: Boolean = false,
    val isBuiltIn: Boolean = false,
    val createdAtMs: Long = 0L
) {
    val is3D: Boolean get() = kind.is3D

    companion object {
        const val BUILTIN_2D_ID = "builtin_aiko_2d"
        const val BUILTIN_3D_ID = "builtin_aiko_3d"

        val builtIn2D = CharacterModelInfo(
            id = BUILTIN_2D_ID,
            name = "Aiko 2D",
            kind = CharacterModelKind.BUILTIN_2D,
            subtitle = "Studio full-body anime · 3 poses (idle, walk, sing)",
            author = "Built-in",
            isBuiltIn = true
        )

        val builtIn3D = CharacterModelInfo(
            id = BUILTIN_3D_ID,
            name = "Aiko 3D Regal",
            kind = CharacterModelKind.BUILTIN_3D,
            subtitle = "Tall 1:7.2 Hydro-idol toon rig · 360° orbit",
            author = "Built-in",
            isBuiltIn = true
        )
    }
}

data class ModelImportState(
    val isImporting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)
