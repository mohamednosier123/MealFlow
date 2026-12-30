package com.app.mealflow

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.feature.gifts.GiftEmptyState
import com.app.mealflow.feature.gifts.MyGiftsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The employee's own gifts: one with a gift in it, and the empty state as it reads when there is none. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class WalkGiftsTest : WalkBase() {

    @Test fun myGiftsWithGift() {
        seed("driver")
        render("gifts-mine", waitMs = 18000) { MyGiftsScreen(AppContainer(context()), onBack = {}) }
    }

    @Test fun myGiftsEmpty() {
        seed("employee")
        render("gifts-mine-empty", waitMs = 4000) {
            ScreenScaffold(title = "هداياي", onBack = {}) { padding ->
                GiftEmptyState(Modifier.fillMaxSize().padding(padding).padding(24.dp))
            }
        }
    }
}
