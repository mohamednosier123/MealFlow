package com.app.mealflow.core.ui

/**
 * Every code the server sends ends up on a screen, and the server keeps adding codes after a build ships. A code this
 * build has no label for must never reach the reader as "something went wrong" or as raw English shouting in an Arabic
 * screen: it becomes words ("ALLOWANCE_APPLIED" -> "Allowance applied") and the build keeps working.
 */
fun humanizeCode(code: String?): String {
    val words = code?.trim()?.replace('-', '_')?.split('_')?.filter { it.isNotBlank() }.orEmpty()
    if (words.isEmpty()) return "—"
    return words.mapIndexed { i, w ->
        val lower = w.lowercase()
        if (i == 0) lower.replaceFirstChar { it.uppercase() } else lower
    }.joinToString(" ")
}

/** How the employee paid. Cash and deferred are the only ways; the rest are here so an older or newer server still reads. */
@androidx.compose.runtime.Composable
fun paymentMethodLabel(method: String?): String {
    val code = method?.trim()?.uppercase().orEmpty()
    return when (code) {
        "", "NULL", "UNKNOWN" -> t("Not recorded", "غير مسجّلة")
        // One map for every internal place (office and buffet). The codes the server retired still read the same:
        // IMMEDIATE was cash, DEFERRED was the tab, and the buffet's CASH_IN_A_WEEK is CREDIT_WEEK.
        "CASH", "IMMEDIATE" -> t("Cash now", "كاش دلوقتي")
        "TAB", "DEFERRED" -> t("Deferred to my salary", "آجل على المرتب")
        "CREDIT_WEEK", "CREDIT", "CASH_IN_A_WEEK" -> t("Cash after a week", "كاش بعد أسبوع")
        "ALLOWANCE" -> t("From the allowance", "من البدل")
        "WALLET" -> t("Wallet", "المحفظة")
        "CARD" -> t("Card", "بطاقة")
        "PAYROLL" -> t("Deducted from salary", "خصم من المرتب")
        else -> humanizeCode(method)
    }
}

/**
 * The categories a person can switch notifications on and off for, said in their language. The server sends its own
 * code (ORDER_STATUS, GROUP_NUDGE ...); a screen that prints the code turned into lowercase English words is an Arabic
 * screen with an English line in the middle of it.
 */
@androidx.compose.runtime.Composable
fun notificationCategoryLabel(category: String?): String {
    val code = category?.trim()?.uppercase().orEmpty()
    return when (code) {
        "ORDER_STATUS" -> t("Order status", "حالة طلبك")
        "GROUP_INVITED" -> t("An invitation to a shared order", "دعوة لطلب جماعي")
        "GROUP_JOINED" -> t("Someone joined your order", "حد انضم لطلبك")
        "GROUP_ITEMS_CHANGED" -> t("A member changed his items", "عضو غيّر أصنافه")
        "GROUP_CONFIRMED" -> t("The shared order was confirmed", "الطلب الجماعي اتأكد")
        "GROUP_STATUS" -> t("Shared order status", "حالة الطلب الجماعي")
        "GROUP_NUDGE" -> t("A reminder about a shared order", "تنبيه في الطلب الجماعي")
        "GROUP_MESSAGE" -> t("Messages on a shared order", "رسائل الطلب الجماعي")
        "VENDOR_NEW_ORDER" -> t("A new order for the kitchen", "طلب جديد للمطبخ")
        "VENDOR_ORDER_UPDATED" -> t("An order was updated", "طلب اتعدّل")
        "VENDOR_ORDER_REMINDER" -> t("An order is waiting for the kitchen", "طلب مستني رد المطبخ")
        "VENDOR_CALL" -> t("The kitchen is calling", "المطبخ بيتصل")
        "CALL_OUTCOME" -> t("The result of a call", "نتيجة اتصال")
        "LOW_STOCK" -> t("Stock is running low", "المخزون قرّب يخلص")
        "OFFICE_UPDATE" -> t("Office request update", "تحديث على طلب المكتب")
        "OFFICE_LOCATION_MISSING" -> t("A delivery place is missing", "مكان التسليم ناقص")
        else -> t("Other notifications", "إشعارات أخرى")
    }
}

/** The state of the money on an order, whoever is reading it. */
@androidx.compose.runtime.Composable
fun paymentStateLabel(status: String?): String {
    val code = status?.trim()?.uppercase().orEmpty()
    return when (code) {
        "", "NULL", "UNKNOWN" -> t("Not recorded", "غير مسجّلة")
        "UNPAID", "PENDING" -> t("Not paid yet", "لسه ما اتدفعتش")
        "PARTIALLY_PAID" -> t("Partly paid", "متدفعش جزء منها")
        "PAID", "SETTLED" -> t("Paid", "اتدفعت")
        "REFUND_PENDING" -> t("Refund on the way", "الاسترداد في الطريق")
        "REFUNDED" -> t("Refunded", "اتردّت")
        "FAILED" -> t("Payment failed", "الدفع فشل")
        // nothing is owed on it: the order was called off before any money was asked for
        "NONE" -> t("Nothing to pay", "مفيش مطلوب")
        else -> humanizeCode(status)
    }
}

/**
 * A code with no label yet, said in the reader's language: the frame is translated, the code stays as the server sent
 * it so support can act on it. Never a raw code alone and never an error.
 */
@androidx.compose.runtime.Composable
fun unknownCodeLabel(code: String?): String =
    if (code.isNullOrBlank()) t("Unknown", "غير معروف") else t("Other", "أخرى") + ": " + humanizeCode(code)

/** What a person's role is called on screen. Unknown codes fall back to readable words, never to a raw code. */
@androidx.compose.runtime.Composable
fun roleLabel(code: String?): String = when (code?.trim()?.uppercase().orEmpty()) {
    "COMPANY_ADMIN" -> t("Admin", "أدمن")
    "VENDOR_MANAGER" -> t("Vendor", "مورد")
    "FINANCE_ADMIN" -> t("Finance", "مالية")
    "DRIVER" -> t("Driver", "سواق")
    "OFFICE_PROVIDER" -> t("Office boy", "أوفيس بوي")
    "BUFFET_OPERATOR" -> t("Buffet operator", "مشرف بوفيه")
    "COORDINATOR" -> t("Service coordinator", "منسق خدمة")
    "EMPLOYEE" -> t("Employee", "موظف")
    else -> humanizeCode(code)
}

/** The role worth naming on a row: the service one, since EMPLOYEE rides along with every driver and office boy. */
fun primaryRoleCode(roles: List<String>): String? =
    roles.firstOrNull { it.uppercase() != "EMPLOYEE" } ?: roles.firstOrNull()
