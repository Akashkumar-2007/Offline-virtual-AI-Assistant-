package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CharacterModelInfo
import com.example.data.CharacterModelKind
import com.example.data.SpritePoseSlot
import com.example.ui.MainUiState
import com.example.ui.theme.CoralWarn
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.LavenderStar
import com.example.ui.theme.MintSafe
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StageCard
import com.example.ui.theme.StageCardHigh
import com.example.ui.theme.StageOutlineSubtle
import com.example.ui.theme.StageVoid
import java.io.File
import java.util.Locale

@Composable
fun ModelsScreen(
    state: MainUiState,
    onSelectModel: (String) -> Unit,
    onImport3DUri: (Uri) -> Unit,
    onImport2DUri: (Uri) -> Unit,
    onUpdate2DPose: (String, SpritePoseSlot, Uri) -> Unit,
    onRenameModel: (String, String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onDismissImportNotice: () -> Unit,
    onOpenStage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingPoseTarget by remember { mutableStateOf<Pair<String, SpritePoseSlot>?>(null) }
    var renameTarget by remember { mutableStateOf<CharacterModelInfo?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<CharacterModelInfo?>(null) }

    // Zero-permission SAF Document Picker for .vrm / .glb / .gltf / .obj
    val pick3DLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImport3DUri(uri)
    }

    // Zero-permission Android Photo Picker for custom 2D PNG/WebP/JPG sprites
    val pick2DLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val poseTarget = pendingPoseTarget
            pendingPoseTarget = null
            if (poseTarget != null) {
                onUpdate2DPose(poseTarget.first, poseTarget.second, uri)
            } else {
                onImport2DUri(uri)
            }
        } else {
            pendingPoseTarget = null
        }
    }

    val builtIns = remember(state.models) { state.models.filter { it.isBuiltIn } }
    val customModels = remember(state.models) { state.models.filterNot { it.isBuiltIn } }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Characters & 3D Models",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "100% offline · Switch between Aiko 2D, Aiko 3D, or import your own VRM, GLB, OBJ, or PNG sprites.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Import Action Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { pick3DLauncher.launch(arrayOf("*/*")) },
                        enabled = !state.importState.isImporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_3d_model_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SakuraPink,
                            contentColor = StageVoid
                        )
                    ) {
                        Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import 3D", maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = {
                            pendingPoseTarget = null
                            pick2DLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !state.importState.isImporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_2d_model_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import 2D", color = CyberCyan, maxLines = 1, softWrap = false)
                    }
                }
            }

            // Import Progress / Feedback Banner
            item {
                AnimatedVisibility(
                    visible = state.importState.isImporting || !state.importState.message.isNullOrBlank()
                ) {
                    val accent = if (state.importState.isError) CoralWarn else MintSafe
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.importState.isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = CyberCyan
                                )
                            }
                            Text(
                                text = state.importState.message ?: "Parsing model offline…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (!state.importState.isImporting) {
                                IconButton(onClick = onDismissImportNotice) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_dismiss),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Built-in Models Section
            item {
                Text(
                    text = "Built-in Characters",
                    style = MaterialTheme.typography.titleSmall,
                    color = CyberCyan,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(builtIns, key = { it.id }) { model ->
                ModelCard(
                    model = model,
                    isActive = model.id == state.activeModelId,
                    onUse = {
                        onSelectModel(model.id)
                        onOpenStage()
                    },
                    onAddWalkPose = null,
                    onAddSingPose = null,
                    onRename = null,
                    onDelete = null
                )
            }

            // Custom Models Section
            item {
                Text(
                    text = "Custom Library (${customModels.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = SakuraPink,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (customModels.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = StageCard,
                        border = BorderStroke(1.dp, StageOutlineSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = LavenderStar,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No custom models imported yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap Import 3D to load local .vrm, .glb, embedded .gltf, or .obj anime models (up to 28 MB), or Import 2D to add transparent PNG/WebP character sprites.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(customModels, key = { it.id }) { model ->
                    ModelCard(
                        model = model,
                        isActive = model.id == state.activeModelId,
                        onUse = {
                            onSelectModel(model.id)
                            onOpenStage()
                        },
                        onAddWalkPose = if (model.kind == CharacterModelKind.CUSTOM_2D) {
                            {
                                pendingPoseTarget = model.id to SpritePoseSlot.WALK
                                pick2DLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        } else null,
                        onAddSingPose = if (model.kind == CharacterModelKind.CUSTOM_2D) {
                            {
                                pendingPoseTarget = model.id to SpritePoseSlot.SING
                                pick2DLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        } else null,
                        onRename = {
                            renameTarget = model
                            renameDraft = model.name
                        },
                        onDelete = { deleteTarget = model }
                    )
                }
            }

            // Supported Formats Info Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StageCardHigh.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Unisoc T760 Format Guide",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyberCyan
                        )
                        Text(
                            text = "• .VRM / .GLB (recommended): Single-file high-detail anime 3D models with embedded textures, double-sided cel shading, and metadata.\n• .OBJ: Lightweight cel-shaded 3D geometry.\n• .PNG / .WebP: Custom 2D full-body avatar with optional Walk & Sing pose slots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Rename Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = StageCard,
            title = { Text("Rename model", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(36) },
                    singleLine = true,
                    label = { Text("Display name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = StageOutlineSubtle,
                        cursorColor = CyberCyan
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameModel(target.id, renameDraft)
                        renameTarget = null
                    }
                ) { Text("Save", color = CyberCyan) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = StageCard,
            title = { Text("Remove ${target.name}?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "This removes the imported copy stored inside the app. Your original file on the device stays untouched.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteModel(target.id)
                        deleteTarget = null
                    }
                ) { Text("Remove", color = CoralWarn) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun ModelCard(
    model: CharacterModelInfo,
    isActive: Boolean,
    onUse: () -> Unit,
    onAddWalkPose: (() -> Unit)?,
    onAddSingPose: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val accent = when {
        model.kind == CharacterModelKind.BUILTIN_3D -> CyberCyan
        model.is3D -> LavenderStar
        else -> SakuraPink
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUse)
            .testTag("model_card_${model.id}"),
        shape = RoundedCornerShape(22.dp),
        color = StageCard,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) accent else StageOutlineSubtle),
        tonalElevation = if (isActive) 6.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModelThumbnail(model = model, accent = accent)

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = model.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accent.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = model.kind.formatBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = model.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val metaLine = buildString {
                        if (model.author.isNotBlank()) append("By ${model.author}")
                        if (model.fileSizeBytes > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append(formatSize(model.fileSizeBytes))
                        }
                    }
                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Active model",
                        tint = MintSafe,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    TextButton(onClick = onUse, modifier = Modifier.testTag("use_model_${model.id}")) {
                        Text("Use", color = accent)
                    }
                }
            }

            // Custom 2D pose slot chips & edit/delete row
            if (onAddWalkPose != null || onRename != null || onDelete != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onAddWalkPose != null) {
                            PoseSlotChip(
                                label = if (model.walkSpritePath != null) "Walk ✓" else "Walk +",
                                icon = Icons.Rounded.DirectionsWalk,
                                filled = model.walkSpritePath != null,
                                onClick = onAddWalkPose
                            )
                        }
                        if (onAddSingPose != null) {
                            PoseSlotChip(
                                label = if (model.singSpritePath != null) "Sing ✓" else "Sing +",
                                icon = Icons.Rounded.MusicNote,
                                filled = model.singSpritePath != null,
                                onClick = onAddSingPose
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onRename != null) {
                            IconButton(
                                onClick = onRename,
                                modifier = Modifier.testTag("rename_model_${model.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Rename ${model.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_model_${model.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${model.name}",
                                    tint = CoralWarn.copy(alpha = 0.85f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PoseSlotChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    filled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (filled) MintSafe.copy(alpha = 0.16f) else StageCardHigh,
        border = BorderStroke(1.dp, if (filled) MintSafe.copy(alpha = 0.5f) else StageOutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) MintSafe else CyberCyan,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (filled) MintSafe else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ModelThumbnail(model: CharacterModelInfo, accent: Color) {
    val customBitmap = remember(model.primaryPath) {
        if (model.kind == CharacterModelKind.CUSTOM_2D && model.primaryPath != null) {
            runCatching {
                val f = File(model.primaryPath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply {
                    inSampleSize = 4
                }) else null
            }.getOrNull()
        } else null
    }

    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(listOf(accent.copy(alpha = 0.25f), StageVoid))
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            model.kind == CharacterModelKind.BUILTIN_2D -> {
                Image(
                    painter = painterResource(id = R.drawable.img_aiko_full_idle),
                    contentDescription = model.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = model.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.ViewInAr,
                    contentDescription = model.name,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
        else -> "$bytes B"
    }
}
