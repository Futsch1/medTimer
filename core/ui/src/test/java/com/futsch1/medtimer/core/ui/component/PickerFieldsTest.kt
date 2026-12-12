package com.futsch1.medtimer.core.ui.component

import android.content.Context
import android.provider.Settings
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.test.core.app.ApplicationProvider
import androidx.window.core.layout.WindowSizeClass.Companion.BREAKPOINTS_V2
import androidx.window.core.layout.computeWindowSizeClass
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-rUS")
class PickerFieldsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private var time by mutableStateOf(TIME)
    private var date by mutableStateOf(DATE)
    private var pickedTime: LocalTime? = null
    private var pickedDate: LocalDate? = null

    @Before
    fun setUp() {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
    }

    private fun show(adaptiveInfo: WindowAdaptiveInfo, content: @Composable (WindowAdaptiveInfo) -> Unit) {
        composeTestRule.setContent {
            MedTimerTheme { content(adaptiveInfo) }
        }
    }

    @Composable
    private fun TimeField(adaptiveInfo: WindowAdaptiveInfo) {
        TimePickerField(time, {
            pickedTime = it
            time = it
        }, "Time", Modifier.testTag(FIELD), windowAdaptiveInfo = adaptiveInfo)
    }

    @Composable
    private fun DateField(adaptiveInfo: WindowAdaptiveInfo) {
        DatePickerField(date, {
            pickedDate = it
            date = it
        }, "Date", Modifier.testTag(FIELD), windowAdaptiveInfo = adaptiveInfo)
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
    @Config(qualifiers = "en-rUS-w800dp-h1280dp")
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
    fun `confirming the date picker dialog reports the date and closes the picker`() {
        show(COMPACT) { DateField(it) }

        clickField()
        assertTrue(dialogShown())
        confirm(PickerTestTags.DATE_PICKER)

        assertEquals(DATE, pickedDate)
        assertFalse(pickerShown(PickerTestTags.DATE_PICKER))
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1280dp")
    fun `confirming the docked date picker reports the date and closes the picker`() {
        show(EXPANDED) { DateField(it) }

        clickField()
        assertTrue(popupShown())
        confirm(PickerTestTags.DATE_PICKER)

        assertEquals(DATE, pickedDate)
        assertFalse(pickerShown(PickerTestTags.DATE_PICKER))
    }

    @Test
    fun `an open picker survives a recreation`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { MedTimerTheme { TimeField(COMPACT) } }
        clickField()

        restorationTester.emulateSavedInstanceStateRestore()

        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
        confirm(PickerTestTags.TIME_PICKER)
        assertEquals(TIME, pickedTime)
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
