package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.Instant
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MultipleActionsTest {

    private val preferencesDataSource: PreferencesDataSource = mock<PreferencesDataSource>().also {
        whenever(it.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
    }
    private val persistentDataDataSource: PersistentDataDataSource = mock<PersistentDataDataSource>().also {
        whenever(it.getPendingLocationSnoozes()).thenReturn(emptyList())
    }
    private val timeAccess: TimeAccess = mock<TimeAccess>().also {
        whenever(it.now()).thenReturn(Instant.ofEpochSecond(36_060))
    }

    @Test
    fun `should offer each action supported by at least one selected event`() {
        val actions = MultipleActions(
            listOf(
                event(1, cannotBeSkipped = false),
                event(2, cannotBeSkipped = true),
            )
        )

        assertTrue(Button.SKIPPED in actions.visibleButtons)
    }

    @Test
    fun `should map acknowledgement to taken for a mixed stock and dose selection`() {
        val actions = MultipleActions(
            listOf(
                event(1, type = ReminderType.OUT_OF_STOCK),
                event(2),
            )
        )

        assertTrue(Button.TAKEN in actions.visibleButtons)
        assertFalse(Button.ACKNOWLEDGED in actions.visibleButtons)
    }

    @Test
    fun `should keep re-raise and reschedule available for different selected events`() {
        val actions = MultipleActions(
            listOf(
                event(1, status = ReminderEvent.ReminderStatus.TAKEN),
                event(2),
            )
        )

        assertTrue(Button.RERAISE in actions.visibleButtons)
        assertTrue(Button.RESCHEDULE in actions.visibleButtons)
    }

    private fun event(
        id: Int,
        status: ReminderEvent.ReminderStatus = ReminderEvent.ReminderStatus.RAISED,
        type: ReminderType = ReminderType.TIME_BASED,
        cannotBeSkipped: Boolean = false,
    ) = PastReminderEvent(
        preferencesDataSource,
        persistentDataDataSource,
        timeAccess,
        ReminderEvent.default().copy(
            reminderEventId = id,
            reminderId = id,
            status = status,
            reminderType = type,
            remindedTimestamp = Instant.ofEpochSecond(36_000),
            cannotBeSkipped = cannotBeSkipped,
        ),
        false,
    )
}
