package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.gifts.GiftNewScreen
import com.app.mealflow.feature.gifts.GiftsScreen
import com.app.mealflow.feature.maintenance.MaintenanceScreen
import com.app.mealflow.feature.office.OfficeSubscriptionsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The three modules that landed today: coffee contracts, maintenance, gifts. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkModulesTest : WalkBase() {

    @Test fun subscriptions() {
        seed("admin")
        render("mod-subscriptions", waitMs = 18000) { OfficeSubscriptionsScreen(AppContainer(context()), onBack = {}) }
    }

    @Test fun maintenance() {
        seed("admin")
        render("mod-maintenance", waitMs = 18000) { MaintenanceScreen(AppContainer(context()), onBack = {}) }
    }

    @Test fun gifts() {
        seed("admin")
        render("mod-gifts", waitMs = 18000) { GiftsScreen(AppContainer(context()), session("admin"), onBack = {}, onNew = {}, onHandouts = {}) }
    }

    @Test fun giftNew() {
        seed("admin")
        render("mod-gift-new", waitMs = 12000) { GiftNewScreen(AppContainer(context()), onBack = {}, onCreated = {}) }
    }
}
