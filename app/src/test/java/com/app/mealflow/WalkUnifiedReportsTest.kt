package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.UnifiedReportsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every service in one table: per employee, spent and owed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h2200dp-xxhdpi", application = android.app.Application::class)
class WalkUnifiedReportsTest : WalkBase() {

    @Test fun unified() {
        seed("admin")
        render("admin-unified-reports", waitMs = 18000) { UnifiedReportsScreen(AppContainer(context()), {}) }
    }
}
