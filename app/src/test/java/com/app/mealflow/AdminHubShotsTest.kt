package com.app.mealflow

import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.ui.AppLanguage
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.admin.AdminHubScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the management tab for the roles that reach it, including the service coordinator, whose tab used to come
 * out blank. No backend is needed: the hub is a list of tiles chosen from the session's roles.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class AdminHubShotsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("/tmp/shots")

    private fun capture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) return
        val bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        view.draw(canvas)
        outDir.mkdirs()
        FileOutputStream(File(outDir, "$name.png")).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun render(name: String, roles: Set<String>) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        AppLanguage.arabic = true
        rule.setContent { MealFlowTheme { AdminHubScreen(Session("test-token", roles), {}) } }
        rule.waitForIdle()
        Thread.sleep(1200)
        rule.waitForIdle()
        capture(name)
    }

    @Test fun coordinatorHub() = render("hub-coordinator", setOf("EMPLOYEE", "SERVICE_COORDINATOR"))
    @Test fun employeeHub() = render("hub-employee", setOf("EMPLOYEE"))
    @Test fun adminHub() = render("hub-admin", setOf("EMPLOYEE", "COMPANY_ADMIN"))
}
