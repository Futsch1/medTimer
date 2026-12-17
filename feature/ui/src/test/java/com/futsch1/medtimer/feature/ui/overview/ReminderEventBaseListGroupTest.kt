package com.futsch1.medtimer.feature.ui.overview

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.ui.list.SelectionListController
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.SystemDateTimeFormat
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.ReminderEventBase
import com.futsch1.medtimer.feature.ui.event.ReminderEventState
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.overview.actions.Button
import com.futsch1.medtimer.feature.ui.overview.model.groupOverviewEvents
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReminderEventBaseListGroupTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val nine = LocalDate.of(2026, 5, 28).atTime(9, 0).atZone(ZoneId.systemDefault()).toEpochSecond()
    private val ten = nine + 3_600

    private fun setList(
        events: List<ReminderEventBase>,
        onAction: (Button, List<ReminderEventBase>) -> Unit = { _, _ -> },
        groupByReminderTime: Boolean = true,
    ) {
        composeTestRule.setContent {
            MedTimerTheme {
                OverviewEventList(
                    groups = groupOverviewEvents(events, groupByReminderTime = groupByReminderTime),
                    selection = SelectionListController { it.stableKey },
                    onEventClick = {},
                    onEnterSelectionMode = {},
                    onAction = onAction,
                )
            }
        }
    }

    @Test
    fun `the overflow opens the action menu for the whole group`() {
        setList(listOf(pastEvent(id = 1, timestamp = nine), pastEvent(id = 2, timestamp = nine)))

        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_CONFIRM_ALL).assertCountEquals(0)
        composeTestRule.onNode(groupChild(0, OverviewTestTags.GROUP_MENU)).performClick()

        composeTestRule.onNodeWithTag(OverviewTestTags.ACTION_MENU).assertExists()
    }

    @Test
    fun `two events of the same time share one header and stack into one card`() {
        setList(
            listOf(
                TestOverviewEvent(id = 1, timestamp = nine, medicineName = "One"),
                TestOverviewEvent(id = 2, timestamp = nine, medicineName = "Two"),
                TestOverviewEvent(id = 3, timestamp = ten, medicineName = "Three"),
            ),
        )

        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_TIME, useUnmergedTree = true).assertCountEquals(1)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.EVENT_CARD).assertCountEquals(3)
        assertHeaderTime(groupIndex = 0, timestamp = nine)

        val firstHeader = bounds(OverviewTestTags.group(0))
        val first = bounds(OverviewTestTags.event(0))
        val second = bounds(OverviewTestTags.event(1))
        val third = bounds(OverviewTestTags.event(2))

        assertTrue(firstHeader.bottom <= first.top, "The header sits above the first row of its group")
        assertEquals(4.dp, second.top - first.bottom, "Rows within a group keep the compact spacing")
        assertTrue(third.top - second.bottom >= EVENT_SPACING, "The next group keeps the event spacing")
    }

    @Test
    fun `two lone events at different times show no header and keep the event spacing`() {
        setList(
            listOf(
                TestOverviewEvent(id = 1, timestamp = nine, medicineName = "One"),
                TestOverviewEvent(id = 2, timestamp = ten, medicineName = "Two"),
            ),
        )

        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_TIME, useUnmergedTree = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_MENU, useUnmergedTree = true).assertCountEquals(0)
        assertEquals(
            8.dp,
            bounds(OverviewTestTags.event(1)).top - bounds(OverviewTestTags.event(0)).bottom,
            "Lone events keep the standard spacing between groups",
        )
    }

    @Test
    fun `a group header keeps its index among all groups when a lone event comes first`() {
        setList(
            listOf(
                TestOverviewEvent(id = 1, timestamp = nine, medicineName = "One"),
                TestOverviewEvent(id = 2, timestamp = ten, medicineName = "Two"),
                TestOverviewEvent(id = 3, timestamp = ten, medicineName = "Three"),
            ),
        )

        composeTestRule.onNodeWithTag(OverviewTestTags.group(0)).assertDoesNotExist()
        assertHeaderTime(groupIndex = 1, timestamp = ten)
        assertEquals(
            bounds(OverviewTestTags.event(0)).bottom,
            bounds(OverviewTestTags.group(1)).top,
            "The header's min height supplies the inter-group space",
        )
        assertTrue(bounds(OverviewTestTags.event(1)).top - bounds(OverviewTestTags.event(0)).bottom >= EVENT_SPACING)
        assertTrue(bounds(OverviewTestTags.group(1)).bottom <= bounds(OverviewTestTags.event(1)).top)
    }

    @Test
    fun `without grouping by reminder time events of the same time show no header`() {
        setList(
            listOf(
                TestOverviewEvent(id = 1, timestamp = nine, medicineName = "One"),
                TestOverviewEvent(id = 2, timestamp = nine, medicineName = "Two"),
            ),
            groupByReminderTime = false,
        )

        composeTestRule.onAllNodesWithTag(OverviewTestTags.EVENT_CARD).assertCountEquals(2)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_TIME, useUnmergedTree = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_CONFIRM_ALL, useUnmergedTree = true)
            .assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_MENU, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `a lone event renders as one card without a header`() {
        setList(listOf(TestOverviewEvent(id = 1, timestamp = nine, medicineName = "One")))

        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_TIME, useUnmergedTree = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.GROUP_MENU, useUnmergedTree = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(OverviewTestTags.EVENT_CARD).assertCountEquals(1)
        assertEquals(8.dp, bounds(OverviewTestTags.event(0)).top, "A lone event gets the standard top spacing")
    }

    @Test
    fun `simulated events with colliding hashes render as separate rows`() {
        val first = simulatedEvent(reminderId = 1, timestamp = nine)
        val second = simulatedEvent(reminderId = 61, timestamp = nine - 31 * 60L)
        assertEquals(java.util.Objects.hash(1, nine), java.util.Objects.hash(61, nine - 31 * 60L))
        assertNotEquals(first.stableKey, second.stableKey)

        setList(listOf(first, second))

        composeTestRule.onAllNodesWithTag(OverviewTestTags.EVENT_CARD).assertCountEquals(2)
    }

    @Test
    fun `taken and skipped rows strike through the medicine name and open rows do not`() {
        setList(
            listOf(
                TestOverviewEvent(id = 1, timestamp = nine, medicineName = "One", state = ReminderEventState.TAKEN),
                TestOverviewEvent(id = 2, timestamp = nine, medicineName = "Two", state = ReminderEventState.SKIPPED),
                TestOverviewEvent(id = 3, timestamp = nine, medicineName = "Three", state = ReminderEventState.RAISED),
            ),
        )

        assertTrue(isStruckThrough("One"), "A taken row strikes its medicine name through")
        assertTrue(isStruckThrough("Two"), "A skipped row strikes its medicine name through")
        assertFalse(isStruckThrough("Three"), "An open row keeps its medicine name plain")
    }

    private fun simulatedEvent(reminderId: Int, timestamp: Long) = SimulatedReminderEvent(
        mock<PreferencesDataSource>().also {
            whenever(it.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
        },
        SimulatedReminder(
            ScheduledReminder(
                Medicine.default(),
                Reminder.default().copy(id = reminderId),
                Instant.ofEpochSecond(timestamp),
            ),
            stockBefore = 0.0,
            stockAfter = 0.0,
        ),
        ignorePreferences = false,
    )

    private fun pastEvent(id: Int, timestamp: Long): PastReminderEvent {
        val preferences: PreferencesDataSource = mock()
        val persistentData: PersistentDataDataSource = mock()
        val timeAccess: TimeAccess = mock()
        whenever(preferences.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
        whenever(persistentData.getPendingLocationSnoozes()).thenReturn(emptyList())
        whenever(timeAccess.now()).thenReturn(Instant.ofEpochSecond(timestamp + 60))
        return PastReminderEvent(
            preferences,
            persistentData,
            timeAccess,
            ReminderEvent.default().copy(
                reminderEventId = id,
                reminderId = id,
                medicineName = "Medicine $id",
                remindedTimestamp = Instant.ofEpochSecond(timestamp),
            ),
            ignorePreferences = false,
        )
    }

    private fun isStruckThrough(medicineName: String): Boolean =
        composeTestRule.onNode(
            hasText(medicineName, substring = true) and hasAnyAncestor(hasTestTag(OverviewTestTags.EVENT_TEXT)),
            useUnmergedTree = true,
        ).fetchSemanticsNode().config[SemanticsProperties.Text]
            .flatMap { it.spanStyles }
            .any { it.item.textDecoration == TextDecoration.LineThrough }

    private fun assertHeaderTime(groupIndex: Int, timestamp: Long) {
        val expected =
            SystemDateTimeFormat.time(ApplicationProvider.getApplicationContext(), Instant.ofEpochSecond(timestamp))
        composeTestRule.onNode(groupChild(groupIndex, OverviewTestTags.GROUP_TIME)).assertTextEquals(expected)
    }

    private fun groupChild(groupIndex: Int, tag: String) =
        hasTestTag(tag) and hasAnyAncestor(hasTestTag(OverviewTestTags.group(groupIndex)))

    private fun bounds(tag: String) = composeTestRule.onNodeWithTag(tag).getBoundsInRoot()
}
