package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.PowerProfile
import com.example.data.QuantBenchmarkResult
import com.example.data.QuantPrecision
import com.example.ui.MainUiState
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.LavenderStar
import com.example.ui.theme.MintSafe
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StageCard
import com.example.ui.theme.StageCardHigh
import com.example.ui.theme.StageOutlineSubtle
import com.example.ui.theme.StageVoid
import com.example.ui.theme.StarGold
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PerfTuneScreen(
    state: MainUiState,
    onSelectPrecision: (QuantPrecision) -> Unit,
    onRunBenchmark: () -> Unit,
    onSelectPowerProfile: (PowerProfile) -> Unit,
    onToggleIdleDrop: () -> Unit,
    onToggleParticles: () -> Unit,
    onToggleTts: () -> Unit,
    onPitchChange: (Float) -> Unit,
    onRateChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tel = state.telemetry
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Unisoc T760 Optimizer",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "100% offline inference, zero-allocation GPU Canvas, and adaptive battery scaling.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Detected SoC & Live Telemetry Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StageCard,
                    border = BorderStroke(
                        1.dp,
                        if (tel.isT760Detected) MintSafe.copy(alpha = 0.6f) else CyberCyan.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tel.socLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (tel.isT760Detected) {
                                        "Unisoc T760 profile active · A76/A55 + Mali-G57"
                                    } else {
                                        "${tel.cpuCores} cores · Running T760-tuned offline pipeline"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (tel.isT760Detected) MintSafe else CyberCyan
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MintSafe.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "OFFLINE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintSafe,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                icon = Icons.Rounded.Speed,
                                label = if (tel.isIdleThrottled) "Idle FPS" else "Live FPS",
                                value = "${tel.measuredFps.roundToInt()} / ${tel.targetFps}",
                                sub = String.format(Locale.US, "%.1f ms/frame", tel.frameTimeMs),
                                accent = CyberCyan,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                icon = Icons.Rounded.Memory,
                                label = "JVM / Native",
                                value = String.format(Locale.US, "%.0f / %.0f MB", tel.jvmUsedMb, tel.nativeHeapMb),
                                sub = "Free RAM ${tel.systemAvailMb} MB",
                                accent = LavenderStar,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricTile(
                                icon = if (tel.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatterySaver,
                                label = "Battery",
                                value = "${tel.batteryPercent}%",
                                sub = String.format(Locale.US, "%.1f°C · %s", tel.batteryTempC, if (tel.isSystemPowerSave) "OS Saver" else "Normal"),
                                accent = if (tel.batteryPercent < 25) StarGold else MintSafe,
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                icon = Icons.Rounded.Memory,
                                label = "Render Path",
                                value = if (state.activeModel.is3D) "GLES2 3D" else "2.5D GPU",
                                sub = if (state.activeModel.is3D) {
                                    "${state.active3DAsset?.triangleCount ?: 0} tris · Toon"
                                } else {
                                    "${state.activeModel.kind.formatBadge} sprites"
                                },
                                accent = SakuraPink,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Model Quantization Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StageCard,
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Model Quantization",
                            style = MaterialTheme.typography.titleMedium,
                            color = SakuraPink
                        )
                        Text(
                            text = "Switch the active intent/emotion matrix kernel between 4-bit packed nibbles, symmetric INT8, and FP32.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuantPrecision.entries.forEach { prec ->
                                FilterChip(
                                    selected = state.precision == prec,
                                    onClick = { onSelectPrecision(prec) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quant_chip_${prec.shortName.lowercase()}"),
                                    label = { Text(prec.shortName, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StageCardHigh,
                                        selectedContainerColor = SakuraPink.copy(alpha = 0.24f),
                                        selectedLabelColor = SakuraPink
                                    )
                                )
                            }
                        }

                        if (state.benchmarks.isNotEmpty()) {
                            val maxBytes = state.benchmarks.maxOf { it.weightBytes }.coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.benchmarks.forEach { b ->
                                    BenchmarkRow(
                                        result = b,
                                        isSelected = b.precision == state.precision,
                                        byteRatio = b.weightBytes.toFloat() / maxBytes.toFloat()
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onRunBenchmark,
                            enabled = !state.isBenchmarking,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("run_quant_benchmark_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SakuraPink,
                                contentColor = StageVoid
                            )
                        ) {
                            Text(if (state.isBenchmarking) "Benchmarking 250 runs…" else "Run On-Device Quant Benchmark")
                        }
                    }
                }
            }

            // Battery & Frame-Rate Governor Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StageCard,
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Battery & Frame Governor",
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberCyan
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PowerProfile.entries.forEach { profile ->
                                FilterChip(
                                    selected = state.powerProfile == profile,
                                    onClick = { onSelectPowerProfile(profile) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("power_chip_${profile.name.lowercase()}"),
                                    label = { Text(profile.shortLabel, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StageCardHigh,
                                        selectedContainerColor = CyberCyan.copy(alpha = 0.22f),
                                        selectedLabelColor = CyberCyan
                                    )
                                )
                            }
                        }

                        ToggleRow(
                            title = "Idle FPS Throttling",
                            subtitle = "Drops canvas to ${state.powerProfile.idleFpsCap} FPS after 7s idle",
                            checked = state.idleDropEnabled,
                            onCheckedChange = { onToggleIdleDrop() },
                            testTag = "switch_idle_drop"
                        )
                        ToggleRow(
                            title = "Stage Particles & Notes",
                            subtitle = "Disable on Eco mode to trim Mali-G57 fill-rate",
                            checked = state.particlesEnabled,
                            onCheckedChange = { onToggleParticles() },
                            testTag = "switch_particles"
                        )
                    }
                }
            }

            // Offline Voice Engine Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StageCard,
                    border = BorderStroke(1.dp, StageOutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = LavenderStar,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Offline Voice Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = LavenderStar
                            )
                        }

                        ToggleRow(
                            title = "Spoken TTS Replies",
                            subtitle = if (state.voice.ttsReady) "System offline TTS ready" else "Subtitle lip-sync fallback active",
                            checked = state.ttsEnabled,
                            onCheckedChange = { onToggleTts() },
                            testTag = "switch_tts"
                        )

                        Text(
                            text = String.format(Locale.US, "Voice Pitch · %.2fx", state.ttsPitchScale),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = state.ttsPitchScale,
                            onValueChange = onPitchChange,
                            valueRange = 0.75f..1.35f,
                            colors = SliderDefaults.colors(thumbColor = SakuraPink, activeTrackColor = SakuraPink)
                        )

                        Text(
                            text = String.format(Locale.US, "Speaking Speed · %.2fx", state.ttsRateScale),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = state.ttsRateScale,
                            onValueChange = onRateChange,
                            valueRange = 0.75f..1.30f,
                            colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan)
                        )

                        OutlinedButton(
                            onClick = onTestVoice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_voice_button"),
                            border = BorderStroke(1.dp, LavenderStar.copy(alpha = 0.6f))
                        ) {
                            Text("Test Offline Voice", color = LavenderStar)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = StageCardHigh
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BenchmarkRow(
    result: QuantBenchmarkResult,
    isSelected: Boolean,
    byteRatio: Float
) {
    val barColor = when (result.precision) {
        QuantPrecision.INT4 -> MintSafe
        QuantPrecision.INT8 -> SakuraPink
        QuantPrecision.FP32 -> CyberCyan
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) barColor.copy(alpha = 0.12f) else StageCardHigh)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${result.precision.shortName} · ${result.weightBytes} B (${String.format(Locale.US, "%.1fx", result.compressionRatio)} smaller)",
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) barColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${result.avgLatencyMicros}μs · ${(result.cosineSimilarity * 100f).roundToInt()}% cos",
                style = MaterialTheme.typography.labelSmall,
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { byteRatio.coerceIn(0.05f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = barColor,
            trackColor = StageOutlineSubtle
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = StageVoid,
                checkedTrackColor = SakuraPink
            )
        )
    }
}
