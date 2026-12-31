package com.app.mealflow

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.ui.FormField
import com.app.mealflow.core.ui.NumberField
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The number fields themselves, with no server behind them: an Arabic screen has to write every digit it shows the
 * same way, including the ones inside a text field, and this is the picture that proves it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class DigitFieldShotsTest : WalkBase() {

    @Test fun arabicNumberFields() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        com.app.mealflow.core.ui.AppLanguage.arabic = true
        org.robolectric.RuntimeEnvironment.setQualifiers("+ar-rEG")
        val price = mutableStateOf("350.00")
        val quantity = mutableStateOf("20")
        val capacity = mutableStateOf("40")
        val cap = mutableStateOf("150")
        render("fields-arabic-digits", waitMs = 4000) {
            Column(Modifier.padding(16.dp)) {
                Text("حقول الأرقام", style = MaterialTheme.typography.titleMedium)
                FormField(price.value, { price.value = it }, "السعر بالجنيه", keyboard = KeyboardType.Decimal)
                NumberField(quantity.value, { quantity.value = it }, "الكمية", decimals = false)
                NumberField(capacity.value, { capacity.value = it }, "السعة", decimals = false)
                FormField(cap.value, { cap.value = it }, "السقف اليومي", keyboard = KeyboardType.Number)
            }
        }
    }
}
