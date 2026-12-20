package com.app.mealflow.feature.orders

import com.app.mealflow.core.network.GroupSummaryDto
import com.app.mealflow.core.network.MoneyDto
import com.app.mealflow.core.network.OrderDto
import com.app.mealflow.core.network.OrderLineDto
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderFilterTests {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 20)
    private val money = MoneyDto("10.00")

    private fun order(status: String, vendor: String, day: String, vararg dishes: String) = OrderDto(
        id = "o-$vendor-$day", employeeId = "e", vendorId = "v", vendorName = vendor, status = status, paymentStatus = "UNPAID",
        lines = dishes.map { OrderLineDto("i", it, money, 1, money) }, itemsTotal = money, deliveryFee = money, companySubsidy = money,
        employeePays = money, createdAt = "${day}T10:00:00Z",
    )

    private fun group(title: String, vendor: String, day: String) = GroupSummaryDto(
        id = "g-$title", title = title, vendorName = vendor, status = "OPEN", memberCount = 2, itemCount = 3, myPays = money, createdAt = "${day}T10:00:00Z",
    )

    private val alone = order("SUBMITTED", "Demo Coffee Corner", "2026-12-20", "Espresso", "Cappuccino")
    private val sharedOrder = order("SHARED", "بشندي Beshendy", "2026-12-16", "فول مدمس Foul medames")
    private val old = order("DELIVERED", "Beshendy", "2026-10-01", "Falafel")

    private fun f(block: (OrderFilter) -> OrderFilter) = block(OrderFilter())
    private fun OrderFilter.run(vararg o: OrderDto) = o.filter { matchesOrder(it, zone, today) }

    @Test fun aloneAndSharedSplitTheOrders() {
        assertEquals(listOf(alone, old), f { it.copy(kind = OrderKind.ALONE) }.run(alone, sharedOrder, old))
        assertEquals(listOf(sharedOrder), f { it.copy(kind = OrderKind.SHARED) }.run(alone, sharedOrder, old))
        assertEquals(3, OrderFilter().run(alone, sharedOrder, old).size)
    }

    @Test fun groupsAreSharedAndNeverAlone() {
        val g = group("Team lunch", "Beshendy", "2026-12-18")
        assertTrue(f { it.copy(kind = OrderKind.SHARED) }.matchesGroup(g, zone, today))
        assertFalse(f { it.copy(kind = OrderKind.ALONE) }.matchesGroup(g, zone, today))
    }

    @Test fun periodsAreMeasuredInDaysIncludingToday() {
        assertEquals(listOf(alone), f { it.copy(period = OrderPeriod.TODAY) }.run(alone, sharedOrder, old))
        assertEquals(listOf(alone, sharedOrder), f { it.copy(period = OrderPeriod.WEEK) }.run(alone, sharedOrder, old))
        assertEquals(listOf(alone, sharedOrder), f { it.copy(period = OrderPeriod.MONTH) }.run(alone, sharedOrder, old))
    }

    @Test fun aCustomRangeIsInclusiveAndEitherEndCanBeEmpty() {
        val range = f { it.copy(period = OrderPeriod.CUSTOM, from = "2026-12-16", to = "2026-12-20") }
        assertEquals(listOf(alone, sharedOrder), range.run(alone, sharedOrder, old))
        assertEquals(listOf(old), f { it.copy(period = OrderPeriod.CUSTOM, to = "2026-10-31") }.run(alone, sharedOrder, old))
        assertEquals(listOf(alone, sharedOrder), f { it.copy(period = OrderPeriod.CUSTOM, from = "2026-12-01") }.run(alone, sharedOrder, old))
    }

    @Test fun searchFindsRestaurantsAndDishesInEitherLanguageAndNeedsEveryWord() {
        assertEquals(listOf(alone), f { it.copy(query = "espresso") }.run(alone, sharedOrder, old))
        assertEquals(listOf(alone), f { it.copy(query = "coffee espresso") }.run(alone, sharedOrder, old))
        assertTrue(f { it.copy(query = "coffee falafel") }.run(alone, sharedOrder, old).isEmpty())
        assertEquals(listOf(sharedOrder), f { it.copy(query = "فول") }.run(alone, sharedOrder, old))
        assertEquals(listOf(sharedOrder, old), f { it.copy(query = "beshendy") }.run(alone, sharedOrder, old))
    }

    @Test fun arabicSpellingVariantsMatch() {
        val o = order("SUBMITTED", "مطعم", "2026-12-20", "أرز بالخضار", "شوربة")
        assertTrue(f { it.copy(query = "ارز") }.matchesOrder(o, zone, today))
        assertTrue(f { it.copy(query = "شوربه") }.matchesOrder(o, zone, today))      // ta marbuta typed as ha
    }

    @Test fun filtersCombine() {
        val combined = f { it.copy(kind = OrderKind.ALONE, period = OrderPeriod.WEEK, query = "cappuccino") }
        assertEquals(listOf(alone), combined.run(alone, sharedOrder, old))
        assertTrue(combined.isActive)
        assertFalse(OrderFilter().isActive)
    }
}
