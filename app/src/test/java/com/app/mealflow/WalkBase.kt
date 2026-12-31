package com.app.mealflow

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.ui.MealFlowTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import java.io.File
import java.io.FileOutputStream

/**
 * Shared render path for the role walkthrough: a seeded session, the real backend, and a screenshot of what the
 * screen actually draws. One class per identity, because the app caches the first session it reads.
 */
abstract class WalkBase {

    companion object {
        const val SERVER = "https://lawazemna-api-lawazemna-dev.apps.rm2.thpm.p1.openshiftapps.com/"
    }

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    protected val outDir = File("/tmp/walk")

    protected fun context(): Context = ApplicationProvider.getApplicationContext()

    /**
     * A real session for one of the demo people. Locally the tokens come from a file; on CI there is no file, so the
     * harness signs in against the same live demo server the app talks to.
     */
    protected fun session(role: String): Session {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val file = File("/tmp/tokens.json")
        if (file.exists()) {
            val root = json.parseToJsonElement(file.readText()) as kotlinx.serialization.json.JsonObject
            val entry = root[role] as kotlinx.serialization.json.JsonObject
            val token = (entry["token"] as kotlinx.serialization.json.JsonPrimitive).content
            val roles = (entry["roles"] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }
            if (token.isNotBlank()) return Session(token, roles.toSet())
        }
        val body = """{"email":"$role@demo.local","password":"ChangeMe-123!"}"""
        var text = ""
        for (attempt in 1..4) {
            val conn = java.net.URL(SERVER + "api/v1/auth/login").openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray()) }
            text = runCatching { conn.inputStream.use { it.readBytes().decodeToString() } }
                .getOrElse { conn.errorStream?.use { e -> e.readBytes().decodeToString() } ?: "" }
            if (text.contains("\"token\"")) break
            // the demo server limits sign-ins per address; wait and try once more instead of failing the screen
            Thread.sleep(12_000)
        }
        check(text.contains("\"token\"")) { "Could not sign in as $role: $text" }
        val obj = json.parseToJsonElement(text) as kotlinx.serialization.json.JsonObject
        val token = (obj["token"] as kotlinx.serialization.json.JsonPrimitive).content
        val roles = (obj["roles"] as? kotlinx.serialization.json.JsonArray)
            ?.map { (it as kotlinx.serialization.json.JsonPrimitive).content }.orEmpty()
        // keep the session for the next test in this run: signing in again for every screen would hit the server's
        // login rate limit and fail the later screens for no reason
        runCatching {
            val existing = if (file.exists()) {
                (json.parseToJsonElement(file.readText()) as? kotlinx.serialization.json.JsonObject)?.toMutableMap()
            } else null
            val map = existing ?: mutableMapOf()
            map[role] = kotlinx.serialization.json.JsonObject(mapOf(
                "token" to kotlinx.serialization.json.JsonPrimitive(token),
                "roles" to kotlinx.serialization.json.JsonArray(roles.map { kotlinx.serialization.json.JsonPrimitive(it) }),
            ))
            file.writeText(kotlinx.serialization.json.JsonObject(map).toString())
        }
        return Session(token, roles.toSet())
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

    protected fun seed(role: String) {
        val s = session(role)
        val file = File(File(context().filesDir, "datastore"), "session.preferences_pb")
        file.parentFile?.mkdirs()
        val values = mapOf("access_token" to s.token, "roles" to s.roles.joinToString(","), "server_url" to SERVER)
        val top = java.io.ByteArrayOutputStream()
        for ((k, v) in values) {
            val entry = java.io.ByteArrayOutputStream()
            entry.write(lenField(1, k.toByteArray()))
            entry.write(lenField(2, lenField(5, v.toByteArray())))
            top.write(lenField(1, entry.toByteArray()))
        }
        file.writeBytes(top.toByteArray())
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        com.app.mealflow.core.ui.AppLanguage.arabic = true
        org.robolectric.RuntimeEnvironment.setQualifiers("+ar-rEG")
        println("SEED $role ${s.roles}")
    }

    /** The same image loader the app installs, so a photo that loads here loads on a phone. */
    private fun installImageLoader() {
        coil.Coil.setImageLoader(com.app.mealflow.core.ui.imageLoader(context()))
    }

    /** Runs one screen and, when it fails, prints the whole stack so the reason is in the log, not just a line number. */
    protected fun shot(name: String, body: () -> Unit) {
        try { body() } catch (e: Throwable) {
            println("SHOT-FAILED $name: " + e)
            e.printStackTrace()
            throw e
        }
    }

    protected fun render(name: String, waitMs: Long = 6000, onReady: (() -> Unit)? = null, content: @Composable () -> Unit) {
        installImageLoader()
        val container = AppContainer(context())
        runBlocking { container.sessionStore.session.first() }
        Thread.sleep(400)
        rule.setContent { MealFlowTheme { content() } }
        val end = System.currentTimeMillis() + waitMs
        while (System.currentTimeMillis() < end) { rule.waitForIdle(); Thread.sleep(60) }
        rule.waitForIdle()
        onReady?.invoke()
        if (onReady != null) {
            val settle = System.currentTimeMillis() + 4000
            while (System.currentTimeMillis() < settle) { rule.waitForIdle(); Thread.sleep(60) }
            rule.waitForIdle()
        }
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
}
