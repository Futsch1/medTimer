package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.fragment.app.FragmentActivity
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.overview.VariableAmountHandler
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
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Coverage for Taken at in the visitor: a visit hands all visited events, in screen order, to one request for the
 * picker, and one picked time applies to every one of them. Doses that ask for the dosage go to the amount dialog
 * with that time, in visit order. [com.futsch1.medtimer.feature.ui.overview.TakenTimeViewModelTest] covers the picker.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalCoroutinesApi::class)
class ActionsVisitorTakenAtTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val reminderEventCreator: ReminderEventCreator = mock()
    private val preferencesDataSource: PreferencesDataSource = mock()
    private val persistentDataDataSource: PersistentDataDataSource = mock()
    private val timeAccess: TimeAccess = mock()
    private val commandBus: ReminderCommandBus = mock()
    private val variableAmountHandler: VariableAmountHandler = mock()

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 10, 19)

    private val requests = mutableListOf<TakenTimeRequest>()

    private lateinit var activity: FragmentActivity
    private lateinit var actionsVisitor: ActionsVisitor

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        activity = Robolectric.buildActivity(FragmentActivity::class.java).setup().get()
        whenever(persistentDataDataSource.getPendingLocationSnoozes()).thenReturn(emptyList())
        whenever(timeAccess.now()).thenReturn(at(today, 9, 0))
        whenever(timeAccess.systemZone()).thenReturn(zone)
        whenever(preferencesDataSource.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))

        actionsVisitor = ActionsVisitor(
            mock(),
            mock(),
            mock(),
            activity,
            reminderEventCreator,
            commandBus,
            variableAmountHandler,
            CoroutineScope(testDispatcher)
        )
        actionsVisitor.onTakenTimeRequested = { requests.add(it) }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun aVisitRequestsOnePickedTimeForAllEventsInVisitOrder() {
        val first = pastEvent(1, at(today, 8, 0))
        val scheduledReminder = ScheduledReminder(Medicine.default(), Reminder.default(), at(today, 8, 30))
        val second = pastEvent(2, at(today, 8, 0))
        val simulatedReminderEvent = simulatedReminderEvent(scheduledReminder)

        visitTakenAt(first, simulatedReminderEvent, second)

        val request = requests.single()
        assertEquals(
            listOf(VisitedEvent.Past(first), VisitedEvent.Scheduled(simulatedReminderEvent), VisitedEvent.Past(second)),
            request.events
        )
    }

    @Test
    fun aVisitMarksNothingBeforeATimeIsPicked() {
        visitTakenAt(pastEvent(1, at(today, 8, 0)))

        verifyBlocking(commandBus, never()) { markReminderEvents(any(), any(), anyOrNull()) }
        verifyBlocking(variableAmountHandler, never()) { takeWithAmounts(any(), any(), any()) }
    }

    @Test
    fun onePickedTimeMarksEveryVisitedEventTaken() {
        val scheduledReminder = ScheduledReminder(Medicine.default(), Reminder.default(), at(today, 8, 30))
        stubCreatedEvent(scheduledReminder, reminderEventId = 3)

        visitTakenAt(pastEvent(1, at(today, 8, 0)), pastEvent(2, at(today, 8, 0)), scheduledReminder)
        takeAt(at(today, 8, 15))

        val ids = argumentCaptor<List<Int>>()
        verifyBlocking(commandBus) {
            markReminderEvents(
                ids.capture(),
                eq(ReminderEvent.ReminderStatus.TAKEN),
                eq(at(today, 8, 15))
            )
        }
        assertEquals(setOf(1, 2, 3), ids.firstValue.toSet())
    }

    @Test
    fun anUpcomingDoseAskingForTheDosageGetsItsRowOnlyOnOk() {
        val scheduledReminder = askingScheduledReminder("Vitamin X 500 mg", at(today, 8, 30))
        stubCreatedEvent(scheduledReminder, reminderEventId = 3)

        visitTakenAt(scheduledReminder)
        takeAt(at(today, 8, 15))

        val request = amountRequests(at(today, 8, 15)).single()
        assertEquals("Vitamin X 500 mg", request.medicineName)
        assertEquals("2", request.initialAmount)
        verifyBlocking(reminderEventCreator, never()) { getOrCreateReminderEvent(any(), any()) }

        // The handler calls this only after OK on the amount dialog.
        assertEquals(3, runBlocking { request.reminderEventId() })
        verifyBlocking(reminderEventCreator) {
            getOrCreateReminderEvent(
                scheduledReminder,
                scheduledReminder.timestamp.epochSecond
            )
        }
        verifyBlocking(commandBus, never()) { markReminderEvents(any(), any(), anyOrNull()) }
    }

    @Test
    fun anUpcomingDoseAskingForTheDosageStaysUntouchedWhenTheAmountIsCancelled() {
        visitTakenAt(askingScheduledReminder("Vitamin X 500 mg", at(today, 8, 30)))
        // The mocked handler stands for a cancelled dialog: it never asks for the row.
        takeAt(at(today, 8, 15))

        verifyBlocking(variableAmountHandler) { takeWithAmounts(any(), any(), any()) }
        verifyBlocking(reminderEventCreator, never()) { getOrCreateReminderEvent(any(), any()) }
        verifyBlocking(commandBus, never()) { markReminderEvents(any(), any(), anyOrNull()) }
    }

    @Test
    fun aRaisedRowAskingForTheDosageGoesToTheAmountDialog() {
        visitTakenAt(pastEvent(1, at(today, 8, 0), askForAmount = true))
        takeAt(at(today, 8, 30))

        val request = amountRequests(at(today, 8, 30)).single()
        assertEquals(1, runBlocking { request.reminderEventId() })
        verifyBlocking(commandBus, never()) { markReminderEvents(any(), any(), anyOrNull()) }
    }

    @Test
    fun aSkippedRowAskingForTheDosageGoesToTheAmountDialog() {
        visitTakenAt(pastEvent(1, at(today, 8, 0), askForAmount = true, status = ReminderEvent.ReminderStatus.SKIPPED))
        takeAt(at(today, 8, 30))

        val request = amountRequests(at(today, 8, 30)).single()
        assertEquals(1, runBlocking { request.reminderEventId() })
        verifyBlocking(commandBus, never()) { markReminderEvents(any(), any(), anyOrNull()) }
    }

    @Test
    fun aMixedSelectionMarksThePlainDosesOnceAndAsksForTheOther() {
        visitTakenAt(
            pastEvent(1, at(today, 8, 0)),
            pastEvent(2, at(today, 8, 0)),
            pastEvent(3, at(today, 8, 0), askForAmount = true),
        )
        takeAt(at(today, 8, 15))

        verifyBlocking(commandBus) {
            markReminderEvents(
                listOf(1, 2),
                ReminderEvent.ReminderStatus.TAKEN,
                at(today, 8, 15)
            )
        }
        assertEquals(listOf(3), amountRequests(at(today, 8, 15)).map { runBlocking { it.reminderEventId() } })
    }

    @Test
    fun amountDialogsFollowTheVisitOrder() {
        visitTakenAt(
            pastEvent(1, at(today, 8, 0), askForAmount = true, medicineName = "Medicine A"),
            askingScheduledReminder("Medicine B", at(today, 8, 0)),
            pastEvent(2, at(today, 8, 0), askForAmount = true, medicineName = "Medicine C"),
        )
        takeAt(at(today, 8, 15))

        assertEquals(
            listOf("Medicine A", "Medicine B", "Medicine C"),
            amountRequests(at(today, 8, 15)).map { it.medicineName })
    }

    @Test
    fun anEmptyVisitRequestsNoPicker() {
        actionsVisitor.startVisit(Button.TAKEN_AT).use { }
        idle()

        assertTrue(requests.isEmpty())
    }

    private fun visitTakenAt(vararg events: Any) {
        actionsVisitor.startVisit(Button.TAKEN_AT).use {
            for (event in events) {
                when (event) {
                    is PastReminderEvent -> actionsVisitor.visit(event)
                    is ScheduledReminder -> actionsVisitor.visit(simulatedReminderEvent(event))
                    is SimulatedReminderEvent -> actionsVisitor.visit(event)
                    else -> error("not a visitable event: $event")
                }
            }
        }
        idle()
    }

    private fun takeAt(takenTime: Instant) {
        actionsVisitor.takeAt(requests.single(), takenTime)
        idle()
    }

    private fun amountRequests(takenTime: Instant): List<VariableAmountHandler.AmountRequest> {
        val captor = argumentCaptor<List<VariableAmountHandler.AmountRequest>>()
        verifyBlocking(variableAmountHandler) { takeWithAmounts(eq(activity), captor.capture(), eq(takenTime)) }
        return captor.firstValue
    }

    private fun askingScheduledReminder(medicineName: String, timestamp: Instant) = ScheduledReminder(
        Medicine.default().copy(name = medicineName),
        Reminder.default().copy(amount = "2", variableAmount = true),
        timestamp
    )

    private fun simulatedReminderEvent(scheduledReminder: ScheduledReminder) = SimulatedReminderEvent(
        preferencesDataSource,
        SimulatedReminder(scheduledReminder, 0.0, 0.0),
        false,
    )

    private fun idle() = shadowOf(activity.mainLooper).idle()

    private fun at(date: LocalDate, hour: Int, minute: Int): Instant =
        date.atTime(hour, minute).atZone(zone).toInstant()

    private fun stubCreatedEvent(scheduledReminder: ScheduledReminder, reminderEventId: Int) {
        reminderEventCreator.stub {
            on { getOrCreateReminderEvent(scheduledReminder, scheduledReminder.timestamp.epochSecond) }
                .thenReturn(ReminderEvent.default().copy(reminderEventId = reminderEventId))
        }
    }

    private fun pastEvent(
        id: Int,
        remindedTimestamp: Instant,
        askForAmount: Boolean = false,
        status: ReminderEvent.ReminderStatus = ReminderEvent.ReminderStatus.RAISED,
        medicineName: String = "",
    ) = PastReminderEvent(
        preferencesDataSource,
        persistentDataDataSource,
        timeAccess,
        ReminderEvent.default().copy(
            reminderEventId = id,
            reminderId = id,
            remindedTimestamp = remindedTimestamp,
            askForAmount = askForAmount,
            status = status,
            medicineName = medicineName,
        ),
        false,
    )
}
