package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AccentColorPreset(val label: String, val darkPrimary: Color, val lightPrimary: Color) {
    CYAN("Electric Cyan", ElectricCyan, CyanLight),
    TEAL("Matrix Teal", MatrixTeal, TealLight),
    AMBER("Amber Pulse", AmberPulse, AmberLight),
    COBALT("Cobalt Blue", CobaltBlue, CobaltLight)
}

val NexbarShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun NexbarTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPreset: AccentColorPreset = AccentColorPreset.CYAN,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) {
        val container = when (accentPreset) {
            AccentColorPreset.CYAN -> ElectricCyanDarkContainer
            AccentColorPreset.TEAL -> MatrixTealDarkContainer
            AccentColorPreset.AMBER -> AmberDarkContainer
            AccentColorPreset.COBALT -> CobaltDarkContainer
        }
        val secondary = if (accentPreset == AccentColorPreset.TEAL) ElectricCyan else MatrixTeal
        darkColorScheme(
            primary = accentPreset.darkPrimary,
            onPrimary = CharcoalVoid,
            primaryContainer = container,
            onPrimaryContainer = accentPreset.darkPrimary,
            secondary = secondary,
            onSecondary = CharcoalVoid,
            secondaryContainer = MatrixTealDarkContainer,
            onSecondaryContainer = secondary,
            tertiary = StatusInfo,
            onTertiary = CharcoalVoid,
            background = CharcoalVoid,
            onBackground = TextPrimaryDark,
            surface = ObsidianSurface,
            onSurface = TextPrimaryDark,
            surfaceVariant = ElevatedSlate,
            onSurfaceVariant = TextSecondaryDark,
            surfaceContainerLowest = CharcoalVoid,
            surfaceContainerLow = ObsidianSurface,
            surfaceContainer = SlateSurfaceContainer,
            surfaceContainerHigh = ElevatedSlate,
            outline = TextMutedDark,
            outlineVariant = HairlineBorder,
            error = StatusError,
            onError = Color.White,
            errorContainer = StatusErrorContainer,
            onErrorContainer = StatusError
        )
    } else {
        lightColorScheme(
            primary = accentPreset.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = accentPreset.lightPrimary.copy(alpha = 0.14f),
            onPrimaryContainer = accentPreset.lightPrimary,
            secondary = TealLight,
            onSecondary = Color.White,
            secondaryContainer = TealLight.copy(alpha = 0.14f),
            onSecondaryContainer = TealLight,
            background = LightCanvas,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightSurfaceContainer,
            onSurfaceVariant = TextSecondaryLight,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightCanvas,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = Color(0xFFDCE5EE),
            outline = Color(0xFF94A3B8),
            outlineVariant = LightBorder,
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF991B1B)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NexbarShapes,
        content = content
    )
}
