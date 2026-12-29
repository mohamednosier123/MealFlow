package com.app.mealflow

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.app.mealflow.feature.auth.LoginScreen
import com.app.mealflow.feature.home.HomeScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The new name on the two screens a person meets first: the sign-in screen and the home screen. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class NameShotsTest : WalkBase() {

    @Test fun home() {
        seed("employee")
        render("name-home-ar", waitMs = 20000) {
            HomeScreen(AppContainer(context()), session("employee"), {}, {}, {}, onOpenOrder = {}, onOpenNotifications = {})
        }
    }

    @Test fun login() {
        seed("employee")
        render("name-login-ar", waitMs = 4000) { LoginScreen(AppContainer(context())) }
    }
}
