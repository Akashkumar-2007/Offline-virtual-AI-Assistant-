package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AikoColorScheme = darkColorScheme(
    primary = SakuraPink,
    onPrimary = StageVoid,
    primaryContainer = SakuraDeep,
    onPrimaryContainer = SakuraSoft,
    secondary = CyberCyan,
    onSecondary = StageVoid,
    secondaryContainer = CyberCyanDeep,
    onSecondaryContainer = CyberCyanSoft,
    tertiary = LavenderStar,
    onTertiary = StageVoid,
    background = StageVoid,
    onBackground = TextPrimary,
    surface = StageIndigo,
    onSurface = TextPrimary,
    surfaceVariant = StageCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StageVoid,
    surfaceContainerLow = StageIndigo,
    surfaceContainer = StageCard,
    surfaceContainerHigh = StageCardHigh,
    surfaceContainerHighest = StagePlum,
    outline = StageOutline,
    outlineVariant = StageOutlineSubtle,
    error = CoralWarn,
    onError = StageVoid
)

private val AikoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    // Keep Midnight Idol Stage dark theme consistently for AMOLED battery savings on Unisoc T760 devices
    MaterialTheme(
        colorScheme = AikoColorScheme,
        typography = AikoTypography,
        shapes = AikoShapes,
        content = content
    )
}
