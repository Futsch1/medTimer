package com.futsch1.medtimer.feature.ui.medicine

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.calendar.CalendarEventsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarScreenViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val calendarEventsProvider: CalendarEventsProvider = mock()
    private val simulatedReminders: SimulatedReminders = mock()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        whenever(calendarEventsProvider.structuredEventsFlow(42, 9)).thenReturn(flowOf(emptyMap()))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `requests twelve future months and releases the simulation window when cleared`() {
        val viewModel = CalendarScreenViewModel(
            SavedStateHandle(mapOf("medicineId" to 42)),
            calendarEventsProvider,
            simulatedReminders,
            testDispatcher,
        )

        assertEquals(9, viewModel.state.pastMonths)
        assertEquals(12, viewModel.state.futureMonths)
        verify(simulatedReminders).requestWindow(
            "calendar",
            12L * 31 + SimulatedReminders.DEFAULT_SIMULATION_DAYS,
        )

        ViewModelStore().apply {
            put("calendar", viewModel)
            clear()
        }

        verify(simulatedReminders).releaseWindow("calendar")
    }
}
