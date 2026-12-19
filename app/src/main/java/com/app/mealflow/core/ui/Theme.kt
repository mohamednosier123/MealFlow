package com.app.mealflow.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB9F0D6),
    onPrimaryContainer = Color(0xFF002114),
    secondary = Color(0xFFB85C00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCC2),
    onSecondaryContainer = Color(0xFF301400),
    tertiary = Color(0xFF3A5BA0),
    background = Color(0xFFF6F8F6),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE6EBE6),
    error = Color(0xFFBA1A1A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD8B0),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF005234),
    onPrimaryContainer = Color(0xFFB9F0D6),
    secondary = Color(0xFFFFB77C),
    onSecondary = Color(0xFF4E2600),
    secondaryContainer = Color(0xFF703700),
    onSecondaryContainer = Color(0xFFFFDCC2),
    tertiary = Color(0xFFB0C6FF),
    background = Color(0xFF101411),
    surface = Color(0xFF171C18),
    surfaceVariant = Color(0xFF2A302B),
    error = Color(0xFFFFB4AB),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

private val AppTypography = androidx.compose.material3.Typography().let { base ->
    base.copy(
        titleLarge = base.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
    )
}

@Composable
fun MealFlowTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, shapes = AppShapes, typography = AppTypography, content = content)
}
