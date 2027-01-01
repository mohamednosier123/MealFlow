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

    /** The number fields have to read Arabic digits too, not only the labels around them. */
    @Test fun buffetCreateDialog() {
        seed("admin")
        render("dlg-buffet-create", waitMs = 15000, onReady = {
            try { rule.onNodeWithText("إضافة").performClick() } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { com.app.mealflow.feature.admin.AdminBuffetsScreen(AppContainer(context()), {}) }
    }

    /** The poll as the administrator sees it: the choices, the count, and who voted for what. */
    @Test fun pollsAdmin() {
        seed("admin")
        render("polls-admin", waitMs = 20000) {
            TeamAutomationScreen(AppContainer(context()), onBack = {}, session = session("admin"))
        }
    }

    /** The same poll as an employee sees it: choices to vote for, and the count once he has voted. */
    @Test fun pollsEmployee() {
        seed("employee")
        render("polls-employee", waitMs = 20000) {
            TeamAutomationScreen(AppContainer(context()), onBack = {}, session = session("employee"))
        }
    }

    @Test fun giftNew() {
        seed("admin")
        render("gift-new", waitMs = 15000) { com.app.mealflow.feature.gifts.GiftNewScreen(AppContainer(context()), {}, onCreated = {}) }
    }

    /** The maintenance list: a confirmed job says who confirmed it and when. */
    @Test fun maintenanceList() {
        seed("admin")
        render("maintenance-list", waitMs = 18000) { MaintenanceScreen(AppContainer(context()), onBack = {}) }
    }

    @Test fun officeHub() {
        seed("admin")
        render("dlg-office-hub", waitMs = 15000) {
            OfficeHomeScreen(AppContainer(context()), session("admin"), onNavigate = {}, onBack = {})
        }
    }

    @Test fun pollDialog() {
        seed("admin")
        render("dlg-poll-new", waitMs = 15000, onReady = {
            try { rule.onNodeWithText("تصويت جديد").performClick() } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { TeamAutomationScreen(AppContainer(context()), onBack = {}, session = session("admin")) }
    }

    @Test fun recurringDialog() {
        seed("admin")
        render("dlg-recurring-new", waitMs = 15000, onReady = {
            try { rule.onNodeWithText("جدولة").performClick() } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { TeamAutomationScreen(AppContainer(context()), onBack = {}, session = session("admin")) }
    }

    @Test fun maintenanceAssignDialog() {
        seed("coordinator")
        render("dlg-maintenance-assign", waitMs = 18000, onReady = {
            try { rule.onNodeWithText("عيّن مورد").performClick() } catch (e: Throwable) {
                try { rule.onNodeWithText("عيّن مورد تاني").performClick() } catch (e2: Throwable) { println("CLICK FAILED " + e2.message) }
            }
        }) { MaintenanceScreen(AppContainer(context()), onBack = {}) }
    }

    @Test fun pollsAndRecurring() {
        seed("admin")
        render("dlg-polls", waitMs = 15000) {
            TeamAutomationScreen(AppContainer(context()), onBack = {}, session = session("admin"))
        }
    }
}
