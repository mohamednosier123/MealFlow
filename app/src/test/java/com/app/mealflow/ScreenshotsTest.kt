package com.app.mealflow

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.admin.AdminAllowanceScreen
import com.app.mealflow.feature.admin.AdminCatalogScreen
import com.app.mealflow.feature.admin.AdminDeliveryLocationScreen
import com.app.mealflow.feature.admin.AdminEmployeesScreen
import com.app.mealflow.feature.admin.AdminHubScreen
import com.app.mealflow.feature.admin.AdminMenuScreen
import com.app.mealflow.feature.admin.AdminOrdersScreen
import com.app.mealflow.feature.admin.AdminPoliciesScreen
import com.app.mealflow.feature.assistant.AssistantScreen
import com.app.mealflow.feature.auth.LoginScreen
import com.app.mealflow.feature.cart.CartScreen
import com.app.mealflow.feature.delivery.DriverDeliveriesScreen
import com.app.mealflow.feature.home.HomeScreen
import com.app.mealflow.feature.notifications.NotificationsScreen
import com.app.mealflow.feature.office.OfficeAccountScreen
import com.app.mealflow.feature.office.OfficeCatalogScreen
import com.app.mealflow.feature.office.OfficeHomeScreen
import com.app.mealflow.feature.office.OfficeOrdersScreen
import com.app.mealflow.feature.orders.GroupChatScreen
import com.app.mealflow.feature.orders.GroupItemsScreen
import com.app.mealflow.feature.orders.GroupOrderScreen
import com.app.mealflow.feature.orders.OrderDetailScreen
import com.app.mealflow.feature.orders.OrdersScreen
import com.app.mealflow.feature.profile.ProfileScreen
import com.app.mealflow.feature.restaurants.MenuScreen
import com.app.mealflow.feature.restaurants.RestaurantsScreen
import com.app.mealflow.feature.wallet.WalletScreen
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
class ScreenshotsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("/tmp/shots")

    private var vendorId = ""
    private var orderId = ""
    private var groupId = ""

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


    /** Tokens are fetched outside the test (the backend rate-limits repeated logins) and read from here. */
    private fun tokenFor(name: String): Pair<String, List<String>>? = try {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val root = json.parseToJsonElement(File("/tmp/tokens.json").readText()) as kotlinx.serialization.json.JsonObject
        val entry = root[name] as kotlinx.serialization.json.JsonObject
        val token = (entry["token"] as kotlinx.serialization.json.JsonPrimitive).content
        val roles = (entry["roles"] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }
        token to roles
    } catch (e: Exception) { println("TOKENS failed: ${e.message}"); null }

    private fun loginRaw(email: String, password: String): Pair<String, List<String>>? {
        return try {
            val url = java.net.URL("http://127.0.0.1:8090/api/v1/auth/login")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use { it.write("""{"email":"$email","password":"$password"}""".toByteArray()) }
            val body = conn.inputStream.bufferedReader().readText()
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            val obj = json.parseToJsonElement(body).let { it as kotlinx.serialization.json.JsonObject }
            val token = obj["token"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content }
            val roles = (obj["roles"] as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonPrimitive).content }
            token to roles
        } catch (e: Exception) { println("RAWLOGIN failed: ${e.message}"); null }
    }

    @Test
    fun captureScreens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val seeded = tokenFor("employee")
        if (seeded != null) seedPrefs(context, mapOf("access_token" to seeded.first, "roles" to seeded.second.joinToString(","), "server_url" to "http://127.0.0.1:8090/"))
        println("SEED " + (seeded?.second ?: "none"))
        val container = AppContainer(context)

        var session by mutableStateOf(Session("", setOf("EMPLOYEE")))
        var screen by mutableStateOf(0)

        rule.setContent {
            MealFlowTheme {
                when (screen) {
                    0 -> LoginScreen(container)
                    1 -> HomeScreen(container, session, {}, {}, {}, {}, {}, {})
                    2 -> RestaurantsScreen(container, {}, {})
                    3 -> MenuScreen(vendorId, container, {}, {}, {})
                    4 -> CartScreen(container, {}, {}, {})
                    5 -> OrdersScreen(container, {}, {}, {})
                    6 -> OrderDetailScreen(orderId, container, {}, {})
                    7 -> AssistantScreen(container, {})
                    8 -> GroupOrderScreen(groupId, container, {}, {}, {})
                    9 -> GroupItemsScreen(groupId, container, {})
                    10 -> GroupChatScreen(groupId, container, {})
                    11 -> NotificationsScreen(container, {}, { _, _ -> })
                    12 -> WalletScreen(container, {})
                    13 -> ProfileScreen(container, session)
                    14 -> OfficeHomeScreen(container, session, {}, {})
                    15 -> OfficeCatalogScreen(container, {}, {})
                    16 -> OfficeOrdersScreen(container, {}, {}, {})
                    17 -> OfficeAccountScreen(container, {})
                    18 -> AdminHubScreen(session, {})
                    19 -> AdminCatalogScreen(container, {}, {})
                    20 -> AdminMenuScreen(vendorId, container, {})
                    21 -> AdminOrdersScreen(container, {})
                    22 -> AdminPoliciesScreen(container, {})
                    23 -> AdminEmployeesScreen(container, {})
                    24 -> AdminAllowanceScreen(container, {})
                    25 -> AdminDeliveryLocationScreen(container, {})
                    else -> DriverDeliveriesScreen(container)
                }
            }
        }

        settle(2000); capture("01-login")

        session = runBlocking { container.sessionStore.session.first() } ?: session
        println("SESSION " + session.roles + " token=" + session.token.take(10))

        runBlocking {
            runCatching {
                val vendors = container.catalog.vendors()
                val vendor = vendors.firstOrNull { it.name.contains("Beshendy") } ?: vendors.first()
                vendorId = vendor.id
                val items = container.catalog.menu(vendor.id).categories.flatMap { it.items }
                items.getOrNull(0)?.let { container.cart.add(vendor, it); container.cart.add(vendor, it) }
                items.getOrNull(1)?.let { container.cart.add(vendor, it) }
                println("DATA vendor=$vendorId items=${items.size}")
            }.onFailure { println("DATA failed: " + it.message) }
            runCatching { orderId = container.orders.mine(0, 30).firstOrNull()?.id ?: ""; println("ORDER $orderId") }
                .onFailure { println("ORDER failed: " + it.message) }
            runCatching { container.assistant.chat("عايز ٢ فول و ١ طعمية من بشندي") }
                .onFailure { println("ASSISTANT failed: " + it.message) }
            runCatching {
                val g = container.groups.create(vendorId, "غدا الفريق")
                groupId = g.id
                val items = container.catalog.menu(vendorId).categories.flatMap { it.items }
                container.groups.setMyItems(groupId, mapOf(items[0].id to 2, items[1].id to 1))
                container.groups.sendMessage(groupId, "أنا جبت الفول، حد يجيب الطعمية؟")
                println("GROUP $groupId")
            }.onFailure { println("GROUP failed: " + it.message) }
        }

        val employeeScenes = listOf(1 to "02-home", 2 to "03-restaurants", 3 to "04-menu", 4 to "05-cart",
            5 to "06-orders", 6 to "07-order-detail", 7 to "08-assistant", 8 to "09-group-order",
            9 to "10-group-items", 10 to "11-group-chat", 11 to "12-notifications", 12 to "13-wallet",
            13 to "14-profile", 14 to "15-office-home", 15 to "16-office-catalog", 16 to "17-office-orders",
            17 to "18-office-account")
        for ((idx, name) in employeeScenes) {
            if (idx == 6 && orderId.isBlank()) continue
            if (idx in 8..10 && groupId.isBlank()) continue
            screen = idx; settle(3200); capture(name)
        }

    }

    @Test
    fun captureAdminScreens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val seeded = tokenFor("admin")
        if (seeded != null) {
            seedPrefs(context, mapOf("access_token" to seeded.first, "roles" to seeded.second.joinToString(","), "server_url" to "http://127.0.0.1:8090/"))
        }
        println("ADMIN SEED " + (seeded?.second ?: "none"))
        val container = AppContainer(context)
        val session = runBlocking { container.sessionStore.session.first() } ?: Session("", setOf("COMPANY_ADMIN"))
        println("ADMIN SESSION " + session.roles)

        var vendorId = ""
        runBlocking { runCatching { vendorId = container.catalog.vendors().firstOrNull { it.name.contains("Beshendy") }?.id ?: "" } }

        var screen by mutableStateOf(18)
        rule.setContent {
            MealFlowTheme {
                when (screen) {
                    18 -> AdminHubScreen(session, {})
                    19 -> AdminCatalogScreen(container, {}, {})
                    20 -> AdminMenuScreen(vendorId, container, {})
                    21 -> AdminOrdersScreen(container, {})
                    22 -> AdminPoliciesScreen(container, {})
                    23 -> AdminEmployeesScreen(container, {})
                    24 -> AdminAllowanceScreen(container, {})
                    else -> AdminDeliveryLocationScreen(container, {})
                }
            }
        }
        val adminScenes = listOf(18 to "19-admin-hub", 19 to "20-admin-vendors", 20 to "21-admin-menu",
            21 to "22-admin-incoming-orders", 22 to "23-admin-policies", 23 to "24-admin-employees",
            24 to "25-admin-allowance", 25 to "26-admin-delivery-location")
        for ((idx, name) in adminScenes) { screen = idx; settle(3200); capture(name) }
    }

    private fun adminContainer(context: Context): Pair<AppContainer, Session> {
        val seeded = tokenFor("admin")
        if (seeded != null) seedPrefs(context, mapOf("access_token" to seeded.first, "roles" to seeded.second.joinToString(","), "server_url" to "http://127.0.0.1:8090/"))
        val c = AppContainer(context)
        val s = runBlocking { c.sessionStore.session.first() } ?: Session("", setOf("COMPANY_ADMIN"))
        return c to s
    }

    private fun readyOrder(c: AppContainer): String = runBlocking {
        runCatching { c.orders.all("READY").firstOrNull()?.id ?: "" }.getOrDefault("")
    }

    @Test
    fun captureDeliveryBeforeAssign() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (container, session) = adminContainer(context)
        val orderId = readyOrder(container)
        println("READY ORDER $orderId roles=" + session.roles)
        if (orderId.isBlank()) return
        var screen by mutableStateOf(0)
        rule.setContent {
            MealFlowTheme {
                when (screen) {
                    0 -> OrderDetailScreen(orderId, container, {}, {})
                    else -> AdminOrdersScreen(container, {})
                }
            }
        }
        settle(3500); capture("27-admin-order-ready")
        runCatching { rule.onNodeWithText("Assign a driver").performClick() }
            .onFailure { println("CLICK failed: " + it.message) }
        settle(2500); capture("28-assign-driver-dialog")
        val driver = runBlocking { runCatching { container.admin.drivers().firstOrNull() }.getOrNull() }
        println("DRIVER " + driver?.fullName)
        if (driver != null) {
            runBlocking { runCatching { container.delivery.assign(orderId, driver.id) } }
                .onFailure { println("ASSIGN failed: " + it.message) }
        }
    }

    @Test
    fun captureDeliveryAssigned() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (container, _) = adminContainer(context)
        val orderId = readyOrder(container)
        if (orderId.isBlank()) return
        rule.setContent { MealFlowTheme { OrderDetailScreen(orderId, container, {}, {}) } }
        settle(4000); capture("29-delivery-assigned")
    }

    @Test
    fun captureDriverScreens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val seeded = tokenFor("driver")
        if (seeded != null) seedPrefs(context, mapOf("access_token" to seeded.first, "roles" to seeded.second.joinToString(","), "server_url" to "http://127.0.0.1:8090/"))
        println("DRIVER SEED " + (seeded?.second ?: "none"))
        val container = AppContainer(context)
        val s = runBlocking { container.sessionStore.session.first() }
        println("DRIVER SESSION " + (s?.roles ?: "none") + " token=" + (s?.token?.take(14) ?: "-"))
        val probe = runBlocking { runCatching { container.delivery.myDeliveries() } }
        println("PROBE " + probe.map { "ok size=" + it.size }.getOrElse { "failed: " + it.message })
        rule.setContent { MealFlowTheme { DriverDeliveriesScreen(container) } }
        settle(4500); capture("31-driver-my-deliveries")
    }

    @Test
    fun captureEmployeeTracking() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val seeded = tokenFor("employee")
        if (seeded != null) seedPrefs(context, mapOf("access_token" to seeded.first, "roles" to seeded.second.joinToString(","), "server_url" to "http://127.0.0.1:8090/"))
        val container = AppContainer(context)
        val orderId = runBlocking {
            runCatching {
                val mine = container.orders.mine(0, 30)
                (mine.firstOrNull { it.status == "DELIVERING" } ?: mine.firstOrNull { it.status == "READY" } ?: mine.firstOrNull())?.id ?: ""
            }.getOrDefault("")
        }
        println("EMPLOYEE TRACK ORDER $orderId")
        if (orderId.isBlank()) return
        rule.setContent { MealFlowTheme { OrderDetailScreen(orderId, container, {}, {}) } }
        settle(6000); capture("33-employee-tracking")
    }

    @Test
    fun captureAddDriverDialog() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (container, _) = adminContainer(context)
        rule.setContent { MealFlowTheme { AdminEmployeesScreen(container, {}) } }
        settle(3500); capture("34-admin-employees")
        val clicked = runCatching { rule.onNodeWithContentDescription("Add").performClick() }
            .recoverCatching { rule.onNodeWithText("Add").performClick() }
        println("ADD CLICK " + clicked.isSuccess)
        settle(2000); capture("35-add-driver-dialog")
    }
}
