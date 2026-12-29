package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ElectricCyan400,
    onPrimary = MidnightNavy950,
    primaryContainer = ElectricCyan900,
    onPrimaryContainer = ElectricCyan300,
    secondary = RestrainedTeal400,
    onSecondary = MidnightNavy950,
    secondaryContainer = RestrainedTeal900,
    onSecondaryContainer = RestrainedTeal200,
    tertiary = IndigoAccent400,
    onTertiary = MidnightNavy950,
    tertiaryContainer = IndigoAccent900,
    onTertiaryContainer = SoftWhite,
    background = MidnightNavy900,
    onBackground = SoftWhite,
    surface = MidnightNavy800,
    onSurface = SoftWhite,
    surfaceVariant = MidnightNavy700,
    onSurfaceVariant = SilverGrey300,
    surfaceContainerLowest = MidnightNavy950,
    surfaceContainerLow = MidnightNavy900,
    surfaceContainer = MidnightNavy800,
    surfaceContainerHigh = MidnightNavy700,
    surfaceContainerHighest = IndigoSurface600,
    outline = SlateBorderDark,
    outlineVariant = MidnightNavy700,
    error = StatusCritical,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = DeepCyan700,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = DeepTeal700,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = DeepIndigo700,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF1E1B4B),
    background = ClinicalPorcelain,
    onBackground = DeepSlate900,
    surface = ClinicalWhite,
    onSurface = DeepSlate900,
    surfaceVariant = ClinicalSurfaceVar,
    onSurfaceVariant = MutedSlate600,
    surfaceContainerLowest = ClinicalWhite,
    surfaceContainerLow = ClinicalPorcelain,
    surfaceContainer = ClinicalWhite,
    surfaceContainerHigh = ClinicalSurfaceVar,
    surfaceContainerHighest = Color(0xFFD8E3F2),
    outline = SlateBorderLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val TrialForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class ClinicalStatusColors(
    val approved: Color = StatusApproved,
    val warning: Color = StatusWarning,
    val critical: Color = StatusCritical,
    val candidate: Color = StatusCandidate,
    val info: Color = StatusInfo,
    val isDark: Boolean = true
)

val LocalClinicalColors = staticCompositionLocalOf { ClinicalStatusColors() }

@Composable
fun TrialForgeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val clinicalColors = ClinicalStatusColors(isDark = darkTheme)

    CompositionLocalProvider(LocalClinicalColors provides clinicalColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TrialForgeTypography,
            shapes = TrialForgeShapes,
            content = content
        )
    }
}
