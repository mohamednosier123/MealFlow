package com.app.mealflow

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.admin.AdminBuffetSessionScreen
import com.app.mealflow.feature.office.OfficeCheckoutScreen
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two cash-week paths: the buffet counter, and the office order that an unsettled week blocks. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h3200dp-xxhdpi", application = android.app.Application::class)
class WalkCreditChecksTest : WalkBase() {

    private val session = "11111111-2222-4333-8444-555555555555"

    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h1500dp-xxhdpi", application = android.app.Application::class)
    fun buffetCash() {
        seed("admin")
        // The week-cash bookings sit further down the list; scroll to the button so the shot shows it on the right booking.
        render("buffet-week-cash", waitMs = 18000, onReady = {
            runCatching {
                rule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText("حصّل الكاش", substring = true))
            }.onFailure { println("SCROLLFAIL " + it.message) }
        }) { AdminBuffetSessionScreen(AppContainer(context()), session, {}) }
    }

    @Test fun checkoutRefusal() {
        seed("employee")
        val c = AppContainer(context())
        runBlocking {
            val products = c.office.products()
            products.firstOrNull { it.price > 0 }?.let { c.office.setQuantity(it, 1) }
        }
        render("office-checkout-refusal", waitMs = 16000, onReady = {
            // The location row is not itself clickable; its radio button is, and that is what a finger hits.
            runCatching { rule.onAllNodes(androidx.compose.ui.test.isSelectable())[0].performClick() }
            rule.waitForIdle()
            runCatching { rule.onNodeWithText("كاش بعد أسبوع").performClick() }
            rule.waitForIdle()
            runCatching { rule.onNodeWithText("تأكيد الطلب").performClick() }
        }) { OfficeCheckoutScreen(c, {}, {}) }
    }
}
