package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppTab
import com.example.ui.AikoViewModel
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.PerfTuneScreen
import com.example.ui.screens.SongsScreen
import com.example.ui.screens.StageScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StageIndigo
import com.example.ui.theme.StageVoid

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                AikoApp()
            }
        }
    }
}

private data class NavEntry(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navEntries = listOf(
    NavEntry(AppTab.STAGE, R.string.tab_stage, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_stage"),
    NavEntry(AppTab.MODELS, R.string.tab_models, Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr, "nav_models"),
    NavEntry(AppTab.SONGS, R.string.tab_songs, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, "nav_songs"),
    NavEntry(AppTab.CHAT, R.string.tab_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    NavEntry(AppTab.PERF, R.string.tab_perf, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_perf")
)

@Composable
private fun AikoApp(vm: AikoViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.setMicPermissionDenied(!granted)
        if (granted) {
            vm.toggleMicListening()
        }
    }

    val handleMicClick: () -> Unit = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm || state.voice.isListening) {
            vm.setMicPermissionDenied(false)
            vm.toggleMicListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Sub-tab BackHandler returns cleanly to Stage before exiting
    BackHandler(enabled = state.activeTab != AppTab.STAGE) {
        vm.selectTab(AppTab.STAGE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = StageVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = StageIndigo.copy(alpha = 0.96f),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navEntries.forEach { entry ->
                            val selected = state.activeTab == entry.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(entry.tab) },
                                modifier = Modifier.testTag(entry.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = stringResource(entry.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(entry.labelRes),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = StageVoid,
                                    selectedTextColor = SakuraPink,
                                    indicatorColor = SakuraPink,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = StageIndigo,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navEntries.forEach { entry ->
                            val selected = state.activeTab == entry.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(entry.tab) },
                                modifier = Modifier.testTag(entry.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = stringResource(entry.labelRes)
                                    )
                                },
                                label = { Text(stringResource(entry.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = StageVoid,
                                    selectedTextColor = SakuraPink,
                                    indicatorColor = SakuraPink,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.activeTab) {
                        AppTab.STAGE -> StageScreen(
                            state = state,
                            onHeadPat = vm::onHeadPat,
                            onFaceTap = vm::onFaceTap,
                            onQuickAction = vm::handleUserMessage,
                            onStopSong = vm::stopSong,
                            onToggleTts = vm::toggleTts,
                            onMicClick = handleMicClick,
                            onDraftChange = vm::updateDraftText,
                            onSendDraft = vm::sendDraftMessage,
                            onOpenPerf = { vm.selectTab(AppTab.PERF) },
                            onOpenModels = { vm.selectTab(AppTab.MODELS) },
                            onQuickToggle2D3D = vm::quickToggle2D3D,
                            onResetCamera3D = vm::resetCamera3D,
                            onToggleOutline3D = vm::toggleOutline3D,
                            onToggleAutoWalk3D = vm::toggleAutoWalk3D,
                            onGrantMicClick = handleMicClick,
                            onFrameTelemetry = vm::onFrameTelemetry
                        )
                        AppTab.MODELS -> ModelsScreen(
                            state = state,
                            onSelectModel = vm::selectModel,
                            onImport3DUri = vm::import3DUri,
                            onImport2DUri = vm::import2DUri,
                            onUpdate2DPose = vm::update2DPose,
                            onRenameModel = vm::renameModel,
                            onDeleteModel = vm::deleteModel,
                            onDismissImportNotice = vm::dismissImportNotice,
                            onOpenStage = { vm.selectTab(AppTab.STAGE) }
                        )
                        AppTab.SONGS -> SongsScreen(
                            state = state,
                            onPlaySong = vm::playSong,
                            onStopSong = vm::stopSong,
                            onDanceStyleSelect = vm::setDanceStyle,
                            onOpenStage = { vm.selectTab(AppTab.STAGE) }
                        )
                        AppTab.CHAT -> ChatScreen(
                            state = state,
                            onDraftChange = vm::updateDraftText,
                            onSendDraft = vm::sendDraftMessage,
                            onMicClick = handleMicClick,
                            onClearChat = vm::clearChatHistory
                        )
                        AppTab.PERF -> PerfTuneScreen(
                            state = state,
                            onSelectPrecision = vm::setPrecision,
                            onRunBenchmark = vm::runQuantBenchmark,
                            onSelectPowerProfile = vm::setPowerProfile,
                            onToggleIdleDrop = vm::toggleIdleDrop,
                            onToggleParticles = vm::toggleParticles,
                            onToggleTts = vm::toggleTts,
                            onPitchChange = vm::setTtsPitch,
                            onRateChange = vm::setTtsRate,
                            onTestVoice = vm::testVoice
                        )
                    }
                }
            }
        }
    }
}
