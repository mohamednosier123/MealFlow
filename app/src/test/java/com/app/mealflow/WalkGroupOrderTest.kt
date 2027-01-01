package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.orders.GroupOrderScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.net.HttpURLConnection
import java.net.URL

/** A shared order in both settlement modes: cash among the members, and deferred to the company. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h3200dp-xxhdpi", application = android.app.Application::class)
class WalkGroupOrderTest : WalkBase() {

    private val group = "f447fe74-fce9-4eb8-86da-04f222bc1e51"
    private val mona = "b1000000-0000-4000-8000-000000000002"

    /** Straight to the server, so the mode is set before the screen reads it (the app's own client reads a session that is not seeded yet). */
    private fun call(method: String, path: String, token: String, body: String? = null) {
        val conn = URL(SERVER + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        conn.inputStream?.close()
        conn.errorStream?.close()
        println("CALL $method $path -> $code")
    }

    @Test fun cash() {
        val token = session("employee").token
        seed("employee")
        call("PUT", "api/v1/group-orders/$group/payment-mode", token, """{"mode":"CASH"}""")
        call("POST", "api/v1/group-orders/$group/members/$mona/paid", token)
        render("group-cash", waitMs = 18000) { GroupOrderScreen(group, AppContainer(context()), {}, {}, {}) }
    }

    @Test fun deferred() {
        val token = session("employee").token
        seed("employee")
        call("PUT", "api/v1/group-orders/$group/payment-mode", token, """{"mode":"DEFERRED"}""")
        render("group-deferred", waitMs = 18000) { GroupOrderScreen(group, AppContainer(context()), {}, {}, {}) }
    }
}
