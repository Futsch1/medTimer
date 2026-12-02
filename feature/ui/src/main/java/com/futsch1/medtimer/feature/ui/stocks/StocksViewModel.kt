package com.futsch1.medtimer.feature.ui.stocks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.Duration
import javax.inject.Inject

@HiltViewModel
internal class StocksViewModel @Inject constructor(
    medicineRepository: MedicineRepository,
    eventRepository: ReminderEventRepository,
    simulation: SimulatedReminders,
    private val timeAccess: TimeAccess,
    @Dispatcher(MedTimerDispatchers.Default) defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val now = MutableStateFlow(timeAccess.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val history = now.flatMapLatest { instant ->
        eventRepository.getTakenSince(instant.minus(Duration.ofDays(STOCK_FORECAST_DAYS)))
    }

    val forecasts = combine(
        medicineRepository.getAllFlow(),
        simulation.simulatedReminders,
        simulation.simulatedThrough,
        history,
    ) { medicines, simulatedReminders, through, takenEvents ->
        stockForecasts(medicines, simulatedReminders, takenEvents, through, timeAccess.now(), timeAccess.systemZone())
    }.flowOn(defaultDispatcher).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun refresh() {
        now.value = timeAccess.now()
    }
}
