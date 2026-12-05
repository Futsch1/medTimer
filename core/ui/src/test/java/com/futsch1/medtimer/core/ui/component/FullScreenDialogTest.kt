package com.futsch1.medtimer.core.ui.component

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.window.core.layout.WindowSizeClass.Companion.BREAKPOINTS_V2
import androidx.window.core.layout.computeWindowSizeClass
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FullScreenDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val closeLabel = ApplicationProvider.getApplicationContext<Context>().getString(R.string.close)

    private var dismissed = 0
    private var confirmed = 0

    private fun show(lines: Int = 3) {
        composeTestRule.setContent {
            MedTimerTheme {
                FullScreenDialog(
                    onDismissRequest = { dismissed++ },
                    title = { Text("Title") },
                    confirmButton = { TextButton(onClick = { confirmed++ }) { Text("Save") } },
                ) {
                    repeat(lines) { Text("Line $it") }
                }
            }
        }
    }

    @Test
    fun `the close icon asks to dismiss and the confirm action confirms`() {
        show()

        composeTestRule.onNodeWithContentDescription(closeLabel).performClick()
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(1, dismissed)
        assertEquals(1, confirmed)
    }

    @Test
    fun `a long body scrolls below the top app bar`() {
        show(lines = 60)

        composeTestRule.onNodeWithText("Line 59").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Title").assertIsDisplayed()
    }

    @Test
    fun `a phone in portrait or landscape prefers the full-screen dialog`() {
        assertTrue(adaptiveInfo(widthDp = 411f, heightDp = 891f).prefersFullScreenDialog())
        assertTrue(adaptiveInfo(widthDp = 891f, heightDp = 411f).prefersFullScreenDialog())
    }

    @Test
    fun `a tablet in portrait or landscape prefers the basic dialog`() {
        assertFalse(adaptiveInfo(widthDp = 800f, heightDp = 1280f).prefersFullScreenDialog())
        assertFalse(adaptiveInfo(widthDp = 1280f, heightDp = 800f).prefersFullScreenDialog())
    }

    private fun adaptiveInfo(widthDp: Float, heightDp: Float) =
        WindowAdaptiveInfo(BREAKPOINTS_V2.computeWindowSizeClass(widthDp = widthDp, heightDp = heightDp), Posture())
}
