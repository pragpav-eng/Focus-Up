package com.dailyflow.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/*
 * Semantic mapping (the only place brand colours become UI roles):
 *   primary / selection ........ Electric Violet      success ........ Muted Sage (tertiary)
 *   text / dark surfaces ....... Deep Plum            warning/attention Soft Coral (errorContainer)
 *   background ................. Soft White           cards/borders .. Lavender Grey
 * Contrast pairs used: white on Violet 4.9:1, Plum on Sage 9.1:1, Plum on Coral 6.9:1, Plum on Lavender Grey 10:1.
 */
private val LightColors: ColorScheme = lightColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = VioletTint,
    onPrimaryContainer = DeepPlum,
    secondary = DeepPlum,
    onSecondary = SoftWhite,
    secondaryContainer = VioletTint,
    onSecondaryContainer = DeepPlum,
    tertiary = MutedSage,
    onTertiary = DeepPlum,
    tertiaryContainer = SageTint,
    onTertiaryContainer = DeepPlum,
    error = CoralDeep,
    onError = Color.White,
    errorContainer = SoftCoral,
    onErrorContainer = DeepPlum,
    background = SoftWhite,
    onBackground = DeepPlum,
    surface = SoftWhite,
    onSurface = DeepPlum,
    surfaceVariant = LavenderGrey,
    onSurfaceVariant = PlumMuted,
    surfaceTint = ElectricViolet,
    surfaceContainerLowest = SurfaceLowestLight,
    surfaceContainerLow = SurfaceLowLight,
    surfaceContainer = SurfaceMidLight,
    surfaceContainerHigh = SurfaceHighLight,
    surfaceContainerHighest = LavenderGrey, // Material cards default to this role: brand cards are Lavender Grey
    outline = OutlineLight,
    outlineVariant = LavenderGrey,
    inverseSurface = DeepPlum,
    inverseOnSurface = SoftWhite,
    inversePrimary = VioletLight,
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = VioletLight,
    onPrimary = DeepPlum,
    primaryContainer = VioletDeep,
    onPrimaryContainer = VioletTint,
    secondary = LavenderGrey,
    onSecondary = DeepPlum,
    secondaryContainer = SurfaceHighDark,
    onSecondaryContainer = SoftWhite,
    tertiary = MutedSage,
    onTertiary = DeepPlum,
    tertiaryContainer = SageDeep,
    onTertiaryContainer = SageTint,
    error = SoftCoral,
    onError = DeepPlum,
    errorContainer = CoralDark,
    onErrorContainer = SoftWhite,
    background = DeepPlum,
    onBackground = SoftWhite,
    surface = DeepPlum,
    onSurface = SoftWhite,
    surfaceVariant = SurfaceHighestDark,
    onSurfaceVariant = LavenderGrey,
    surfaceTint = VioletLight,
    surfaceContainerLowest = SurfaceLowestDark,
    surfaceContainerLow = SurfaceLowDark,
    surfaceContainer = SurfaceMidDark,
    surfaceContainerHigh = SurfaceHighDark,
    surfaceContainerHighest = SurfaceHighestDark,
    outline = OutlineLight,
    outlineVariant = SurfaceHighestDark,
    inverseSurface = SoftWhite,
    inverseOnSurface = DeepPlum,
    inversePrimary = ElectricViolet,
)

/** App theme. Dynamic colour is intentionally off so the brand palette is always what the user sees. */
@Composable
fun DailyFlowTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DailyFlowTypography,
        shapes = DailyFlowShapes,
        content = content,
    )
}
