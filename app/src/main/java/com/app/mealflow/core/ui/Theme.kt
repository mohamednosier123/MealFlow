package com.app.mealflow.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Colours Material has no role for: success, warning and information, each with a strong colour and a soft container. */
@Immutable
class ExtendedColors(
    val success: Color, val successContainer: Color, val onSuccessContainer: Color,
    val warning: Color, val warningContainer: Color, val onWarningContainer: Color,
    val info: Color, val infoContainer: Color, val onInfoContainer: Color,
)

private val LightExtra = ExtendedColors(
    Palette.Success, Palette.SuccessContainer, Palette.OnSuccessContainer,
    Palette.Secondary, Palette.SecondaryContainer, Palette.OnSecondaryContainer,
    Palette.Tertiary, Palette.TertiaryContainer, Palette.OnTertiaryContainer,
)
private val DarkExtra = ExtendedColors(
    Palette.DSuccess, Palette.DSuccessContainer, Palette.DOnSuccessContainer,
    Palette.DSecondary, Palette.DSecondaryContainer, Palette.DOnSecondaryContainer,
    Palette.DTertiary, Palette.DTertiaryContainer, Palette.DOnTertiaryContainer,
)

private val LocalExtra = staticCompositionLocalOf { LightExtra }

/** MaterialTheme.extra.success etc. */
val MaterialTheme.extra: ExtendedColors @Composable @ReadOnlyComposable get() = LocalExtra.current

private val LightColors = lightColorScheme(
    primary = Palette.Primary, onPrimary = Palette.OnPrimary, primaryContainer = Palette.PrimaryContainer, onPrimaryContainer = Palette.OnPrimaryContainer,
    secondary = Palette.Secondary, onSecondary = Palette.OnSecondary, secondaryContainer = Palette.SecondaryContainer, onSecondaryContainer = Palette.OnSecondaryContainer,
    tertiary = Palette.Tertiary, onTertiary = Palette.OnTertiary, tertiaryContainer = Palette.TertiaryContainer, onTertiaryContainer = Palette.OnTertiaryContainer,
    background = Palette.Background, onBackground = Palette.OnBackground, surface = Palette.Surface, onSurface = Palette.OnSurface,
    surfaceVariant = Palette.SurfaceVariant, onSurfaceVariant = Palette.OnSurfaceVariant, outline = Palette.Outline, outlineVariant = Palette.OutlineVariant,
    error = Palette.Error, onError = Palette.OnError, errorContainer = Palette.ErrorContainer, onErrorContainer = Palette.OnErrorContainer,
    surfaceContainerLowest = Palette.ContainerLowest, surfaceContainerLow = Palette.ContainerLow, surfaceContainer = Palette.Container,
    surfaceContainerHigh = Palette.ContainerHigh, surfaceContainerHighest = Palette.ContainerHighest,
)

private val DarkColors = darkColorScheme(
    primary = Palette.DPrimary, onPrimary = Palette.DOnPrimary, primaryContainer = Palette.DPrimaryContainer, onPrimaryContainer = Palette.DOnPrimaryContainer,
    secondary = Palette.DSecondary, onSecondary = Palette.DOnSecondary, secondaryContainer = Palette.DSecondaryContainer, onSecondaryContainer = Palette.DOnSecondaryContainer,
    tertiary = Palette.DTertiary, onTertiary = Palette.DOnTertiary, tertiaryContainer = Palette.DTertiaryContainer, onTertiaryContainer = Palette.DOnTertiaryContainer,
    background = Palette.DBackground, onBackground = Palette.DOnBackground, surface = Palette.DSurface, onSurface = Palette.DOnSurface,
    surfaceVariant = Palette.DSurfaceVariant, onSurfaceVariant = Palette.DOnSurfaceVariant, outline = Palette.DOutline, outlineVariant = Palette.DOutlineVariant,
    error = Palette.DError, onError = Palette.DOnError, errorContainer = Palette.DErrorContainer, onErrorContainer = Palette.DOnErrorContainer,
    surfaceContainerLowest = Palette.DContainerLowest, surfaceContainerLow = Palette.DContainerLow, surfaceContainer = Palette.DContainer,
    surfaceContainerHigh = Palette.DContainerHigh, surfaceContainerHighest = Palette.DContainerHighest,
)

/** Fields 12, cards 16, dialogs 28. Buttons use the full pill. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MealFlowTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtra provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, shapes = AppShapes, typography = AppTypography, content = content)
    }
}
