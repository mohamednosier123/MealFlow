package com.app.mealflow.core.ui

import androidx.compose.ui.graphics.Color

/**
 * The whole palette lives here and nowhere else: screens never write a colour, they ask the theme
 * (MaterialTheme.colorScheme for the standard roles, MaterialTheme.extra for success, warning and info).
 * Text and its background were checked for contrast: body text is above 6:1, status labels above 8:1.
 */
internal object Palette {
    // light
    val Primary = Color(0xFF0B6E4F);            val OnPrimary = Color(0xFFFFFFFF)
    val PrimaryContainer = Color(0xFFD4F4E4);   val OnPrimaryContainer = Color(0xFF00311F)
    val Secondary = Color(0xFF4B6358);          val OnSecondary = Color(0xFFFFFFFF)
    val SecondaryContainer = Color(0xFFDAE8E1); val OnSecondaryContainer = Color(0xFF0F2A20)
    val Warning = Color(0xFFB45309);            val WarningContainer = Color(0xFFFFEDD5); val OnWarningContainer = Color(0xFF7C2D12)
    val Tertiary = Color(0xFF2F5DA8);           val OnTertiary = Color(0xFFFFFFFF)
    val TertiaryContainer = Color(0xFFDBEAFE);  val OnTertiaryContainer = Color(0xFF1E3A8A)
    val Background = Color(0xFFF6F8F7);         val OnBackground = Color(0xFF14201B)
    val Surface = Color(0xFFFFFFFF);            val OnSurface = Color(0xFF14201B)
    val SurfaceVariant = Color(0xFFEDF2EF);     val OnSurfaceVariant = Color(0xFF51635B)
    val Outline = Color(0xFF7C8C84);            val OutlineVariant = Color(0xFFD6DFDA)
    val Error = Color(0xFFB3261E);              val OnError = Color(0xFFFFFFFF)
    val ErrorContainer = Color(0xFFFEE2E2);     val OnErrorContainer = Color(0xFF7F1D1D)
    val ContainerLowest = Color(0xFFFFFFFF);    val ContainerLow = Color(0xFFF9FBFA)
    val Container = Color(0xFFF1F5F3);          val ContainerHigh = Color(0xFFEDF2EF);  val ContainerHighest = Color(0xFFE6ECE9)
    val Success = Color(0xFF1E8E3E);            val SuccessContainer = Color(0xFFDCFCE7);  val OnSuccessContainer = Color(0xFF14532D)

    // dark
    val DPrimary = Color(0xFF6FD7AC);           val DOnPrimary = Color(0xFF00291A)
    val DPrimaryContainer = Color(0xFF0F4A35);  val DOnPrimaryContainer = Color(0xFFD4F4E4)
    val DSecondary = Color(0xFFB2CCBF);         val DOnSecondary = Color(0xFF1E352B)
    val DSecondaryContainer = Color(0xFF354C42); val DOnSecondaryContainer = Color(0xFFCFE8DB)
    val DWarning = Color(0xFFF5B27A);           val DWarningContainer = Color(0xFF6B3A10); val DOnWarningContainer = Color(0xFFFFEDD5)
    val DTertiary = Color(0xFFA9C4FF);          val DOnTertiary = Color(0xFF0B2A5E)
    val DTertiaryContainer = Color(0xFF1E3F78); val DOnTertiaryContainer = Color(0xFFDBEAFE)
    val DBackground = Color(0xFF0E1512);        val DOnBackground = Color(0xFFE6ECE8)
    val DSurface = Color(0xFF151D19);           val DOnSurface = Color(0xFFE6ECE8)
    val DSurfaceVariant = Color(0xFF1D2823);    val DOnSurfaceVariant = Color(0xFFA8B8AF)
    val DOutline = Color(0xFF6E8077);           val DOutlineVariant = Color(0xFF33413A)
    val DError = Color(0xFFF2B8B5);             val DOnError = Color(0xFF601410)
    val DErrorContainer = Color(0xFF8C1D18);    val DOnErrorContainer = Color(0xFFFEE2E2)
    val DContainerLowest = Color(0xFF0B100D);   val DContainerLow = Color(0xFF121A16)
    val DContainer = Color(0xFF18211D);         val DContainerHigh = Color(0xFF1D2823); val DContainerHighest = Color(0xFF24312B)
    val DSuccess = Color(0xFF7BDC9A);           val DSuccessContainer = Color(0xFF143D23); val DOnSuccessContainer = Color(0xFFBFF0CC)
}
