package com.app.mealflow.core.ui

import androidx.appcompat.app.AppCompatDelegate
import com.app.mealflow.core.network.CategoryDto
import com.app.mealflow.core.network.MenuCategoryDto
import com.app.mealflow.core.network.MenuItemDto
import com.app.mealflow.core.network.VendorDto
import java.util.Locale

/**
 * Names arrive in both languages so the app can show the one the reader asked for.
 *
 * Delivery apps in Egypt do not merge the two and do not translate either: a local restaurant reads in Arabic and a Latin
 * brand name stays Latin on the same Arabic screen. That is why this picks by language and falls back to the other name
 * only when one is missing, instead of forcing everything into a single language.
 */
internal fun languageIsArabic(): Boolean = AppLanguage.arabic

/**
 * The app's language, decided once when the process starts and changed only when the person picks one.
 * It is a plain flag rather than a read of the Android locale: on the very first launch the phone's own locale is
 * English on most phones here, and the first screen (sign-in) was still coming up in English because of it.
 */
object AppLanguage {
    @Volatile var arabic: Boolean = true
}

/** Both wordings next to each other on the line that uses them, for screens that are not in the resource files yet. */
@androidx.compose.runtime.Composable
fun t(en: String, ar: String): String =
    if (languageIsArabic()) ar else en

/** Same choice as [t], for the places a composable cannot be called: callbacks, lambdas and plain helpers. */
fun tx(en: String, ar: String): String =
    if (languageIsArabic()) ar else en

fun localized(ar: String?, en: String?, combined: String? = null): String {
    val arabic = ar?.trim().takeUnless { it.isNullOrEmpty() }
    val english = en?.trim().takeUnless { it.isNullOrEmpty() }
    val picked = if (languageIsArabic()) arabic ?: english else english ?: arabic
    // A name is printed the way every other word on an Arabic screen is printed: "موظف تجريبي 2" carries a Latin digit
    // that belongs to no reader, and the same rule turns it into ٢.
    return numberText(picked ?: (combined ?: "").localizedName())
}

fun VendorDto.displayName(): String = localized(nameAr, nameEn, name)

/** The vendor's own words in the reader's language, falling back to whatever single description the server has. */
fun VendorDto.displayDescription(): String? {
    if (descriptionAr.isNullOrBlank() && descriptionEn.isNullOrBlank()) return description?.takeUnless { it.isBlank() }
    return localized(descriptionAr, descriptionEn, description).takeUnless { it.isBlank() } ?: description
}
fun MenuItemDto.displayName(): String = localized(nameAr, nameEn, name)
fun MenuCategoryDto.displayName(): String = localized(nameAr, nameEn, name)
fun CategoryDto.displayName(): String = localized(nameAr, nameEn, name)

/**
 * Last-resort split for strings that still carry both languages in one value, such as an order line saved before names were
 * stored per language ("فول مدمس Foul medames"). Inside an Arabic line the Latin half also scrambled the word order through
 * bidi, so this keeps only the half that matches the language the app is running in.
 */
fun String.localizedName(): String {
    val text = numberText(trim())
    if (text.isEmpty()) return text

    val firstLatin = text.indexOfFirst { it in 'a'..'z' || it in 'A'..'Z' }
    if (firstLatin <= 0) return text

    val arabicPart = text.substring(0, firstLatin).trim().trim('-', '\u2013', '|', ':', '\u060C', ',').trim()
    val latinPart = text.substring(firstLatin).trim().trimStart('-', '\u2013', '|', ':', '(').trim()
    return when {
        languageIsArabic() && arabicPart.isNotEmpty() -> arabicPart
        !languageIsArabic() && latinPart.isNotEmpty() -> latinPart
        else -> text
    }
}


/**
 * A role as people read it. The server keeps the code (EMPLOYEE, COMPANY_ADMIN, ...); the screen shows the word.
 * Unknown roles fall back to the code with its underscores turned into spaces, so nothing ever disappears.
 */
@androidx.compose.runtime.Composable
fun roleLabel(code: String): String = when (code.trim().uppercase().replace(' ', '_')) {
    "EMPLOYEE" -> t("Employee", "موظف")
    "COMPANY_ADMIN", "ADMIN" -> t("Admin", "أدمن")
    "FINANCE_ADMIN", "FINANCE" -> t("Finance", "مالية")
    "VENDOR_MANAGER", "VENDOR" -> t("Vendor", "مورد")
    "DRIVER" -> t("Driver", "سواق")
    "OFFICE_PROVIDER", "OFFICE" -> t("Office boy", "أوفيس بوي")
    "BUFFET_OPERATOR", "BUFFET" -> t("Buffet", "بوفيه")
    "SERVICE_COORDINATOR", "COORDINATOR" -> t("Coordinator", "منسق")
    "SUPER_ADMIN", "ROOT" -> t("System admin", "مدير النظام")
    else -> code.lowercase().replace('_', ' ')
}
