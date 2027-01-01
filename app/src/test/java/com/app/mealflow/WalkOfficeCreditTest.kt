package com.app.mealflow

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.office.OfficeCheckoutScreen
import com.app.mealflow.feature.office.OfficeOrderDetailScreen
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.UUID

/** The office boy's cash-after-a-week: the chip says so, and the order carries the date it falls due. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkOfficeCreditTest : WalkBase() {

    @Test fun checkout() {
        seed("employee")
        val c = AppContainer(context())
        runBlocking {
            val products = c.office.products()
            products.firstOrNull { it.price > 0 }?.let { c.office.setQuantity(it, 2) }
        }
        render("office-checkout-credit", waitMs = 16000, onReady = {
            runCatching { rule.onNodeWithText("كاش بعد أسبوع").performClick() }
        }) { OfficeCheckoutScreen(c, {}, {}) }
    }

    @Test fun orderDetail() {
        seed("employee")
        val c = AppContainer(context())
        val orderId = runBlocking {
            val mine = c.office.myOrders()
            val existing = mine.firstOrNull { it.paymentMethod == "CREDIT_WEEK" && it.dueDate != null }
            if (existing != null) existing.id else {
                val location = c.office.locations().first()
                val product = c.office.products().firstOrNull { it.price > 0 }
                if (product == null) "" else {
                    c.office.setQuantity(product, 1)
                    c.office.placeOrder(location.id, null, "CREDIT_WEEK", "طلب تجربة للعرض", UUID.randomUUID().toString(), "WEEK").id
                }
            }
        }
        println("ORDER $orderId")
        if (orderId.isNotBlank()) render("office-order-credit", waitMs = 16000) { OfficeOrderDetailScreen(c, orderId, {}) }
    }
}
