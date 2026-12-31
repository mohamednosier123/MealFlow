package com.app.mealflow

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.ui.AppLanguage
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.auth.LoginScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** The first screen a person sees in the test build: the demo list and the server address already filled in. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class LoginShotsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) return
        val bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        File("/tmp/shots").mkdirs()
        FileOutputStream(File("/tmp/shots/$name.png")).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun loginInArabic() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        AppLanguage.arabic = true
        org.robolectric.RuntimeEnvironment.setQualifiers("+ar-rEG")
        val container = AppContainer(context)
        rule.setContent { MealFlowTheme { LoginScreen(container) } }
        rule.waitForIdle()
        Thread.sleep(1500)
        rule.waitForIdle()
        capture("login-ar")
    }
}
