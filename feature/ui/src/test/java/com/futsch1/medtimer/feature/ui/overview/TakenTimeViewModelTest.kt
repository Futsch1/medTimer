package com.futsch1.medtimer.feature.ui.overview

import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.ui.TimeFormatter
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.overview.TakenTimePickerState.Step
import com.futsch1.medtimer.feature.ui.overview.actions.TakenTimeRequest
import com.futsch1.medtimer.feature.ui.overview.actions.VisitedEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Coverage for the Taken at picker flow: the time picker opens on the current date and time, Change date picks
 * another day and returns to the time picker with the clock kept, a future time is rejected, and only time picker OK
 * confirms.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TakenTimeViewModelTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 10, 19)
    private val yesterday = today.minusDays(1)
    private val now = at(today, 9, 0)

    private val timeAccess: TimeAccess = mock()
    private val timeFormatter: TimeFormatter = mock()
    private val preferencesDataSource: PreferencesDataSource = mock<PreferencesDataSource>().also {
        whenever(it.preferences).thenReturn(MutableStateFlow(UserPreferences.default()))
    }
    private val simulatedReminderEvent = SimulatedReminderEvent(
        preferencesDataSource,
        SimulatedReminder(ScheduledReminder(Medicine.default(), Reminder.default(), now), 0.0, 0.0),
        false,
    )
    private val request = TakenTimeRequest(listOf(VisitedEvent.Scheduled(simulatedReminderEvent)))

    private lateinit var viewModel: TakenTimeViewModel

    @Before
    fun setUp() {
        whenever(timeAccess.now()).thenReturn(now)
        whenever(timeAccess.systemZone()).thenReturn(zone)
        whenever(timeFormatter.localDateToString(any())).thenAnswer { it.getArgument<LocalDate>(0).toString() }
        viewModel = TakenTimeViewModel(timeAccess, timeFormatter)
    }

    @Test
    fun onlyTheTimePickerOpensOnTheCurrentDateAndTime() = runTest {
        viewModel.request(request)

        val state = state()
        assertEquals(Step.TIME, state.step)
        assertEquals(today, state.date)
        assertEquals(today.toString(), state.dateText)
        assertEquals(LocalTime.of(9, 0), state.time)
        assertFalse(state.isRetry)
    }

    @Test
    fun timeOkConfirmsOnceAndClosesThePicker() = runTest {
        val confirmations = collectConfirmations()
        viewModel.request(request)

        viewModel.confirmTime(LocalTime.of(8, 45))

        assertNull(viewModel.state.value)
        val confirmation = confirmations.single()
        assertEquals(request, confirmation.request)
        assertEquals(at(today, 8, 45), confirmation.takenTime)
    }

    @Test
    fun changeDateOpensTheDatePickerOnTheDateInEffectWithLaterDaysDisabled() = runTest {
        viewModel.request(request)

        viewModel.changeDate(LocalTime.of(22, 0))

        val state = state()
        assertEquals(Step.DATE, state.step)
        assertEquals(today, state.date)
        assertEquals(today, state.today)
    }

    @Test
    fun dateOkReturnsToTheTimePickerOnThePickedDateWithTheClockKept() = runTest {
        val confirmations = collectConfirmations()
        val pickedDate = today.minusDays(3)
        viewModel.request(request)
        viewModel.changeDate(LocalTime.of(22, 0))

        viewModel.confirmDate(pickedDate)

        val state = state()
        assertEquals(Step.TIME, state.step)
        assertEquals(pickedDate, state.date)
        assertEquals(pickedDate.toString(), state.dateText)
        assertEquals(LocalTime.of(22, 0), state.time)
        assertTrue(confirmations.isEmpty())

        viewModel.confirmTime(LocalTime.of(22, 0))
        assertEquals(at(pickedDate, 22, 0), confirmations.single().takenTime)
    }

    @Test
    fun dateCancelReturnsToTheTimePickerOnTheOldDateWithTheClockKept() = runTest {
        viewModel.request(request)
        viewModel.changeDate(LocalTime.of(6, 30))

        viewModel.cancelDate()

        val state = state()
        assertEquals(Step.TIME, state.step)
        assertEquals(today, state.date)
        assertEquals(LocalTime.of(6, 30), state.time)
    }

    @Test
    fun dateCancelAfterAnEarlierDateOkKeepsThatDate() = runTest {
        val confirmations = collectConfirmations()
        val threeDaysAgo = today.minusDays(3)
        viewModel.request(request)
        viewModel.changeDate(LocalTime.of(8, 0))
        viewModel.confirmDate(threeDaysAgo)
        viewModel.changeDate(LocalTime.of(11, 0))

        assertEquals(threeDaysAgo, state().date)
        viewModel.cancelDate()

        assertEquals(threeDaysAgo, state().date)
        assertEquals(LocalTime.of(11, 0), state().time)
        viewModel.confirmTime(LocalTime.of(11, 0))
        assertEquals(at(threeDaysAgo, 11, 0), confirmations.single().takenTime)
    }

    @Test
    fun aFutureTimeRetriesOnNowAndConfirmsNothing() = runTest {
        val confirmations = collectConfirmations()
        viewModel.request(request)
        val revision = state().revision

        viewModel.confirmTime(LocalTime.of(10, 0))

        val retry = state()
        assertTrue(confirmations.isEmpty())
        assertEquals(Step.TIME, retry.step)
        assertTrue(retry.isRetry)
        assertEquals(today, retry.date)
        assertEquals(LocalTime.of(9, 0), retry.time)
        assertTrue(retry.revision > revision, "the retry must open a fresh picker")
    }

    @Test
    fun aFutureTimeOnAChangedDateRetriesOnThatDate() = runTest {
        val confirmations = collectConfirmations()
        viewModel.request(request)
        viewModel.changeDate(LocalTime.of(10, 0))
        viewModel.confirmDate(today)

        viewModel.confirmTime(LocalTime.of(10, 0))

        assertTrue(confirmations.isEmpty())
        assertTrue(state().isRetry)
        assertEquals(today, state().date)
    }

    @Test
    fun theRetryKeepsTheDateInEffectForItsOwnChangeDate() = runTest {
        val confirmations = collectConfirmations()
        viewModel.request(request)
        viewModel.confirmTime(LocalTime.of(10, 0))

        viewModel.changeDate(LocalTime.of(7, 0))
        assertEquals(today, state().date)
        viewModel.confirmDate(yesterday)

        assertFalse(state().isRetry)
        assertEquals(LocalTime.of(7, 0), state().time)
        viewModel.confirmTime(LocalTime.of(7, 0))
        assertEquals(at(yesterday, 7, 0), confirmations.single().takenTime)
    }

    @Test
    fun cancelEndsTakenAtWithoutAConfirmation() = runTest {
        val confirmations = collectConfirmations()
        viewModel.request(request)
        viewModel.changeDate(LocalTime.of(8, 0))
        viewModel.confirmDate(yesterday)

        viewModel.cancel()

        assertNull(viewModel.state.value)
        assertTrue(confirmations.isEmpty())
        viewModel.confirmTime(LocalTime.of(8, 0))
        assertTrue(confirmations.isEmpty())
    }

    private fun state(): TakenTimePickerState = assertNotNull(viewModel.state.value)

    private fun TestScope.collectConfirmations(): List<TakenTimeConfirmation> {
        val confirmations = mutableListOf<TakenTimeConfirmation>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.confirmations.toList(confirmations) }
        return confirmations
    }

    private fun at(date: LocalDate, hour: Int, minute: Int): Instant =
        date.atTime(hour, minute).atZone(zone).toInstant()
}
