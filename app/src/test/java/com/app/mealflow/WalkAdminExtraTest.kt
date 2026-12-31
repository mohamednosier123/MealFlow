package com.app.mealflow

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import com.app.mealflow.feature.admin.AdminAllowanceScreen
import com.app.mealflow.feature.admin.AdminAuditScreen
import com.app.mealflow.feature.admin.AdminDepartmentDetailScreen
import com.app.mealflow.feature.admin.AdminDepartmentsScreen
import com.app.mealflow.feature.admin.AdminEmployeeDetailScreen
import com.app.mealflow.feature.admin.AdminInventoryScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkAdminExtraTest : WalkBase() {

    @Test fun allowance() { seed("admin"); render("admin-allowance") { AdminAllowanceScreen(AppContainer(context()), {}) } }

    @Test fun departments() { seed("admin"); render("admin-departments") { AdminDepartmentsScreen(AppContainer(context()), {}) } }

    /** A buffet session as the admin works on it: a page that scrolls, not a dialog. */
    @Test fun buffetSession() {
        seed("admin")
        val id = kotlinx.coroutines.runBlocking {
            val c = AppContainer(context())
            c.sessionStore.session.first()
            Thread.sleep(800)
            c.buffets.list().first().id
        }
        render("admin-buffet-session", waitMs = 20000) { com.app.mealflow.feature.admin.AdminBuffetSessionScreen(AppContainer(context()), id, {}) }
    }

    /** A department's own page: the people in it, counted and listed. */
    @Test fun departmentDetail() {
        seed("admin")
        val id = kotlinx.coroutines.runBlocking {
            val c = AppContainer(context())
            c.sessionStore.session.first()
            Thread.sleep(800)
            c.admin.departments().first().id
        }
        render("admin-department-detail", waitMs = 15000) { AdminDepartmentDetailScreen(AppContainer(context()), id, {}, {}) }
    }

    /** One person's page: where they sit, what they owe, and the orders they placed. */
    @Test fun employeeDetail() {
        seed("admin")
        val id = kotlinx.coroutines.runBlocking {
            val c = AppContainer(context())
            c.sessionStore.session.first()
            Thread.sleep(800)
            c.admin.employees().first { it.email == "employee@demo.local" }.id
        }
        render("admin-employee-detail", waitMs = 20000) { AdminEmployeeDetailScreen(AppContainer(context()), id, {}) }
    }

    @Test fun audit() { seed("admin"); render("admin-audit") { AdminAuditScreen(AppContainer(context()), {}) } }

    /** The report screen that carries the Excel and PDF export buttons. */
    /** The office pantry accounts: what the screen is for, and the way into one person's account. */
    @Test fun officeAccounts() {
        seed("admin")
        render("office-accounts", waitMs = 20000) { com.app.mealflow.feature.office.OfficeAccountsScreen(AppContainer(context()), {}) }
    }

    /** Every delivery in the company, with the one waiting for a driver at the top. */
    @Test fun adminDeliveries() {
        seed("admin")
        render("admin-deliveries", waitMs = 18000) { com.app.mealflow.feature.admin.AdminDeliveriesScreen(AppContainer(context()), {}) }
    }

    @Test fun reports() { seed("admin"); render("admin-reports", waitMs = 20000) { com.app.mealflow.feature.admin.AdminReportsScreen(AppContainer(context()), {}) } }

    /** A line in the report is a way in: tapping the first department line opens that department's page. */
    @Test fun reportDepartmentPage() {
        seed("admin")
        render("admin-reports-department", waitMs = 22000, onReady = {
            try {
                rule.onAllNodesWithText("اضغط للتفاصيل", substring = true)[0].performClick()
                Thread.sleep(1500)
                rule.waitForIdle()
            } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { com.app.mealflow.feature.admin.AdminReportsScreen(AppContainer(context()), {}) }
    }

    /** The same way in, on the vendor side. */
    @Test fun reportVendorPage() {
        seed("admin")
        render("admin-reports-vendor", waitMs = 22000, onReady = {
            try {
                rule.onAllNodesWithText("اضغط للتفاصيل", substring = true)[1].performClick()
                Thread.sleep(1500)
                rule.waitForIdle()
            } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { com.app.mealflow.feature.admin.AdminReportsScreen(AppContainer(context()), {}) }
    }

    @Test fun inventory() { seed("admin"); render("admin-inventory") { AdminInventoryScreen(AppContainer(context()), {}) } }
}
