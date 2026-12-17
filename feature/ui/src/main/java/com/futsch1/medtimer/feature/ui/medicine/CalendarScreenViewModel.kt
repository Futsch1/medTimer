package com.futsch1.medtimer.feature.ui.medicine

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.calendar.CalendarEventsProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltViewModel
class CalendarScreenViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    calendarEventsProvider: CalendarEventsProvider,
    private val simulatedReminders: SimulatedReminders,
    @Dispatcher(MedTimerDispatchers.IO) ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val medicineId: Int = checkNotNull(savedStateHandle["medicineId"])

    val state: CalendarScreenState
        field = MutableCalendarScreenState()

    init {
        simulatedReminders.requestWindow(
            CALENDAR_CONSUMER_ID,
            CALENDAR_FUTURE_MONTHS * 31L + SimulatedReminders.DEFAULT_SIMULATION_DAYS,
        )
        calendarEventsProvider
            .structuredEventsFlow(medicineId, CALENDAR_PAST_MONTHS)
            .map { it.toImmutableMap() }
            .flowOn(ioDispatcher)
            .onEach { state.calendarDayEvents = it }
            .launchIn(viewModelScope)
        state.pastMonths = CALENDAR_PAST_MONTHS
        state.futureMonths = CALENDAR_FUTURE_MONTHS
    }

    override fun onCleared() {
        simulatedReminders.releaseWindow(CALENDAR_CONSUMER_ID)
    }

    companion object {
        private const val CALENDAR_CONSUMER_ID = "calendar"
        private const val CALENDAR_PAST_MONTHS = 9
        private const val CALENDAR_FUTURE_MONTHS = 12
    }
}