package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import com.example.data.HardwareTelemetry

/**
 * Reads genuine Android runtime memory, battery, thermal, SoC, and power-saver metrics.
 * Detects Unisoc T760 (UMS9620 / T760) to apply its tuned hardware profile automatically.
 */
class HardwareMonitor(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val memInfo = ActivityManager.MemoryInfo()
    private val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    val socLabel: String
    val isT760Detected: Boolean
    val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    init {
        val hw = Build.HARDWARE.orEmpty()
        val board = Build.BOARD.orEmpty()
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }
        val combined = "$soc $hw $board".uppercase()
        isT760Detected = combined.contains("T760") ||
            combined.contains("UMS9620") ||
            combined.contains("UNISOC") ||
            combined.contains("SP7731") ||
            combined.contains("SPRD")
        socLabel = when {
            combined.contains("T760") || combined.contains("UMS9620") -> "Unisoc T760 (A76/A55 · Mali-G57)"
            soc.isNotBlank() && soc != "UNKNOWN" -> soc
            hw.isNotBlank() -> hw.uppercase()
            else -> "ARMv8 ($cpuCores cores)"
        }
    }

    fun snapshot(
        measuredFps: Float,
        frameTimeMs: Float,
        targetFps: Int,
        isIdleThrottled: Boolean
    ): HardwareTelemetry {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
        val maxMb = rt.maxMemory() / (1024f * 1024f)
        val nativeMb = Debug.getNativeHeapAllocatedSize() / (1024f * 1024f)

        var availMb = 0L
        var totalMb = 0L
        activityManager?.let {
            it.getMemoryInfo(memInfo)
            availMb = memInfo.availMem / (1024L * 1024L)
            totalMb = memInfo.totalMem / (1024L * 1024L)
        }

        val batteryIntent = try {
            context.registerReceiver(null, batteryFilter)
        } catch (_: Throwable) {
            null
        }
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val powerSave = powerManager?.isPowerSaveMode == true

        return HardwareTelemetry(
            socLabel = socLabel,
            isT760Detected = isT760Detected,
            cpuCores = cpuCores,
            jvmUsedMb = usedMb,
            jvmMaxMb = maxMb,
            nativeHeapMb = nativeMb,
            systemAvailMb = availMb,
            systemTotalMb = totalMb,
            batteryPercent = batteryPct,
            batteryTempC = tempTenths / 10f,
            isCharging = charging,
            isSystemPowerSave = powerSave,
            measuredFps = measuredFps,
            frameTimeMs = frameTimeMs,
            targetFps = targetFps,
            isIdleThrottled = isIdleThrottled
        )
    }
}
