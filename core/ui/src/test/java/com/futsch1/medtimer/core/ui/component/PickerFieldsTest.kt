package com.futsch1.medtimer.core.ui.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.window.core.layout.WindowSizeClass.Companion.BREAKPOINTS_V2
import androidx.window.core.layout.computeWindowSizeClass
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.SystemDateTimeFormat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-rUS")
class PickerFieldsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clipboardManager = context.getSystemService(ClipboardManager::class.java)
    private val textToolbar = FakeTextToolbar()

    private var time by mutableStateOf(TIME)
    private var date by mutableStateOf(DATE)
    private var pickedTime: LocalTime? = null
    private var pickedDate: LocalDate? = null
    private var pickedDateTime: LocalDateTime? = null

    @Before
    fun setUp() {
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
    }

    private fun show(adaptiveInfo: WindowAdaptiveInfo, content: @Composable (WindowAdaptiveInfo) -> Unit) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalTextToolbar provides textToolbar) {
                MedTimerTheme { content(adaptiveInfo) }
            }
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

    @Composable
    private fun DateTimeField(adaptiveInfo: WindowAdaptiveInfo) {
        DateTimePickerField(LocalDateTime.of(DATE, TIME), { pickedDateTime = it }, "Start", "start", Modifier.testTag(FIELD), windowAdaptiveInfo = adaptiveInfo)
    }

    private fun clickField() = composeTestRule.onNodeWithTag(FIELD).performClick()

    private fun longClickField() {
        composeTestRule.onNodeWithTag(FIELD).performTouchInput { longClick() }
        composeTestRule.waitForIdle()
    }

    private fun runMenuAction(action: (() -> Unit)?) {
        assertNotNull(action)
        composeTestRule.runOnIdle { action() }
        composeTestRule.waitForIdle()
    }

    private fun putOnClipboard(text: String) = clipboardManager.setPrimaryClip(ClipData.newPlainText("test", text))

    private fun clipboardText(): String? = clipboardManager.primaryClip?.getItemAt(0)?.text?.toString()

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
    fun `a long press offers copy but no paste while the clipboard is empty`() {
        show(COMPACT) { TimeField(it) }

        longClickField()

        assertEquals(TextToolbarStatus.Shown, textToolbar.status)
        assertNotNull(textToolbar.onCopy)
        assertNull(textToolbar.onPaste)
        assertFalse(pickerShown(PickerTestTags.TIME_PICKER))
    }

    @Test
    fun `a long press offers paste while the clipboard holds text`() {
        putOnClipboard("Vitamin X")
        show(COMPACT) { TimeField(it) }

        longClickField()

        assertNotNull(textToolbar.onCopy)
        assertNotNull(textToolbar.onPaste)
    }

    @Test
    fun `copy puts the shown time on the clipboard, confirms it and hides the menu`() {
        show(COMPACT) { TimeField(it) }

        longClickField()
        runMenuAction(textToolbar.onCopy)

        val copied = clipboardText()
        assertNotNull(copied)
        assertEquals(TIME, SystemDateTimeFormat.parseLocalTime(context, copied))
        assertEquals(context.getString(R.string.copied), ShadowToast.getTextOfLatestToast())
        assertEquals(TextToolbarStatus.Hidden, textToolbar.status)
    }

    @Test
    fun `copy puts the shown date on the clipboard`() {
        show(COMPACT) { DateField(it) }

        longClickField()
        runMenuAction(textToolbar.onCopy)

        val copied = clipboardText()
        assertNotNull(copied)
        assertEquals(DATE, SystemDateTimeFormat.parseLocalDate(context, copied))
    }

    @Test
    fun `pasting a time changes the time`() {
        putOnClipboard("20:30")
        show(COMPACT) { TimeField(it) }

        longClickField()
        runMenuAction(textToolbar.onPaste)

        assertEquals(LocalTime.of(20, 30), pickedTime)
        assertEquals(TextToolbarStatus.Hidden, textToolbar.status)
    }

    @Test
    fun `pasting a date changes the date`() {
        putOnClipboard("1/9/2026")
        show(COMPACT) { DateField(it) }

        longClickField()
        runMenuAction(textToolbar.onPaste)

        assertEquals(LocalDate.of(2026, 1, 9), pickedDate)
    }

    @Test
    fun `pasting text without a time keeps the time and says so`() {
        putOnClipboard("Vitamin X")
        show(COMPACT) { TimeField(it) }

        longClickField()
        runMenuAction(textToolbar.onPaste)

        assertNull(pickedTime)
        assertEquals(context.getString(R.string.paste_no_time), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `pasting a time into a date field keeps the date and says so`() {
        putOnClipboard("20:30")
        show(COMPACT) { DateField(it) }

        longClickField()
        runMenuAction(textToolbar.onPaste)

        assertNull(pickedDate)
        assertEquals(context.getString(R.string.paste_no_date), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a pasted time can be copied back`() {
        putOnClipboard("20:30")
        show(COMPACT) { TimeField(it) }
        longClickField()
        runMenuAction(textToolbar.onPaste)

        longClickField()
        runMenuAction(textToolbar.onCopy)

        assertEquals(LocalTime.of(20, 30), SystemDateTimeFormat.parseLocalTime(context, clipboardText()!!))
    }

    @Test
    fun `a tap on the field hides the menu and opens the picker`() {
        show(COMPACT) { TimeField(it) }
        longClickField()

        clickField()

        assertEquals(TextToolbarStatus.Hidden, textToolbar.status)
        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
    }

    @Test
    fun `the menu shows on the line of the value, centered on the field`() {
        show(COMPACT) { TimeField(it) }

        composeTestRule.onNodeWithTag(FIELD).performTouchInput { longClick(Offset(width * 0.25f, centerY)) }
        composeTestRule.waitForIdle()

        val field = boundsOf(FIELD)
        val rect = textToolbar.rect!!
        assertEquals(field.center.x, rect.center.x, absoluteTolerance = 1f)
        assertTrue(rect.top > field.top && rect.bottom < field.bottom)
        assertTrue(rect.height < field.height / 2)
    }

    @Composable
    private fun TwoTimeFields() {
        Column {
            TimePickerField(TIME, {}, "Time A", Modifier.testTag(FIELD_A), windowAdaptiveInfo = COMPACT)
            TimePickerField(OTHER_TIME, {}, "Time B", Modifier.testTag(FIELD_B), windowAdaptiveInfo = COMPACT)
        }
    }

    private fun longClick(tag: String) {
        composeTestRule.onNodeWithTag(tag).performTouchInput { longClick() }
        composeTestRule.waitForIdle()
    }

    private fun boundsOf(tag: String) = composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    @Test
    fun `a long press on another field moves the menu to that field and copies its time`() {
        show(COMPACT) { TwoTimeFields() }

        longClick(FIELD_A)
        assertTrue(boundsOf(FIELD_A).contains(textToolbar.rect!!.center))
        longClick(FIELD_B)

        assertTrue(boundsOf(FIELD_B).contains(textToolbar.rect!!.center))
        assertEquals(1, textToolbar.hideCount)
        runMenuAction(textToolbar.onCopy)
        assertEquals(OTHER_TIME, SystemDateTimeFormat.parseLocalTime(context, clipboardText()!!))
    }

    @Test
    fun `a tap on another field hides the menu`() {
        show(COMPACT) { TwoTimeFields() }

        longClick(FIELD_A)
        composeTestRule.onNodeWithTag(FIELD_B).performClick()
        composeTestRule.waitForIdle()

        assertEquals(TextToolbarStatus.Hidden, textToolbar.status)
        assertTrue(pickerShown(PickerTestTags.TIME_PICKER))
    }

    private class FakeTextToolbar : TextToolbar {
        var onCopy: (() -> Unit)? = null
        var onPaste: (() -> Unit)? = null
        var rect: Rect? = null
        override var status = TextToolbarStatus.Hidden
            private set

        override fun showMenu(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?,
        ) {
            onCopy = onCopyRequested
            onPaste = onPasteRequested
            this.rect = rect
            status = TextToolbarStatus.Shown
        }

        var hideCount = 0

        override fun hide() {
            hideCount++
            status = TextToolbarStatus.Hidden
        }
    }

    private companion object {
        const val FIELD = "field"
        const val FIELD_A = "field_a"
        const val FIELD_B = "field_b"
        val OTHER_TIME: LocalTime = LocalTime.of(20, 30)
        val TIME: LocalTime = LocalTime.of(8, 5)
        val DATE: LocalDate = LocalDate.of(2026, 1, 8)
        val COMPACT = adaptiveInfo(widthDp = 411f, heightDp = 891f)
        val EXPANDED = adaptiveInfo(widthDp = 800f, heightDp = 1280f)

        fun adaptiveInfo(widthDp: Float, heightDp: Float) =
            WindowAdaptiveInfo(BREAKPOINTS_V2.computeWindowSizeClass(widthDp = widthDp, heightDp = heightDp), Posture())
    }
}
