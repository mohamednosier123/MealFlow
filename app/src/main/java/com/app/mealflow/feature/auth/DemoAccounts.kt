package com.app.mealflow.feature.auth

/**
 * The demo accounts the test build offers on the sign-in screen. One list, one place: adding, renaming or removing a
 * demo person happens here and nowhere else, and the screen only draws what it finds.
 *
 * Every one of these was checked against the dev server's login endpoint. They are seeded demo logins, not real
 * people, and they are only reachable from a test build. The second company's accounts (personNN@demo150...) are
 * deliberately not here: they belong to another company, not to the demo.
 */
data class DemoAccount(
    val roleAr: String,
    val roleEn: String,
    val nameAr: String,
    val nameEn: String,
    val email: String,
    val password: String = "ChangeMe-123!",
)

val DEMO_ACCOUNTS: List<DemoAccount> = listOf(
    DemoAccount("صاحب شركة", "Company owner", "أدمن تجريبي", "Demo admin", "admin@demo.local"),
    DemoAccount("مالية", "Finance", "مالية تجريبية", "Demo finance", "finance@demo.local"),
    DemoAccount("مسؤول خدمات", "Coordinator", "منسق خدمة تجريبي", "Demo coordinator", "coordinator@demo.local"),
    DemoAccount("أوفيس بوي", "Office boy", "أوفيس بوي تجريبي", "Demo office boy", "office@demo.local"),
    DemoAccount("موظف", "Employee", "محمد ناصر (تجريبي)", "Mohamed Nosier (demo)", "employee@demo.local"),
    DemoAccount("موظف تاني", "Second employee", "موظف تجريبي ٢", "Demo employee 2", "employee2@demo.local"),
    DemoAccount("مطعم", "Restaurant", "مورد تجريبي", "Demo vendor", "vendor@demo.local"),
    DemoAccount("مشرف بوفيه", "Buffet operator", "مشرف بوفيه تجريبي", "Demo buffet operator", "buffet@demo.local"),
    DemoAccount("مندوب", "Driver", "سواق تجريبي", "Demo driver", "driver@demo.local"),
    DemoAccount("إدارة منصة", "Platform admin", "إدارة المنصة", "Platform admin", "root@mealflow.local"),
)
