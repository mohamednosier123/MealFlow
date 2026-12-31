package com.app.mealflow.core.ui

import androidx.compose.ui.graphics.Color

/**
 * The whole palette lives here and nowhere else: screens never write a colour, they ask the theme
 * (MaterialTheme.colorScheme for the standard roles, MaterialTheme.extra for success, warning and info).
 * The light palette is the approved design: a warm cream page, white cards with a hairline sand border,
 * and one deep green for anything you can act on. Text and its background were checked for contrast:
 * body text is above 6:1, status labels above 8:1.
 */
internal object Palette {
    // light
    val Primary = Color(0xFF1F5B47);            val OnPrimary = Color(0xFFFFFFFF)
    val PrimaryContainer = Color(0xFFE8F0E9);   val OnPrimaryContainer = Color(0xFF17402F)
    val Secondary = Color(0xFF6B6259);          val OnSecondary = Color(0xFFFFFFFF)
    val SecondaryContainer = Color(0xFFF1EAE1); val OnSecondaryContainer = Color(0xFF3A342D)
    val Warning = Color(0xFFA8701F);            val WarningContainer = Color(0xFFFBF0DE); val OnWarningContainer = Color(0xFF6B4410)
    val Tertiary = Color(0xFF3B5F8A);           val OnTertiary = Color(0xFFFFFFFF)
    val TertiaryContainer = Color(0xFFE7EEF7);  val OnTertiaryContainer = Color(0xFF22405F)
    val Background = Color(0xFFF7F2EC);         val OnBackground = Color(0xFF1E1D1B)
    val Surface = Color(0xFFFFFDFB);            val OnSurface = Color(0xFF1E1D1B)
    val SurfaceVariant = Color(0xFFF2EBE2);     val OnSurfaceVariant = Color(0xFF8A8379)
    val Outline = Color(0xFFB9AE9F);            val OutlineVariant = Color(0xFFEDE3D7)
    val Error = Color(0xFFB3402E);              val OnError = Color(0xFFFFFFFF)
    val ErrorContainer = Color(0xFFFBEAE5);     val OnErrorContainer = Color(0xFF7A2418)
    val ContainerLowest = Color(0xFFFFFFFF);    val ContainerLow = Color(0xFFFDFAF7)
    val Container = Color(0xFFF5EFE8);          val ContainerHigh = Color(0xFFF2EBE2);  val ContainerHighest = Color(0xFFEDE4DA)
    val Success = Color(0xFF2E7D5B);            val SuccessContainer = Color(0xFFE3F1E8);  val OnSuccessContainer = Color(0xFF17402F)

    // dark
    val DPrimary = Color(0xFF7CC9A6);           val DOnPrimary = Color(0xFF0B2A1F)
    val DPrimaryContainer = Color(0xFF1D4635);  val DOnPrimaryContainer = Color(0xFFD9EEE1)
    val DSecondary = Color(0xFFCFC4B6);         val DOnSecondary = Color(0xFF332E28)
    val DSecondaryContainer = Color(0xFF443D35); val DOnSecondaryContainer = Color(0xFFEDE3D7)
    val DWarning = Color(0xFFF0B979);           val DWarningContainer = Color(0xFF5E3F14); val DOnWarningContainer = Color(0xFFFBF0DE)
    val DTertiary = Color(0xFFA9C4E8);          val DOnTertiary = Color(0xFF12253A)
    val DTertiaryContainer = Color(0xFF2B4258); val DOnTertiaryContainer = Color(0xFFE7EEF7)
    val DBackground = Color(0xFF14120F);        val DOnBackground = Color(0xFFEDE7E0)
    val DSurface = Color(0xFF1B1815);           val DOnSurface = Color(0xFFEDE7E0)
    val DSurfaceVariant = Color(0xFF241F1B);    val DOnSurfaceVariant = Color(0xFFA79E92)
    val DOutline = Color(0xFF7C7368);           val DOutlineVariant = Color(0xFF3A342D)
    val DError = Color(0xFFF2B8AE);             val DOnError = Color(0xFF5C1B12)
    val DErrorContainer = Color(0xFF8C3527);    val DOnErrorContainer = Color(0xFFFBEAE5)
    val DContainerLowest = Color(0xFF100E0C);   val DContainerLow = Color(0xFF171412)
    val DContainer = Color(0xFF1F1B18);         val DContainerHigh = Color(0xFF241F1B); val DContainerHighest = Color(0xFF2C2721)
    val DSuccess = Color(0xFF8CD9B2);           val DSuccessContainer = Color(0xFF1B4634); val DOnSuccessContainer = Color(0xFFC6EDD9)
}
