package com.app.mealflow.core.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.app.mealflow.R

/** Cairo (SIL Open Font License) covers Arabic and Latin in one family, so mixed names like "فول Foul" sit on the same baseline. */
@OptIn(ExperimentalTextApi::class)
private val Cairo = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
        Font(R.font.cairo, weight = w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    },
)

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(fontFamily = Cairo, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

/** Line heights are generous because Arabic letters carry marks above and below the line. */
internal val AppTypography = Typography(
    displaySmall = style(32, 42, FontWeight.Bold),
    headlineMedium = style(26, 36, FontWeight.Bold),
    headlineSmall = style(22, 32, FontWeight.Bold),
    titleLarge = style(22, 32, FontWeight.Bold),
    titleMedium = style(16, 26, FontWeight.SemiBold),
    titleSmall = style(14, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 26, FontWeight.Normal),
    bodyMedium = style(14, 22, FontWeight.Normal),
    bodySmall = style(12, 18, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 18, FontWeight.Medium),
    labelSmall = style(11, 16, FontWeight.Medium),
)
