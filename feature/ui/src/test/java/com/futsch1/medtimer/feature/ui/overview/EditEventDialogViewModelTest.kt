package com.futsch1.medtimer.feature.ui.overview

import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.event.EditEventDialogViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class EditEventDialogViewModelTest {

    private val reminderEventRepository: ReminderEventRepository = mock()
    private val reminderRepository: ReminderRepository = mock()
    private val commandBus: ReminderCommandBus = mock()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun takenEvent(amount: String = "1") = ReminderEvent.default().copy(
        reminderEventId = EVENT_ID,
        reminderId = REMINDER_ID,
        medicineName = "Medicine A",
        amount = amount,
        status = ReminderEvent.ReminderStatus.TAKEN,
        remindedTimestamp = Instant.ofEpochSecond(PROCESSED_EPOCH_SECONDS),
        processedTimestamp = Instant.ofEpochSecond(PROCESSED_EPOCH_SECONDS),
        stockHandled = true,
        stockBefore = 30.0,
        stockAfter = 29.0,
    )

    private suspend fun viewModelFor(
        event: ReminderEvent,
        dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
    ): EditEventDialogViewModel {
        whenever(reminderEventRepository.getFlow(EVENT_ID)).thenReturn(flowOf(event))
        whenever(reminderRepository.fetch(REMINDER_ID)).thenReturn(
            Reminder.default().copy(id = REMINDER_ID, medicineRelId = MEDICINE_ID)
        )
        whenever(commandBus.processStockHandling(any(), any(), any())).thenReturn(0.0)
        return EditEventDialogViewModel(
            EVENT_ID,
            reminderEventRepository,
            reminderRepository,
            commandBus,
            CoroutineScope(dispatcher),
            dispatcher,
        )
    }

    private suspend fun savedEvent(): ReminderEvent {
        val captor = argumentCaptor<ReminderEvent>()
        verify(reminderEventRepository).update(captor.capture())
        return captor.firstValue
    }

    @Test
    fun `should reschedule reminders when the processed time changes`() = runTest {
        val viewModel = viewModelFor(takenEvent())

        viewModel.setProcessedTime(checkNotNull(viewModel.uiState.value).processedTime.plusMinutes(30))
        viewModel.saveEvent()

        verify(commandBus).scheduleNextNotification()
    }

    @Test
    fun `should deduct the extra amount from stock when the amount of a taken dose is increased`() = runTest {
        val viewModel = viewModelFor(takenEvent(amount = "1"))

        viewModel.setAmount("2")
        viewModel.saveEvent()

        verify(commandBus).processStockHandling(eq(1.0), eq(MEDICINE_ID), eq(PROCESSED_EPOCH_SECONDS))
        assertEquals(28.0, savedEvent().stockAfter, 0.0)
    }

    @Test
    fun `should return stock when the amount of a taken dose is decreased`() = runTest {
        val viewModel = viewModelFor(takenEvent(amount = "2"))

        viewModel.setAmount("1")
        viewModel.saveEvent()

        verify(commandBus).processStockHandling(eq(-1.0), eq(MEDICINE_ID), eq(PROCESSED_EPOCH_SECONDS))
    }

    @Test
    fun `should return the whole dose to stock when a taken dose is changed to skipped`() = runTest {
        val viewModel = viewModelFor(takenEvent(amount = "2"))

        viewModel.setStatus(ReminderEvent.ReminderStatus.SKIPPED)
        viewModel.saveEvent()

        verify(commandBus).processStockHandling(eq(-2.0), eq(MEDICINE_ID), eq(PROCESSED_EPOCH_SECONDS))
        assertEquals(false, savedEvent().stockHandled)
    }

    @Test
    fun `should deduct the dose from stock when a skipped dose is changed to taken`() = runTest {
        val viewModel = viewModelFor(
            takenEvent(amount = "2").copy(
                status = ReminderEvent.ReminderStatus.SKIPPED,
                stockHandled = false,
                stockBefore = 30.0,
                stockAfter = 30.0
            )
        )

        viewModel.setStatus(ReminderEvent.ReminderStatus.TAKEN)
        viewModel.saveEvent()

        verify(commandBus).processStockHandling(eq(2.0), eq(MEDICINE_ID), eq(PROCESSED_EPOCH_SECONDS))
        assertEquals(true, savedEvent().stockHandled)
    }

    @Test
    fun `should leave stock untouched when only the notes change`() = runTest {
        val viewModel = viewModelFor(takenEvent())

        viewModel.setNotes("After breakfast")
        viewModel.saveEvent()

        verify(commandBus, never()).processStockHandling(any(), any(), any())
    }

    @Test
    fun `should leave stock untouched for a manual dose without a reminder`() = runTest {
        val viewModel = viewModelFor(takenEvent(amount = "1").copy(reminderId = -1))
        whenever(reminderRepository.fetch(-1)).thenReturn(null)

        viewModel.setAmount("2")
        viewModel.saveEvent()

        verify(commandBus, never()).processStockHandling(any(), any(), any())
    }

    @Test
    fun `should report changes only after an edit`() = runTest {
        val viewModel = viewModelFor(takenEvent())

        assertEquals(false, viewModel.hasChanges)
        viewModel.setNotes("After breakfast")
        assertEquals(true, viewModel.hasChanges)
    }

    @Test
    fun `should call back after the event is stored`() = runTest {
        val viewModel = viewModelFor(takenEvent())
        var saved = false

        viewModel.saveEvent { saved = true }

        verify(reminderEventRepository).update(any())
        assertEquals(true, saved)
    }

    /**
     * The dialog store clears the ViewModel right after the save starts.
     * The save must complete, or edits such as a changed taken time are lost (#1524).
     */
    @Test
    fun `should save the edited event even when the dialog is cleared right after dismissing`() {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        runTest(dispatcher) {
            val viewModel = viewModelFor(takenEvent(), dispatcher)
            advanceUntilIdle()

            viewModel.saveEvent()
            viewModel.viewModelScope.cancel()
            advanceUntilIdle()

            verify(reminderEventRepository).update(any())
        }
    }

    private companion object {
        const val EVENT_ID = 7
        const val REMINDER_ID = 3
        const val MEDICINE_ID = 5
        const val PROCESSED_EPOCH_SECONDS = 1_790_000_000L
    }
}
