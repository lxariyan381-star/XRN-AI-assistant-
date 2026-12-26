package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val XrnDarkColorScheme = darkColorScheme(
    primary = XrnPurplePrimary,
    onPrimary = Color.White,
    primaryContainer = XrnPurpleContainerDark,
    onPrimaryContainer = XrnPurpleOnContainerDark,
    secondary = XrnNeonGreen,
    onSecondary = Color(0xFF031A10),
    secondaryContainer = XrnNeonGreenContainerDark,
    onSecondaryContainer = XrnNeonGreenOnContainerDark,
    tertiary = XrnPurpleGlow,
    onTertiary = Color.White,
    background = XrnDarkBg,
    onBackground = XrnDarkOnBg,
    surface = XrnDarkSurface,
    onSurface = XrnDarkOnBg,
    surfaceVariant = XrnDarkSurfaceElevated,
    onSurfaceVariant = XrnDarkOnSurfaceMuted,
    surfaceContainerLowest = Color(0xFF04070E),
    surfaceContainerLow = XrnDarkSurface,
    surfaceContainer = XrnDarkSurfaceElevated,
    surfaceContainerHigh = XrnDarkSurfaceBright,
    outline = XrnDarkOutline,
    outlineVariant = XrnDarkOutlineSubtle,
    error = XrnDarkError,
    onError = Color.White
)

private val XrnLightColorScheme = lightColorScheme(
    primary = XrnPurpleLightPrimary,
    onPrimary = Color.White,
    primaryContainer = XrnPurpleContainerLight,
    onPrimaryContainer = XrnPurpleOnContainerLight,
    secondary = XrnEmeraldLight,
    onSecondary = Color.White,
    secondaryContainer = XrnEmeraldContainerLight,
    onSecondaryContainer = XrnEmeraldOnContainerLight,
    tertiary = XrnPurplePrimary,
    onTertiary = Color.White,
    background = XrnLightBg,
    onBackground = XrnLightOnBg,
    surface = XrnLightSurface,
    onSurface = XrnLightOnBg,
    surfaceVariant = XrnLightSurfaceElevated,
    onSurfaceVariant = XrnLightOnSurfaceMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = XrnLightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE3E9F5),
    outline = XrnLightOutline,
    outlineVariant = XrnLightOutlineSubtle,
    error = XrnLightError,
    onError = Color.White
)

private val XrnShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun XrnTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) XrnDarkColorScheme else XrnLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = XrnTypography,
        shapes = XrnShapes,
        content = content
    )
}
