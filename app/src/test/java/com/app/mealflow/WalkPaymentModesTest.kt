package com.app.mealflow

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.office.OfficeProviderScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two payment steps the owner settled: the employee's three ways, and the office boy's two at the supplier. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkPaymentModesTest : WalkBase() {

    @Test fun purchaseChooser() {
        seed("office")
        render("office-purchase-choice", waitMs = 16000, onReady = {
            runCatching { rule.onNodeWithText("طلبات المنتجات").performClick() }
            rule.waitForIdle()
            Thread.sleep(9000)
            runCatching { rule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("بدء الشراء")) }
            rule.waitForIdle()
            runCatching { rule.onNodeWithText("بدء الشراء").performClick() }
        }) { OfficeProviderScreen(AppContainer(context()), {}) }
    }
}
