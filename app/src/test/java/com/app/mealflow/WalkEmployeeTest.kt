package com.app.mealflow

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.buffet.BuffetSessionsScreen
import com.app.mealflow.feature.orders.OrdersScreen
import com.app.mealflow.feature.profile.ProfileScreen
import com.app.mealflow.feature.restaurants.RestaurantsScreen
import com.app.mealflow.feature.wallet.WalletScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkEmployeeTest : WalkBase() {

    @Test fun restaurants() { seed("employee"); render("employee-restaurants", waitMs = 25000) { RestaurantsScreen(AppContainer(context()), {}, {}) } }

    /** Home opens on the order that is still on its way, not on the menu. */
    @Test fun home() {
        seed("employee")
        render("employee-home", waitMs = 22000) {
            com.app.mealflow.feature.home.HomeScreen(
                AppContainer(context()), session("employee"), {}, {}, {},
                onOpenOrder = {}, onOpenNotifications = {},
            )
        }
    }

    @Test fun orders() { seed("employee"); render("employee-orders") { OrdersScreen(AppContainer(context()), {}, {}, {}) } }

    @Test fun wallet() { seed("employee"); render("employee-wallet") { WalletScreen(AppContainer(context()), {}) } }

    /** The statement is a dialog over the wallet: open it the way a person does, then shoot what is on screen. */
    @Test fun statement() {
        seed("employee")
        render("employee-statement", waitMs = 20000, onReady = {
            try { rule.onNodeWithText("كشف حساب طلباتي").performClick() } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { WalletScreen(AppContainer(context()), {}) }
    }

    @Test fun profile() { seed("employee"); render("employee-profile") { ProfileScreen(AppContainer(context()), session("employee")) } }

    @Test fun buffets() { seed("employee"); render("employee-buffets") { BuffetSessionsScreen(AppContainer(context()), {}, {}) } }
}
