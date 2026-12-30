package com.app.mealflow

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.admin.ItemSubsidySection
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The item dialog's "who pays for this item" section, exactly as the app draws it. No network needed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class SubsidyShotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("/tmp/walk").apply { mkdirs() }

    private fun arabic() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        org.robolectric.RuntimeEnvironment.setQualifiers("+ar-rEG")
    }

    private fun shot(name: String, initialOwner: String?, initialPercent: String) {
        arabic()
        rule.setContent {
            MealFlowTheme {
                var owner by remember { mutableStateOf(initialOwner) }
                var percent by remember { mutableStateOf(initialPercent) }
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                        Text("إسبريسو", style = MaterialTheme.typography.titleMedium)
                        Text("السعر: 35.00 ج.م", style = MaterialTheme.typography.bodyMedium)
                        ItemSubsidySection(owner, percent, { owner = it }, { percent = it })
                    }
                }
            }
        }
        val end = System.currentTimeMillis() + 4000
        while (System.currentTimeMillis() < end) { rule.waitForIdle(); Thread.sleep(60) }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            val w = android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY)
            val h = android.view.View.MeasureSpec.makeMeasureSpec(1400, android.view.View.MeasureSpec.EXACTLY)
            view.measure(w, h); view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        view.draw(canvas)
        FileOutputStream(File(outDir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${bitmap.width}x${bitmap.height}")
    }

    @Test fun companyRules() = shot("subsidy-rules", null, "")
    @Test fun onEmployee() = shot("subsidy-employee", "EMPLOYEE", "")
    @Test fun partialShare() = shot("subsidy-partial", "PARTIAL", "50")
}
