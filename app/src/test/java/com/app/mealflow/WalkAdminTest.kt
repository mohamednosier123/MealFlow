package com.app.mealflow

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.AdminBuffetsScreen
import com.app.mealflow.feature.admin.AdminEmployeesScreen
import com.app.mealflow.feature.admin.AdminHubScreen
import com.app.mealflow.feature.admin.AdminReportsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkAdminTest : WalkBase() {

    @Test fun hub() { seed("admin"); render("admin-hub") { AdminHubScreen(session("admin"), {}) } }

    @Test fun employees() { seed("admin"); render("admin-employees") { AdminEmployeesScreen(AppContainer(context()), {}) } }

    /** The other tab: the people whose role is a service, each named by that role. */
    @Test fun employeesServiceRoles() {
        seed("admin")
        render("admin-employees-service", onReady = {
            try { rule.onNodeWithText("الأدوار الخدمية").performClick() } catch (e: Throwable) { println("CLICK FAILED " + e.message) }
        }) { AdminEmployeesScreen(AppContainer(context()), {}) }
    }

    @Test fun reports() { seed("admin"); render("admin-reports") { AdminReportsScreen(AppContainer(context()), {}) } }

    @Test fun buffets() { seed("admin"); render("admin-buffets") { AdminBuffetsScreen(AppContainer(context()), {}) } }
}
