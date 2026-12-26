package com.moblized.homehub

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole app, used the way a person would on the first day. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xhdpi")
class AppTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    @Test
    fun `add a supplement, take it, then delete it`() {
        tap("Add supplement")
        tap("Zinc")
        compose.onNodeWithText("How many tablets are left (optional)").performScrollTo().performTextInput("30")
        tap("Save")
        compose.onNodeWithText("0 of 1 taken").assertIsDisplayed()
        tap("Zinc")
        compose.onNodeWithText("Taken").assertIsDisplayed()

        tap("Supplements")
        compose.onNodeWithText("29").assertIsDisplayed()
        tap("Zinc")
        compose.onNodeWithText("Delete supplement").performScrollTo().performClick()
        tap("Delete")
        compose.onNodeWithText("Add your first supplement").assertIsDisplayed()

        tap("Reminders")
        tap("Evening")
        compose.onNodeWithText("Evening time").assertIsDisplayed()
    }
}
