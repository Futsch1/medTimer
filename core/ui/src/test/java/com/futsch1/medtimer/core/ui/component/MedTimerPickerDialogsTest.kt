package com.futsch1.medtimer.core.ui.component

import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MedTimerPickerDialogsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var pickedTime: LocalTime? = null
    private var pickedDate: LocalDate? = null
    private var dismissed = false

    private fun setTimeFormat(format: String) {
        Settings.System.putString(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver, Settings.System.TIME_12_24, format)
    }

    private fun showTimePicker(initialTime: LocalTime) {
        composeTestRule.setContent {
            MedTimerTheme {
                MedTimerTimePickerDialog(
                    initialTime = initialTime,
                    onConfirm = { pickedTime = it },
                    onDismissRequest = { dismissed = true },
                )
            }
        }
    }

    @Test
    fun `confirming the time picker returns the initial time`() {
        showTimePicker(LocalTime.of(14, 35))

        composeTestRule.onNodeWithText("OK").performClick()

        assertEquals(LocalTime.of(14, 35), pickedTime)
    }

    @Test
    fun `cancelling the time picker dismisses without a time`() {
        showTimePicker(LocalTime.of(14, 35))

        composeTestRule.onNodeWithText("Cancel").performClick()

        assertTrue(dismissed)
        assertNull(pickedTime)
    }

    @Test
    fun `a time typed in keyboard mode is returned`() {
        setTimeFormat("24")
        showTimePicker(LocalTime.of(8, 0))

        composeTestRule.onNodeWithContentDescription("Switch to text input mode").performClick()
        composeTestRule.onNode(hasSetTextAction() and hasContentDescription("for hour", substring = true)).performTextReplacement("21")
        composeTestRule.onNode(hasSetTextAction() and hasContentDescription("for minutes", substring = true)).performTextReplacement("45")
        composeTestRule.onNodeWithText("OK").performClick()

        assertEquals(LocalTime.of(21, 45), pickedTime)
    }

    @Test
    fun `hours and minutes keep their size when switching to keyboard mode`() {
        setTimeFormat("24")
        // 37 is not on the hour dial, so only the minute selector shows it.
        showTimePicker(LocalTime.of(8, 37))
        val dialSize = fontSizeOf(composeTestRule.onAllNodesWithText("37", useUnmergedTree = true).onFirst())

        composeTestRule.onNodeWithContentDescription("Switch to text input mode").performClick()
        val inputSize = fontSizeOf(composeTestRule.onNode(hasSetTextAction() and hasContentDescription("for minutes", substring = true)))

        assertEquals(dialSize, inputSize)
    }

    private fun fontSizeOf(node: SemanticsNodeInteraction): TextUnit {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().layoutInput.style.fontSize
    }

    @Test
    fun `the time picker follows the system 12-hour setting`() {
        setTimeFormat("12")
        showTimePicker(LocalTime.of(14, 35))

        composeTestRule.onNodeWithText("PM").assertExists()
    }

    @Test
    fun `the time picker follows the system 24-hour setting`() {
        setTimeFormat("24")
        showTimePicker(LocalTime.of(14, 35))

        composeTestRule.onNodeWithText("PM").assertDoesNotExist()
    }

    @Test
    fun `a custom dismiss button hands over the time on the dial instead of dismissing`() {
        var dismissButtonTime: LocalTime? = null
        composeTestRule.setContent {
            MedTimerTheme {
                MedTimerTimePickerDialog(
                    initialTime = LocalTime.of(14, 35),
                    onConfirm = { pickedTime = it },
                    onDismissRequest = { dismissed = true },
                    title = "Taken on 3/29/26",
                    dismissLabel = R.string.change_date,
                    onDismissButtonClick = { dismissButtonTime = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Taken on 3/29/26").assertExists()
        composeTestRule.onNodeWithText("Cancel").assertDoesNotExist()
        composeTestRule.onNodeWithText("Change date").performClick()

        assertEquals(LocalTime.of(14, 35), dismissButtonTime)
        assertFalse(dismissed)
        assertNull(pickedTime)
    }

    @Test
    fun `the max date and earlier days can be picked, later days cannot`() {
        val notAfter = NotAfter(LocalDate.of(2026, 3, 29))

        assertTrue(notAfter.isSelectableDate(utcMillis(LocalDate.of(2026, 3, 28))))
        assertTrue(notAfter.isSelectableDate(utcMillis(LocalDate.of(2026, 3, 29))))
        assertFalse(notAfter.isSelectableDate(utcMillis(LocalDate.of(2026, 3, 30))))
        assertTrue(notAfter.isSelectableYear(2026))
        assertFalse(notAfter.isSelectableYear(2027))
    }

    private fun utcMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `confirming the date picker returns the initial date`() {
        composeTestRule.setContent {
            MedTimerTheme {
                MedTimerDatePickerDialog(
                    initialDate = LocalDate.of(2026, 3, 29),
                    onConfirm = { pickedDate = it },
                    onDismissRequest = { dismissed = true },
                )
            }
        }

        composeTestRule.onNodeWithText("OK").performClick()

        assertEquals(LocalDate.of(2026, 3, 29), pickedDate)
    }

    @Test
    fun `the date picker dialog switches to text input without the mode-switch animation`() {
        composeTestRule.setContent {
            MedTimerTheme {
                MedTimerDatePickerDialog(initialDate = LocalDate.of(2026, 3, 29), onConfirm = { pickedDate = it }, onDismissRequest = {})
            }
        }
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.onNodeWithContentDescription("Switch to text input mode").performClick()
        composeTestRule.mainClock.advanceTimeByFrame()

        // During the animation the month header of the calendar still shows beside the text input.
        assertTrue(composeTestRule.onAllNodesWithText("March 2026", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertEquals(1, composeTestRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.onNodeWithText("OK").performClick()
        assertEquals(LocalDate.of(2026, 3, 29), pickedDate)
    }
}
