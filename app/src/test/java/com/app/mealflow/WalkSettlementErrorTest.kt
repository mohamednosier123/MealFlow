package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.AdminVendorSettlementsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Two requests feed the settlements screen; when both fail the reader should see one message, not two. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkSettlementErrorTest : WalkBase() {

    @Test fun oneErrorCard() {
        // A token the server will refuse, so both loads fail without waiting for the server to fall over.
        File("/tmp/tokens.json").writeText("""{"finance":{"token":"not-a-real-token","roles":["FINANCE"]}}""")
        try {
            seed("finance")
            render("settlements-error", waitMs = 12000) { AdminVendorSettlementsScreen(AppContainer(context()), {}) }
        } finally {
            File("/tmp/tokens.json").delete()
        }
    }
}
