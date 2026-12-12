package com.futsch1.medtimer.core.ui.component

import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.window.core.layout.WindowSizeClass.Companion.BREAKPOINTS_V2
import androidx.window.core.layout.computeWindowSizeClass
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PickerFieldsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var pickedTime: LocalTime? = null
    private var pickedDate: LocalDate? = null
    private var pickedDateTime: LocalDateTime? = null

    private fun show(adaptiveInfo: WindowAdaptiveInfo, content: @Composable (WindowAdaptiveInfo) -> Unit) {
        composeTestRule.setContent { MedTimerTheme { content(adaptiveInfo) } }
    }

    @Composable
    private fun TimeField(adaptiveInfo: WindowAdaptiveInfo) {
        TimePickerField(TIME, { pickedTime = it }, "Time", Modifier.testTag(FIELD), windowAdaptiveInfo = adaptiveInfo)
    }

    @Composable
    private fun DateField(adaptiveInfo: WindowAdaptiveInfo) {
        DatePickerField(DATE, { pickedDate = it }, "Date", Modifier.testTag(FIELD), windowAdaptiveInfo = adaptiveInfo)
    }

    @Composable
    private fun DateTimeField(adaptiveInfo: WindowAdaptiveInfo) {
        DateTimePickerField(LocalDateTime.of(DATE, TIME), { pickedDateTime = it }, "Start", "start", Modifier.testTag(FIELD), windowAdaptiveInfo = adaptiveInfo)
    }

    private fun clickField() = composeTestRule.onNodeWithTag(FIELD).performClick()

    private fun confirm(pickerTag: String) {
        composeTestRule.onNode(hasTestTag(PickerTestTags.CONFIRM) and hasAnyAncestor(hasTestTag(pickerTag))).performClick()
        composeTestRule.waitForIdle()
    }

    private fun pickerShown(tag: String) = composeTestRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun dialogShown() = composeTestRule.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()

    private fun popupShown() = composeTestRule.onAllNodes(isPopup()).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `a compact window opens the time picker as a dialog`() {
        show(COMPACT) { TimeField(it) }

        clickField()

        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
        assertTrue(dialogShown())
        assertFalse(popupShown())
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `a larger window docks the time picker to its field`() {
        show(EXPANDED) { TimeField(it) }

        clickField()

        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
        assertTrue(popupShown())
        assertFalse(dialogShown())
    }

    @Test
    fun `confirming the time picker dialog reports the time and closes the picker`() {
        show(COMPACT) { TimeField(it) }

        clickField()
        confirm(PickerTestTags.TIME_PICKER)

        assertEquals(TIME, pickedTime)
        assertFalse(pickerShown(PickerTestTags.TIME_PICKER))
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `confirming the docked date picker reports the date and closes the picker`() {
        show(EXPANDED) { DateField(it) }

        clickField()
        assertTrue(popupShown())
        confirm(PickerTestTags.DATE_PICKER)

        assertEquals(DATE, pickedDate)
        assertFalse(pickerShown(PickerTestTags.DATE_PICKER))
    }

    @Test
    fun `the date-time field asks for the date and then the time`() {
        show(COMPACT) { DateTimeField(it) }

        clickField()
        assertTrue(pickerShown(PickerTestTags.DATE_PICKER))
        confirm(PickerTestTags.DATE_PICKER)

        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
        assertNull(pickedDateTime)
        confirm(PickerTestTags.TIME_PICKER)

        assertEquals(LocalDateTime.of(DATE, TIME), pickedDateTime)
        assertFalse(pickerShown(PickerTestTags.TIME_PICKER))
    }

    @Test
    fun `an open picker survives a recreation`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { MedTimerTheme { DateTimeField(COMPACT) } }
        clickField()
        confirm(PickerTestTags.DATE_PICKER)

        restorationTester.emulateSavedInstanceStateRestore()

        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
        confirm(PickerTestTags.TIME_PICKER)
        assertEquals(LocalDateTime.of(DATE, TIME), pickedDateTime)
    }

    private companion object {
        const val FIELD = "field"
        val TIME: LocalTime = LocalTime.of(8, 5)
        val DATE: LocalDate = LocalDate.of(2026, 1, 8)
        val COMPACT = adaptiveInfo(widthDp = 411f, heightDp = 891f)
        val EXPANDED = adaptiveInfo(widthDp = 800f, heightDp = 1280f)

        fun adaptiveInfo(widthDp: Float, heightDp: Float) =
            WindowAdaptiveInfo(BREAKPOINTS_V2.computeWindowSizeClass(widthDp = widthDp, heightDp = heightDp), Posture())
    }
}
