package com.futsch1.medtimer.feature.ui.stocks

import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class StocksViewModelTest {
    private val medicines: MedicineRepository = mock()
    private val reminders: ReminderRepository = mock()
    private val commandBus: ReminderCommandBus = mock()
    private val lowStock = Reminder.default().copy(
        id = 4,
        medicineRelId = 2,
        active = false,
        outOfStockThreshold = 4.5,
        outOfStockReminderType = Reminder.OutOfStockReminderType.DAILY,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `refill uses the command bus only for a medicine with a current positive refill size`() = runTest {
        whenever(medicines.fetch(1)).thenReturn(Medicine.default().copy(id = 1, refillSize = 5.0))
        whenever(medicines.fetch(2)).thenReturn(Medicine.default().copy(id = 2))
        val viewModel = viewModel()

        viewModel.refill(1)
        viewModel.refill(2)
        viewModel.refill(3)
        runCurrent()

        verify(commandBus).processRefill(1)
        verify(commandBus, never()).processRefill(2)
        verify(commandBus, never()).processRefill(3)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `enable reuses the saved stock reminder settings and ignores dose reminders`() = runTest {
        whenever(reminders.getAll(2)).thenReturn(listOf(Reminder.default(), lowStock))
        val viewModel = viewModel()

        viewModel.enableStockReminder(2)
        runCurrent()

        verify(reminders).update(lowStock.copy(active = true))
        verify(reminders, never()).create(any())
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `enable leaves the medicine alone when a stock reminder is already active`() = runTest {
        whenever(reminders.getAll(2)).thenReturn(listOf(lowStock, lowStock.copy(id = 5, active = true)))
        val viewModel = viewModel()

        viewModel.enableStockReminder(2)
        runCurrent()

        verify(reminders, never()).update(any())
        verify(reminders, never()).create(any())
        viewModel.viewModelScope.cancel()
    }

    private fun TestScope.viewModel(): StocksViewModel {
        whenever(medicines.getAllFlow()).thenReturn(flowOf(emptyList()))
        val simulation: SimulatedReminders = mock()
        whenever(simulation.simulatedReminders).thenReturn(MutableStateFlow(emptyList()))
        whenever(simulation.simulatedThrough).thenReturn(MutableStateFlow(LocalDate.MIN))
        val timeAccess: TimeAccess = mock()
        whenever(timeAccess.now()).thenReturn(Instant.EPOCH)
        return StocksViewModel(
            medicineRepository = medicines,
            eventRepository = mock(),
            simulation = simulation,
            reminderRepository = reminders,
            commandBus = commandBus,
            applicationScope = backgroundScope,
            timeAccess = timeAccess,
            defaultDispatcher = StandardTestDispatcher(testScheduler),
        )
    }
}
