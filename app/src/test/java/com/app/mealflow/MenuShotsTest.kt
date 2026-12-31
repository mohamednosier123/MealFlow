package com.app.mealflow

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.admin.AdminMenuScreen
import com.app.mealflow.feature.restaurants.MenuScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Captures the menu screen in both languages, and the admin menu screen, against the running backend.
 * Written to prove two things on a real render: one name per language, and a picture per item.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class MenuShotsTest {

    private val SERVER = "https://lawazemna-api-lawazemna-dev.apps.rm2.thpm.p1.openshiftapps.com/"

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("/tmp/shots")

    private fun settle(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            rule.waitForIdle()
            Thread.sleep(60)
        }
        rule.waitForIdle()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            val w = android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY)
            val h = android.view.View.MeasureSpec.makeMeasureSpec(2340, android.view.View.MeasureSpec.EXACTLY)
            view.measure(w, h); view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val bitmap = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        outDir.mkdirs()
        FileOutputStream(File(outDir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name")
    }

    private fun writeVarint(out: java.io.ByteArrayOutputStream, value: Int) {
        var v = value
        while (v >= 0x80) { out.write((v and 0x7F) or 0x80); v = v ushr 7 }
        out.write(v)
    }

    private fun lenField(field: Int, payload: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        out.write((field shl 3) or 2); writeVarint(out, payload.size); out.write(payload)
        return out.toByteArray()
    }

    /** DataStore preferences protobuf: map<string, Value> preferences = 1; Value.string = 5. */
    private fun seedPrefs(context: Context, values: Map<String, String>) {
        val file = File(File(context.filesDir, "datastore"), "session.preferences_pb")
        file.parentFile?.mkdirs()
        val top = java.io.ByteArrayOutputStream()
        for ((k, v) in values) {
            val entry = java.io.ByteArrayOutputStream()
            entry.write(lenField(1, k.toByteArray()))
            entry.write(lenField(2, lenField(5, v.toByteArray())))
            top.write(lenField(1, entry.toByteArray()))
        }
        file.writeBytes(top.toByteArray())
    }

    private fun tokenFor(name: String): Pair<String, List<String>>? = try {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val root = json.parseToJsonElement(File("/tmp/tokens.json").readText()) as kotlinx.serialization.json.JsonObject
        val entry = root[name] as kotlinx.serialization.json.JsonObject
        val token = (entry["token"] as kotlinx.serialization.json.JsonPrimitive).content
        val roles = (entry["roles"] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }
        token to roles
    } catch (e: Exception) { println("TOKENS failed: ${e.message}"); null }

    private fun seed(token: Pair<String, List<String>>?, context: Context) {
        if (token != null) seedPrefs(context, mapOf("access_token" to token.first, "roles" to token.second.joinToString(","), "server_url" to SERVER))
        println("SEED " + (token?.second ?: "none"))
    }

    @Test
    fun menuInArabic() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        seed(tokenFor("employee"), context)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        com.app.mealflow.core.ui.AppLanguage.arabic = true
        // The activity already exists by the time the test runs, so the app-locale switch alone does not reach the
        // resources this render reads. Robolectric's qualifiers do.
        org.robolectric.RuntimeEnvironment.setQualifiers("+ar-rEG")
        val container = AppContainer(context)
        // The API client takes its token from the session store, so wait for the seeded session before the first call.
        runBlocking { container.sessionStore.session.first() }
        Thread.sleep(500)
        val vendorId = runBlocking { container.catalog.vendors().firstOrNull { it.name.contains("Beshendy") }?.id }
            ?: runBlocking { container.catalog.vendors().first().id }
        rule.setContent { MealFlowTheme { MenuScreen(vendorId, container, {}, {}, {}) } }
        settle(6000)
        capture("menu-ar")
    }

    @Test
    fun menuInEnglish() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        seed(tokenFor("employee"), context)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        // The app keeps its own language flag (MealFlowApp sets it from the same app locale), and every name, label
        // and digit decision reads it. The test application is a plain Application, so set it here or the English
        // render keeps Arabic names, Arabic wording and Arabic-Indic digits.
        com.app.mealflow.core.ui.AppLanguage.arabic = false
        val container = AppContainer(context)
        // The API client takes its token from the session store, so wait for the seeded session before the first call.
        runBlocking { container.sessionStore.session.first() }
        Thread.sleep(500)
        val vendorId = runBlocking { container.catalog.vendors().firstOrNull { it.name.contains("Coffee") }?.id }
            ?: runBlocking { container.catalog.vendors().first().id }
        rule.setContent { MealFlowTheme { MenuScreen(vendorId, container, {}, {}, {}) } }
        settle(6000)
        capture("menu-en")
    }

    @Test
    fun adminMenu() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        seed(tokenFor("admin"), context)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        com.app.mealflow.core.ui.AppLanguage.arabic = true
        val container = AppContainer(context)
        // The API client takes its token from the session store, so wait for the seeded session before the first call.
        runBlocking { container.sessionStore.session.first() }
        Thread.sleep(500)
        val vendorId = runBlocking { container.catalog.vendors().firstOrNull { it.name.contains("Beshendy") }?.id }
            ?: runBlocking { container.catalog.vendors().first().id }
        rule.setContent { MealFlowTheme { AdminMenuScreen(vendorId, container, {}) } }
        settle(5000)
        capture("admin-menu")
    }
}
