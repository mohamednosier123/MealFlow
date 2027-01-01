package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.orders.OrderDetailScreen
import com.app.mealflow.feature.orders.OrdersScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two screens the owner asked to check against the server: one order in full, and the list with its group card. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp-xxhdpi", application = android.app.Application::class)
class WalkReviewTest : WalkBase() {

    private val orderId = "b59e4a34-ca6a-44fd-8961-3180226033f2"

    @Test fun orderDetail() {
        seed("employee")
        render("review-order-detail", waitMs = 16000) { OrderDetailScreen(orderId, AppContainer(context()), {}, {}) }
    }

    @Test fun ordersList() {
        seed("employee")
        render("review-orders-list", waitMs = 16000) { OrdersScreen(AppContainer(context()), {}, {}, {}) }
    }
}
