package com.app.mealflow

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.network.MoneyDto
import com.app.mealflow.core.network.OrderStatementRowDto
import com.app.mealflow.core.ui.MealFlowTheme
import com.app.mealflow.feature.orders.StatementRow
import com.app.mealflow.feature.wallet.CompanyOwedCard
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The wallet's company-owed line and the statement's allowance line, drawn with fixed data. No network needed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalletShotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File("/tmp/walk").apply { mkdirs() }

    private fun arabic() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        com.app.mealflow.core.ui.AppLanguage.arabic = true
        org.robolectric.RuntimeEnvironment.setQualifiers("+ar-rEG")
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        arabic()
        rule.setContent { MealFlowTheme { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } } }
        val end = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < end) { rule.waitForIdle(); Thread.sleep(60) }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            val w = android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY)
            val h = android.view.View.MeasureSpec.makeMeasureSpec(1500, android.view.View.MeasureSpec.EXACTLY)
            view.measure(w, h); view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        FileOutputStream(File(outDir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${bitmap.width}x${bitmap.height}")
    }

    @Test fun owedCard() = shot("wallet-owed") {
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
            CompanyOwedCard(MoneyDto("245.50", "EGP"))
        }
    }

    @Test fun statementWithAllowanceLine() = shot("statement-allowance") {
        Column(Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatementRow(
                OrderStatementRowDto(
                    orderId = "o-1", vendorName = "كافيه كورنر", createdAt = "2026-12-30T12:24:00Z", status = "DELIVERED",
                    itemsTotal = MoneyDto("95.00"), deliveryFee = MoneyDto("10.00"),
                    companySubsidy = MoneyDto("60.00"), employeePays = MoneyDto("45.00"),
                    paymentMethod = "DEFERRED", paymentStatus = "PENDING",
                ),
            )
            StatementRow(
                OrderStatementRowDto(
                    orderId = "o-1", vendorName = "كافيه كورنر", createdAt = "2026-12-30T12:24:00Z",
                    itemsTotal = MoneyDto("0.00"), deliveryFee = MoneyDto("0.00"),
                    companySubsidy = MoneyDto("60.00"), employeePays = MoneyDto("0.00"),
                    type = "COMPANY_SUBSIDY_EXPENSE",
                ),
            )
        }
    }
}
