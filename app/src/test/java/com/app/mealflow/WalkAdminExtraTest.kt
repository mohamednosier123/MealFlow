package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.AdminAllowanceScreen
import com.app.mealflow.feature.admin.AdminAuditScreen
import com.app.mealflow.feature.admin.AdminDepartmentsScreen
import com.app.mealflow.feature.admin.AdminInventoryScreen
import com.app.mealflow.feature.admin.AdminPoliciesScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkAdminExtraTest : WalkBase() {

    @Test fun policies() { seed("admin"); render("admin-policies") { AdminPoliciesScreen(AppContainer(context()), {}) } }

    @Test fun allowance() { seed("admin"); render("admin-allowance") { AdminAllowanceScreen(AppContainer(context()), {}) } }

    @Test fun departments() { seed("admin"); render("admin-departments") { AdminDepartmentsScreen(AppContainer(context()), {}) } }

    @Test fun audit() { seed("admin"); render("admin-audit") { AdminAuditScreen(AppContainer(context()), {}) } }

    /** The report screen that carries the Excel and PDF export buttons. */
    @Test fun reports() { seed("admin"); render("admin-reports", waitMs = 20000) { com.app.mealflow.feature.admin.AdminReportsScreen(AppContainer(context()), {}) } }

    @Test fun inventory() { seed("admin"); render("admin-inventory") { AdminInventoryScreen(AppContainer(context()), {}) } }
}
