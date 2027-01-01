package com.app.mealflow

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.office.OfficeCheckoutScreen
import com.app.mealflow.feature.office.OfficeProviderScreen
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The office counter's week cash: the debt, taking the cash, and the order that goes through once it is taken. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkOfficeProviderTest : WalkBase() {

    /** The credit tab arms the provider's phone reminder, and WorkManager is off in this harness. */
    private fun initWorkManager() {
        runCatching { androidx.work.WorkManager.initialize(context(), androidx.work.Configuration.Builder().build()) }
            .onFailure { println("WM-INIT " + it.message) }
    }

    private fun openCreditTab() {
        runCatching { rule.onNodeWithText("الآجل").performClick() }
        rule.waitForIdle()
        // the tab loads its list after it is selected; the settle window in render() is short
        Thread.sleep(9000)
        rule.waitForIdle()
    }

    @Test fun creditDue() {
        seed("office"); initWorkManager()
        render("office-credit-due", waitMs = 16000, onReady = { openCreditTab() }) { OfficeProviderScreen(AppContainer(context()), {}) }
    }

    @Test fun creditPaid() {
        seed("office"); initWorkManager()
        render("office-credit-paid", waitMs = 16000, onReady = {
            openCreditTab()
            runCatching { rule.onNodeWithText("استلمت المبلغ").performClick() }
        }) { OfficeProviderScreen(AppContainer(context()), {}) }
    }

    @Test fun checkoutAccepted() {
        seed("employee")
        val c = AppContainer(context())
        runBlocking {
            val products = c.office.products()
            products.firstOrNull { it.price > 0 }?.let { c.office.setQuantity(it, 1) }
        }
        render("office-checkout-accepted", waitMs = 16000, onReady = {
            runCatching { rule.onAllNodes(isSelectable())[0].performClick() }
            rule.waitForIdle()
            runCatching { rule.onNodeWithText("كاش بعد أسبوع").performClick() }
            rule.waitForIdle()
            // the confirm button sits below the fold on a phone-sized screen
            runCatching { rule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("تأكيد الطلب")) }
            rule.waitForIdle()
            runCatching { rule.onNodeWithText("تأكيد الطلب").performClick() }
        }) { OfficeCheckoutScreen(c, {}, {}) }
    }
}
