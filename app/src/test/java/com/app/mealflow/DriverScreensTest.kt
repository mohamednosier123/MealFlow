package com.app.mealflow

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.delivery.DriverDeliveriesScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class DriverScreensTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("/tmp/shots")

    private fun settle(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { rule.waitForIdle(); Thread.sleep(60) }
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

    @Test
    fun captureDriverScreens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val seeded = tokenFor("driver")
        if (seeded != null) seedPrefs(context, mapOf("access_token" to seeded.first, "roles" to seeded.second.joinToString(","), "server_url" to "http://127.0.0.1:8090/"))
        val container = AppContainer(context)
        val s = runBlocking { container.sessionStore.session.first() }
        println("DRIVER SESSION " + (s?.roles ?: "none"))
        val probe = runBlocking { runCatching { container.delivery.myDeliveries() } }
        println("PROBE " + probe.map { "ok size=" + it.size }.getOrElse { "failed: " + it.message })
        rule.setContent { MealFlowTheme { DriverDeliveriesScreen(container) } }
        settle(4500); capture("31-driver-my-deliveries")
    }
}
