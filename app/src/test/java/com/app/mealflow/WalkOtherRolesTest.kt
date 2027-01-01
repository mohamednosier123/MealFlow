package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.AdminBuffetsScreen
import com.app.mealflow.feature.admin.AdminPaymentsScreen
import com.app.mealflow.feature.admin.AdminVendorSettlementsScreen
import com.app.mealflow.feature.delivery.DriverDeliveriesScreen
import com.app.mealflow.feature.office.OfficeHomeScreen
import com.app.mealflow.feature.office.OfficeProviderScreen
import com.app.mealflow.feature.orders.OrdersScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkFinanceTest : WalkBase() {
    @Test fun payments() { seed("finance"); render("finance-payments") { AdminPaymentsScreen(AppContainer(context()), {}) } }
    @Test fun settlements() { seed("finance"); render("finance-settlements") { AdminVendorSettlementsScreen(AppContainer(context()), {}) } }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkVendorTest : WalkBase() {
    @Test fun orders() { seed("vendor"); render("vendor-orders") { com.app.mealflow.feature.admin.AdminOrdersScreen(AppContainer(context()), {}) } }
    @Test fun catalog() { seed("vendor"); render("vendor-catalog") { com.app.mealflow.feature.admin.AdminCatalogScreen(AppContainer(context()), {}, {}) } }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkBuffetTest : WalkBase() {
    @Test fun buffets() { seed("buffet"); render("buffet-buffets") { AdminBuffetsScreen(AppContainer(context()), {}) } }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkDriverTest : WalkBase() {
    /** The coordinator's copy of the office screen: employees' requests first. */
    @Test fun coordinatorOfficeRequests() {
        seed("coordinator")
        render("coordinator-office-requests", waitMs = 20000) {
            com.app.mealflow.feature.office.OfficeOrdersScreen(
                AppContainer(context()), onBack = {}, onOpenOrder = {}, onOpenRequest = {}, session = session("coordinator"),
            )
        }
    }

    @Test fun deliveries() { seed("driver"); render("driver-deliveries") { DriverDeliveriesScreen(AppContainer(context())) } }
    @Test fun orders() { seed("driver"); render("driver-orders") { OrdersScreen(AppContainer(context()), {}, {}, {}) } }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkOfficeTest : WalkBase() {
    @Test fun home() { seed("office"); render("office-home") { OfficeHomeScreen(AppContainer(context()), session("office"), {}, {}) } }

    /** The same hub as a plain employee and as the coordinator: the gifts card must appear only for the second. */
    @Test fun homeAsEmployee() { seed("employee"); render("office-home-employee") { OfficeHomeScreen(AppContainer(context()), session("employee"), {}, {}) } }

    @Test fun homeAsCoordinator() { seed("coordinator"); render("office-home-coordinator") { OfficeHomeScreen(AppContainer(context()), session("coordinator"), {}, {}) } }
    @Test fun provider() { seed("office"); render("office-provider") { OfficeProviderScreen(AppContainer(context()), {}) } }
}
