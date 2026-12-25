package com.app.mealflow.core.ui

import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

/**
 * Data in this product carries a name in both languages in one string ("فول مدمس Foul medames", "فطار Breakfast"). Printing both
 * on the same line made every list look broken, and inside an Arabic line the Latin half scrambled the word order through bidi.
 * This keeps only the half that matches the language the app is running in.
 *
 * Deliberately a display helper, not a data model change: the server keeps one name and the app decides how to show it. The
 * proper fix is a name per language in the database, which needs a migration and admin forms.
 */
fun String.localizedName(): String {
    val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { Locale.getDefault().language }
    val wantsArabic = tag.startsWith("ar")
    val text = trim()
    if (text.isEmpty()) return text

    val firstLatin = text.indexOfFirst { it in 'a'..'z' || it in 'A'..'Z' }
    if (firstLatin <= 0) return text

    val arabicPart = text.substring(0, firstLatin).trim().trim('-', '–', '|', ':', '،', ',').trim()
    val latinPart = text.substring(firstLatin).trim().trimStart('-', '–', '|', ':', '(').trim()
    return when {
        wantsArabic && arabicPart.isNotEmpty() -> arabicPart
        !wantsArabic && latinPart.isNotEmpty() -> latinPart
        else -> text
    }
}
