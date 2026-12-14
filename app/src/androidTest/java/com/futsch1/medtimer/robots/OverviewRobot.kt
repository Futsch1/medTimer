package com.futsch1.medtimer.robots

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.pressBack
import com.futsch1.medtimer.core.domain.model.OverviewFilter
import com.futsch1.medtimer.core.ui.ScreenTestTags
import com.futsch1.medtimer.feature.ui.overview.OverviewTestTags
import java.time.LocalDate
import kotlin.test.assertTrue
import com.futsch1.medtimer.core.ui.R as CoreUiR

/** The Overview screen: its event list, day strip, filter chips, selection bar and action menu. */
class OverviewRobot(private val ui: ComposeUi) {

    private val screen get() = ui.scope(ScreenTestTags.OVERVIEW)
    private val list get() = screen.scope(OverviewTestTags.EVENT_LIST)
    private val selectionBar get() = screen.scope(OverviewTestTags.SELECTION_BAR)

    /** The arc menu renders in its own popup window, so it anchors on itself, not on the screen. */
    private val actionMenu get() = ui.scope(OverviewTestTags.ACTION_MENU)

    fun eventCount(): Int = list.count(EVENT_CARD)

    /** Waits for the list to settle on [expected] rather than sampling it once. */
    fun assertEventCount(expected: Int) {
        list.await { eventCount() == expected }
    }

    fun assertEventCountAtLeast(expected: Int) {
        list.await(LONG_TIMEOUT) { eventCount() >= expected }
    }

    /**
     * Counts the composed headers of groups with two or more events, like [eventCount] counts the
     * composed events. A one-event group has no header.
     */
    fun groupCount(): Int = list.count(GROUP_TIME)

    fun assertGroupCount(expected: Int) {
        list.await { groupCount() == expected }
    }

    /** Opens the group at [index]'s overflow and confirms all its events. */
    fun confirmAll(index: Int) {
        list.scope(OverviewTestTags.group(index)).click(GROUP_MENU)
        clickAction(CoreUiR.string.taken)
    }

    fun assertGroupTimeContains(index: Int, substring: String) {
        val group = list.scope(OverviewTestTags.group(index))
        var times = emptyList<String>()
        val found = runCatching {
            group.await {
                times = group.textsUnder(GROUP_TIME)
                times.any { it.contains(substring) }
            }
        }.isSuccess
        assertTrue(found, "Group $index has no time containing '$substring': $times")
    }

    fun clickEventState(index: Int) {
        scrollToEvent(index)
        stateButtonAtEvent(index).performClick()
    }

    fun clickEvent(index: Int) {
        scrollToEvent(index)
        eventCardAtEvent(index).performClick()
    }

    fun clickEventContaining(substring: String) {
        list.scrollUntilText(EVENT_CARD, EVENT_TEXT, substring)
        val index = currentIndexOf(substring)
        assertTrue(index != null, "No Overview event contains '$substring': ${eventTexts()}")
        list.nodeAt(EVENT_CARD, index).performClick()
    }

    fun clickEventStateContaining(substring: String) {
        list.scrollUntilText(EVENT_CARD, EVENT_TEXT, substring)
        val index = currentIndexOf(substring)
        assertTrue(index != null, "No Overview event contains '$substring': ${eventTexts()}")
        stateButton(index).performClick()
    }

    fun longClickEvent(index: Int) {
        scrollToEvent(index)
        eventCardAtEvent(index).performTouchInput { longClick() }
    }

    fun assertEventState(index: Int, @StringRes stateRes: Int) {
        scrollToEvent(index)

        val expected = ui.getString(stateRes)
        list.await { stateDescription(stateButtonAtEvent(index)) == expected }
        stateButtonAtEvent(index).assertContentDescriptionEquals(expected)
    }

    fun assertEventTextContains(index: Int, substring: String) {
        list.settle()
        scrollToEvent(index)
        list.await { eventTextsAtEvent(index).firstOrNull()?.contains(substring) == true }
    }

    fun assertEventContains(substring: String) {
        list.await { allEventTexts().any { it.contains(substring) } }
    }

    fun assertEventAtTime(eventText: String, time: String) {
        list.scrollToIndex(0)
        var visibleTexts = emptyList<String>()
        val found = runCatching {
            list.await(LONG_TIMEOUT) {
                visibleTexts = eventTexts()
                visibleTexts.any { it.contains(eventText) && it.contains(time) }
            }
        }.isSuccess
        assertTrue(found, "No Overview event contains '$eventText' at '$time': $visibleTexts")
    }

    /** Unlike [assertEventContains], does not scroll the list: the event has to be in view where the list stands. */
    fun assertEventInView(substring: String) = list.assertDisplayed(hasText(substring, substring = true))

    fun assertNoEventContains(substring: String) {
        list.self().assertExists()
        list.waitForIdle()
        val texts = allEventTexts()
        assertTrue(texts.none { it.contains(substring) }, "An Overview event contains '$substring': $texts")
    }

    fun take(substring: String) = actOnEventContaining(substring, CoreUiR.string.taken)

    fun skip(substring: String) = actOnEventContaining(substring, CoreUiR.string.skipped)

    /** Acts on the arc menu opened by an event's state button. */
    fun clickAction(@StringRes labelRes: Int) {
        actionMenu.click(hasText(ui.getString(labelRes)))
        awaitActionMenuGone()
    }

    /** Dismisses the arc action menu without choosing anything. */
    fun closeActionMenu() {
        pressBack()
        awaitActionMenuGone()
    }

    private fun awaitActionMenuGone() = actionMenu.awaitGone()

    fun assertActionDisplayed(@StringRes labelRes: Int) =
        actionMenu.assertDisplayed(hasText(ui.getString(labelRes)))

    fun assertActionAbsent(@StringRes labelRes: Int) =
        actionMenu.assertAbsent(hasText(ui.getString(labelRes)))

    fun assertActionAbsentForEventContaining(substring: String, @StringRes labelRes: Int) {
        list.scrollUntilText(EVENT_CARD, EVENT_TEXT, substring)
        val index = currentIndexOf(substring)
        assertTrue(index != null, "No Overview event contains '$substring': ${eventTexts()}")
        stateButton(index).performClick()
        assertActionAbsent(labelRes)
        closeActionMenu()
    }

    /** The warning cards above the event list, found by their title. */
    fun assertWarningShown(@StringRes titleRes: Int) = screen.assertDisplayed(hasText(ui.getString(titleRes)))

    fun isWarningShown(@StringRes titleRes: Int) = screen.exists(hasText(ui.getString(titleRes)))

    fun assertWarningGone(@StringRes titleRes: Int) = screen.await { !isWarningShown(titleRes) }

    fun clickWarningButton(@StringRes titleRes: Int, @StringRes labelRes: Int) =
        warning(titleRes).click(hasText(ui.getString(labelRes)))

    private fun warning(@StringRes titleRes: Int) = screen.scope(
        when (titleRes) {
            CoreUiR.string.battery_optimization_warning_title -> OverviewTestTags.BATTERY_WARNING
            CoreUiR.string.exact_reminders_warning_title -> OverviewTestTags.EXACT_REMINDERS_WARNING
            else -> error("Unknown Overview warning title resource: $titleRes")
        }
    )

    fun logManualDose() = screen.click(hasTestTag(OverviewTestTags.LOG_MANUAL_DOSE))

    fun previousWeek() = screen.click(description(CoreUiR.string.previous_week))

    fun nextWeek() = screen.click(description(CoreUiR.string.next_week))

    /** The Overview filter chips carry descriptions too, so the selection actions scope to the bar. */
    fun clickSelectionAction(@StringRes textRes: Int) = selectionBar.click(description(textRes))

    fun assertSelectionCount(count: Int) {
        screen.await { screen.textsUnder(SELECTION_BAR).any { it.contains(count.toString()) } }
    }

    fun toggleFilter(filter: OverviewFilter) = screen.click(hasTestTag(OverviewTestTags.filter(filter)))

    fun assertFilterOff(filter: OverviewFilter) {
        screen.node(hasTestTag(OverviewTestTags.filter(filter))).assertIsOff()
    }

    fun assertDaySelected(date: LocalDate) {
        screen.node(hasTestTag(OverviewTestTags.day(date))).assertIsSelected()
    }

    /**
     * Selects [date] wherever it sits relative to the week on screen:
     * which days the strip shows depend on the first day of the week and on what today happens to be,
     * so a neighboring day is not reliably in view.
     */
    fun selectDay(date: LocalDate) {
        val day = hasTestTag(OverviewTestTags.day(date))
        val page = if (date > LocalDate.now()) ::nextWeek else ::previousWeek
        var pagesLeft = PAGES_SEARCHED
        // Paging settles the strip, so a plain existence check after it is enough.
        while (!screen.exists(day) && pagesLeft-- > 0) {
            page()
        }
        screen.click(day)
    }

    /** Scrolls the requested lazy-list item into composition. */
    private fun scrollToEvent(index: Int) {
        check(list.scrollToIndex(index)) { "Could not scroll Overview event list to index $index" }
        eventScope(index).awaitExists(EVENT_STATE_BUTTON)
    }

    private fun actOnEventContaining(substring: String, @StringRes actionRes: Int) {
        list.scrollUntilText(EVENT_CARD, EVENT_TEXT, substring)

        val index = eventTexts().indexOfFirst { it.contains(substring) }
        assertTrue(index >= 0, "No Overview event contains '$substring': ${eventTexts()}")
        stateButton(index).performClick()
        clickAction(actionRes)

        val expected = ui.getString(actionRes)
        list.await { currentIndexOf(substring)?.let { stateDescription(it) } == expected }
        val settledIndex = currentIndexOf(substring)
        assertTrue(settledIndex != null, "No Overview event contains '$substring' after acting on it: ${eventTexts()}")
        stateButton(settledIndex).assertContentDescriptionEquals(expected)
    }

    private fun currentIndexOf(substring: String): Int? =
        eventTexts().indexOfFirst { it.contains(substring) }.takeIf { it >= 0 }

    private fun eventScope(index: Int) = list.scope(OverviewTestTags.event(index))

    private fun stateButtonAtEvent(index: Int) = eventScope(index).node(EVENT_STATE_BUTTON)

    private fun eventCardAtEvent(index: Int) = eventScope(index).node(EVENT_CARD)

    /** Indices are visual, matching the event texts; the semantics tree is not necessarily in that order. */
    private fun stateButton(index: Int) = list.nodeAt(EVENT_STATE_BUTTON, index)

    private fun stateDescription(node: SemanticsNodeInteraction): String? =
        runCatching {
            node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
                ?.firstOrNull()
        }.getOrNull()

    private fun stateDescription(index: Int): String? = stateDescription(stateButton(index))

    private fun eventTexts(): List<String> = list.textsUnder(EVENT_TEXT)

    private fun eventTextsAtEvent(index: Int): List<String> = eventScope(index).textsUnder(EVENT_TEXT)

    private fun allEventTexts(): List<String> = list.allTexts(EVENT_CARD, EVENT_TEXT)

    private fun description(@StringRes textRes: Int) = hasContentDescription(ui.getString(textRes))

    private companion object {
        val EVENT_CARD = hasTestTag(OverviewTestTags.EVENT_CARD)
        val EVENT_STATE_BUTTON = hasTestTag(OverviewTestTags.EVENT_STATE_BUTTON)
        val EVENT_TEXT = hasTestTag(OverviewTestTags.EVENT_TEXT)
        val GROUP_TIME = hasTestTag(OverviewTestTags.GROUP_TIME)
        val GROUP_MENU = hasTestTag(OverviewTestTags.GROUP_MENU)
        val SELECTION_BAR = hasTestTag(OverviewTestTags.SELECTION_BAR)
        const val LONG_TIMEOUT = 20_000L

        /** A day the tests reach for is at most one week away, so one page in either direction covers it. */
        const val PAGES_SEARCHED = 1
    }
}
