package com.futsch1.medtimer.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass.Companion.BREAKPOINTS_V1
import androidx.window.core.layout.computeWindowSizeClass
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ScrollableAlertDialogTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `content taller than the screen scrolls above the buttons`() {
        var confirmed = 0
        composeTestRule.setContent {
            MedTimerTheme {
                ScrollableAlertDialog(
                    onDismissRequest = {},
                    confirmButton = { TextButton(onClick = { confirmed++ }) { Text("Save") } },
                    dismissButton = { TextButton(onClick = {}) { Text("Cancel") } },
                ) {
                    repeat(60) { Text("Line $it") }
                }
            }
        }

        composeTestRule.onNodeWithText("Line 59").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save").assertIsDisplayed().performClick()

        assertEquals(1, confirmed)
    }

    @Test
    fun `the icon shows in a window of medium height`() {
        showWithIcon(heightDp = 480f)

        composeTestRule.onNodeWithTag(ICON).assertIsDisplayed()
    }

    @Test
    fun `the icon is left out in a window of compact height`() {
        showWithIcon(heightDp = 400f)

        composeTestRule.onNodeWithTag(ICON).assertDoesNotExist()
        composeTestRule.onNodeWithText("Title").assertIsDisplayed()
    }

    @Test
    fun `the body can adapt to its width`() {
        composeTestRule.setContent {
            MedTimerTheme {
                ScrollableAlertDialog(onDismissRequest = {}, confirmButton = CLOSE_BUTTON) {
                    BoxWithConstraints { Text(if (maxWidth > 0.dp) "Measured" else "Unmeasured") }
                }
            }
        }

        composeTestRule.onNodeWithText("Measured").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w851dp-h393dp-land")
    fun `a phone in landscape gets the same maximum width as a tablet`() {
        showWithIcon(heightDp = 393f, widthDp = 851f, body = { Box(Modifier.fillMaxWidth().height(24.dp)) })

        composeTestRule.onNodeWithTag(DIALOG).assertWidthIsEqualTo(560.dp)
    }

    private fun showWithIcon(heightDp: Float, widthDp: Float = 800f, body: @Composable () -> Unit = { Text("Body") }) {
        composeTestRule.setContent {
            MedTimerTheme {
                ScrollableAlertDialog(
                    onDismissRequest = {},
                    confirmButton = CLOSE_BUTTON,
                    modifier = Modifier.testTag(DIALOG),
                    icon = { Box(Modifier.size(24.dp).testTag(ICON)) },
                    title = { Text("Title") },
                    windowAdaptiveInfo = WindowAdaptiveInfo(
                        windowSizeClass = BREAKPOINTS_V1.computeWindowSizeClass(widthDp = widthDp, heightDp = heightDp),
                        windowPosture = Posture(),
                    ),
                ) {
                    body()
                }
            }
        }
    }

    private companion object {
        const val ICON = "icon"
        const val DIALOG = "dialog"
        val CLOSE_BUTTON = @Composable { TextButton(onClick = {}) { Text("Close") } }
    }
}
