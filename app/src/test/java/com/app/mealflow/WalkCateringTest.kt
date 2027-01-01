package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.catering.CateringEventScreen
import com.app.mealflow.feature.catering.CateringEventsScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Company catering: the event, the offers, the cost the company approves, and the office's receipt. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h1400dp-xxhdpi", application = android.app.Application::class)
class WalkCateringTest : WalkBase() {

    private val eventId = "856fd9ac-1113-44e9-b692-0115864a7a5d"

    @Test fun events() {
        seed("admin")
        render("catering-events", waitMs = 16000) { CateringEventsScreen(AppContainer(context()), {}, {}) }
    }

    @Test fun detail() {
        seed("admin")
        render("catering-offers", waitMs = 16000) { CateringEventScreen(eventId, AppContainer(context()), {}) }
    }

    @Test fun selected() {
        seed("admin")
        render("catering-selected", waitMs = 16000) { CateringEventScreen(eventId, AppContainer(context()), {}) }
    }

    @Test fun approved() {
        seed("admin")
        render("catering-approved", waitMs = 16000) { CateringEventScreen(eventId, AppContainer(context()), {}) }
    }

    @Test fun received() {
        seed("admin")
        render("catering-received", waitMs = 16000) { CateringEventScreen(eventId, AppContainer(context()), {}) }
    }
}
