package com.app.mealflow

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.TeamAutomationScreen
import com.app.mealflow.feature.maintenance.MaintenanceScreen
import com.app.mealflow.feature.office.OfficeHomeScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dialogs and hubs that the screen-only walk never opened. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkDialogsTest : WalkBase() {

    @Test fun maintenanceNewDialog() {
        seed("admin")
        render("dlg-maintenance-new", waitMs = 15000, onReady = {
            try { rule.onNodeWithText("طلب جديد").performClick() } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { MaintenanceScreen(AppContainer(context()), onBack = {}) }
    }

    @Test fun officeHub() {
        seed("admin")
        render("dlg-office-hub", waitMs = 15000) {
            OfficeHomeScreen(AppContainer(context()), session("admin"), onNavigate = {}, onBack = {})
        }
    }

    @Test fun pollsAndRecurring() {
        seed("admin")
        render("dlg-polls", waitMs = 15000) {
            TeamAutomationScreen(AppContainer(context()), onBack = {})
        }
    }
}
