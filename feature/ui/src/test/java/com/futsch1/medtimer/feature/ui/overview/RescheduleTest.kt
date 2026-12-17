package com.futsch1.medtimer.feature.ui.overview

import androidx.fragment.app.FragmentActivity
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.overview.actions.ActionsVisitor
import com.futsch1.medtimer.feature.ui.overview.actions.Button
import com.futsch1.medtimer.feature.ui.overview.actions.ReminderEventCreator
import com.futsch1.medtimer.feature.ui.overview.actions.RescheduleRequest
import com.futsch1.medtimer.feature.ui.overview.actions.Rescheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class RescheduleTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val reminderEventRepository: ReminderEventRepository = mock()
    private val reminderEventCreator: ReminderEventCreator = mock()
    private val preferencesDataSource: PreferencesDataSource = mock()
    private val persistentDataDataSource: PersistentDataDataSource = mock()
    private val timeAccess: TimeAccess = mock()
    private val commandBus: ReminderCommandBus = mock()

    private val remindedAt = LocalDateTime.of(2026, 3, 10, 8, 15).atZone(ZoneId.systemDefault()).toInstant()
    private val reminderEvent = ReminderEvent.default().copy(
        reminderEventId = 42,
        reminderId = 1,
        status = ReminderEvent.ReminderStatus.RAISED,
        remindedTimestamp = remindedAt,
    )

    private lateinit var viewModel: RescheduleViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        whenever(preferencesDataSource.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
        whenever(persistentDataDataSource.getPendingLocationSnoozes()).thenReturn(emptyList())
        whenever(timeAccess.now()).thenReturn(remindedAt.plusSeconds(60))
        val rescheduler = Rescheduler(
            reminderEventRepository,
            reminderEventCreator,
            preferencesDataSource,
            commandBus,
            CoroutineScope(testDispatcher)
        )
        viewModel = RescheduleViewModel(rescheduler)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun pastReminderEvent(event: ReminderEvent = reminderEvent) =
        PastReminderEvent(preferencesDataSource, persistentDataDataSource, timeAccess, event, false)

    private fun simulatedReminderEvent(scheduledReminder: ScheduledReminder) = SimulatedReminderEvent(
        preferencesDataSource,
        SimulatedReminder(scheduledReminder, 0.0, 0.0),
        false,
    )

    @Test
    fun theRescheduleActionRequestsATimeStartingAtTheRemindedTime() {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val actionsVisitor = ActionsVisitor(
            reminderEventRepository,
            mock<MedicineRepository>(),
            mock<ReminderRepository>(),
            activity,
            reminderEventCreator,
            commandBus,
            mock<VariableAmountHandler>(),
            CoroutineScope(testDispatcher),
        )
        actionsVisitor.onRescheduleRequested = viewModel::request

        actionsVisitor.startVisit(Button.RESCHEDULE).use {
            actionsVisitor.visit(pastReminderEvent())
        }
        shadowOf(activity.mainLooper).idle()

        val request = assertNotNull(viewModel.request.value)
        assertEquals(LocalTime.of(8, 15), request.initialTime)
        assertEquals(listOf(reminderEvent), request.pastReminderEvents.map { it.reminderEvent })
        verifyBlocking(reminderEventRepository, never()) { upsertMany(any()) }
    }

    @Test
    fun `reschedule action includes both upcoming and past reminders`() {
        val activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        val scheduledReminder = ScheduledReminder(
            Medicine.default(),
            Reminder.default(),
            remindedAt.plusSeconds(900),
        )
        val actionsVisitor = ActionsVisitor(
            reminderEventRepository,
            mock<MedicineRepository>(),
            mock<ReminderRepository>(),
            activity,
            reminderEventCreator,
            commandBus,
            mock<VariableAmountHandler>(),
            CoroutineScope(testDispatcher),
        )
        actionsVisitor.onRescheduleRequested = viewModel::request
        val laterReminderEvent = reminderEvent.copy(
            remindedTimestamp = remindedAt.plusSeconds(24 * 60 * 60 + 30 * 60L),
        )
        val pastReminder = pastReminderEvent(laterReminderEvent)

        actionsVisitor.startVisit(Button.RESCHEDULE).use {
            actionsVisitor.visit(pastReminderEvent(reminderEvent.copy(reminderType = ReminderType.OUT_OF_STOCK)))
            actionsVisitor.visit(simulatedReminderEvent(scheduledReminder))
            actionsVisitor.visit(pastReminder)
        }
        shadowOf(activity.mainLooper).idle()

        val request = assertNotNull(viewModel.request.value)
        assertEquals(listOf(scheduledReminder), request.scheduledReminders)
        assertEquals(listOf(laterReminderEvent), request.pastReminderEvents.map { it.reminderEvent })
        assertEquals(LocalTime.of(8, 30), request.initialTime)

        val newReminderTime = LocalDateTime.of(2026, 3, 10, 10, 15).atZone(ZoneId.systemDefault()).toInstant()
        val expectedScheduled = reminderEvent.copy(reminderEventId = 43, remindedTimestamp = newReminderTime)
        val expectedPast = laterReminderEvent.copy(remindedTimestamp = newReminderTime)
        runBlocking {
            whenever(reminderEventCreator.resolvePending(scheduledReminder, newReminderTime.epochSecond))
                .thenReturn(expectedScheduled)
            whenever(reminderEventRepository.upsertMany(any())).thenReturn(listOf(expectedScheduled, expectedPast))
        }

        viewModel.confirm(LocalTime.of(10, 15))

        val captor = argumentCaptor<List<ReminderEvent>>()
        verifyBlocking(reminderEventRepository) { upsertMany(captor.capture()) }
        assertEquals(listOf(expectedScheduled, expectedPast), captor.firstValue)
    }

    @Test
    fun confirmingMovesTheEventToThePickedTimeOnTheSameDay() {
        val expected = LocalDateTime.of(2026, 3, 10, 21, 40).atZone(ZoneId.systemDefault()).toInstant()
        val rescheduled = reminderEvent.copy(remindedTimestamp = expected)
        runBlocking { whenever(reminderEventRepository.upsertMany(any())).thenReturn(listOf(rescheduled)) }
        viewModel.request(RescheduleRequest(emptyList(), listOf(pastReminderEvent()), remindedAt))

        viewModel.confirm(LocalTime.of(21, 40))

        val captor = argumentCaptor<List<ReminderEvent>>()
        verifyBlocking(reminderEventRepository) { upsertMany(captor.capture()) }
        assertEquals(listOf(rescheduled), captor.firstValue)
        verifyBlocking(commandBus) { scheduleNextNotification() }
        assertNull(viewModel.request.value)
    }

    @Test
    fun cancellingLeavesTheEventAlone() {
        viewModel.request(RescheduleRequest(emptyList(), listOf(pastReminderEvent()), remindedAt))

        viewModel.cancel()

        verifyBlocking(reminderEventRepository, never()) { upsertMany(any()) }
        assertNull(viewModel.request.value)
    }
}
