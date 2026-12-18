package com.futsch1.medtimer.feature.ui.overview

import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.IsDebugBuild
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.OverviewFilter
import com.futsch1.medtimer.core.domain.model.PendingSnooze
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderSchedulingMode
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.ui.list.SelectionListController
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.PastReminderEventPreferences
import com.futsch1.medtimer.feature.ui.event.ReminderEventBase
import com.futsch1.medtimer.feature.ui.event.ReminderEventState
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEventPreferences
import com.futsch1.medtimer.feature.ui.overview.model.groupOverviewEvents
import com.futsch1.medtimer.feature.ui.overview.model.reminderEventBaseOrder
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel(assistedFactory = OverviewViewModel.Factory::class)
class OverviewViewModel @AssistedInject constructor(
    private val preferencesDataSource: PreferencesDataSource,
    private val persistentDataDataSource: PersistentDataDataSource,
    medicineRepository: MedicineRepository,
    reminderEventRepository: ReminderEventRepository,
    private val simulatedRemindersRepository: SimulatedReminders,
    private val reminderEventFactory: PastReminderEvent.Factory,
    private val simulatedReminderEventFactory: SimulatedReminderEvent.Factory,
    private val powerManager: PowerManager,
    overviewDayRequests: OverviewDayRequests,
    private val reminderCommandBus: ReminderCommandBus,
    @param:ApplicationContext private val context: Context,
    @param:IsDebugBuild private val isDebugBuild: Boolean,
    @Dispatcher(MedTimerDispatchers.Default) defaultDispatcher: CoroutineDispatcher,
    @Assisted private val tagFilterViewModel: TagFilterViewModel
) : ViewModel() {

    @AssistedFactory
    fun interface Factory {
        fun create(tagFilterViewModel: TagFilterViewModel): OverviewViewModel
    }

    private data class FilterState(
        val activeFilters: Set<OverviewFilter>,
        val day: LocalDate
    )

    val state: OverviewScreenState
        field = MutableOverviewScreenState()

    /** Selection state for the multi-select contextual bar. */
    val selection = SelectionListController<ReminderEventBase> { it.stableKey }

    var initializedDay: LocalDate = LocalDate.now()

    private var showsRequestedDay = false

    private val filterState = MutableStateFlow(FilterState(emptySet(), LocalDate.now()))
    private val relativeTimeRefresh = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val relativeTimeMinuteFlow: Flow<Long?> = preferencesDataSource.preferences
        .map { it.useRelativeDateTime }
        .distinctUntilChanged()
        .flatMapLatest { enabled -> if (enabled) minuteTickerFlow(relativeTimeRefresh) else flowOf(null) }

    // Expands from default 6-day window to Instant.EPOCH when user scrolls into past
    private val queryStart = MutableStateFlow(Instant.now().minus(Duration.of(6, ChronoUnit.DAYS)))

    fun selectDay(value: LocalDate) {
        showsRequestedDay = false
        state.scrollTargetEventIds = persistentSetOf()
        setDay(value)
    }

    fun onScrolledToTarget() {
        state.scrollTargetEventIds = persistentSetOf()
    }

    /** Scrolls the list to the first of [reminderEvents], clearing all filters when any of them would be hidden. */
    private fun bringIntoView(reminderEvents: List<ReminderEvent>) {
        val activeFilters = filterState.value.activeFilters
        val anyHidden = reminderEvents.any {
            !isListedWithFilters(
                reminderEventFactory.create(it, PastReminderEventPreferences(), emptyList()).state,
                activeFilters
            ) || tagFilterViewModel.filterEvents(listOf(it)).isEmpty()
        }
        if (anyHidden) {
            setFilters(emptySet())
            persistentDataDataSource.setCheckedFilters(emptySet())
            tagFilterViewModel.clearTagFilter()
        }
        state.scrollTargetEventIds = reminderEvents.map { it.reminderEventId }.toPersistentSet()
    }

    private fun setDay(value: LocalDate) {
        state.day = value
        filterState.update { it.copy(day = value) }
    }

    /** A requested day is a one-off: once the app goes to the background, the overview returns to today on the next resume. */
    fun onAppStopped() {
        if (showsRequestedDay) {
            showsRequestedDay = false
            initializedDay = LocalDate.MIN
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val reminderEvents: Flow<List<ReminderEvent>> =
        combine(
            queryStart.flatMapLatest { start ->
                reminderEventRepository.getAllFlow(
                    start,
                    ReminderEvent.statusValuesWithoutDelete
                )
            },
            tagFilterViewModel.validTagIds,
            tagFilterViewModel.liveTags
        ) { events, tagIds, tags ->
            tagFilterViewModel.getFilteredEvents(events, tagIds, tags)
        }

    private val liveMedicines = medicineRepository.getAllFlow()

    private val _simulatedReminders = MutableStateFlow<List<SimulatedReminder>>(emptyList())

    val medicines: StateFlow<List<Medicine>> =
        combine(liveMedicines, tagFilterViewModel.validTagIds) { medicines, tagIds ->
            tagFilterViewModel.getFiltered(medicines, tagIds ?: emptySet())
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val simulatedReminders: SharedFlow<List<SimulatedReminder>> =
        combine(_simulatedReminders, tagFilterViewModel.validTagIds) { reminders, tagIds ->
            tagFilterViewModel.getFiltered(reminders, tagIds ?: emptySet())
        }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    private val reminderEventsByDay: Flow<Map<Long, List<ReminderEvent>>> =
        reminderEvents.map { events -> events.groupBy { it.remindedTimestamp.epochDay() } }

    private val simulatedRemindersByDay: Flow<Map<Long, List<SimulatedReminder>>> =
        simulatedReminders.map { reminders -> reminders.groupBy { it.scheduledReminder.timestamp.epochDay() } }

    val reminderEventsForUi: SharedFlow<List<ReminderEventBase>> =
        combine(
            reminderEventsByDay,
            simulatedRemindersByDay,
            filterState,
            preferencesDataSource.preferences,
            persistentDataDataSource.pendingSnoozes
        ) { eventsByDay, remindersByDay, fs, preferences, pendingSnoozes ->
            val day = fs.day.toEpochDay()
            getFiltered(eventsByDay[day].orEmpty(), remindersByDay[day].orEmpty(), fs, preferences, pendingSnoozes)
        }.flowOn(defaultDispatcher)
            .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    init {
        selection.bind(viewModelScope, reminderEventsForUi)
        // overviewEvents re-emits on every preference change, so the grouping follows the setting.
        reminderEventsForUi.onEach {
            state.groups = groupOverviewEvents(it, preferencesDataSource.preferences.value.groupOverviewEvents)
        }.launchIn(viewModelScope)
        simulatedRemindersRepository.simulatedThrough.onEach { state.simulatedThrough = it }.launchIn(viewModelScope)
        preferencesDataSource.preferences.onEach { state.groupByReminderTime = it.groupOverviewEvents }
            .launchIn(viewModelScope)
        relativeTimeMinuteFlow.onEach { state.relativeTimeMinute = it }.launchIn(viewModelScope)
        combine(preferencesDataSource.preferences, persistentDataDataSource.data) { _, _ -> }
            .onEach { refreshWarnings() }
            .launchIn(viewModelScope)

        setFilters(persistentDataDataSource.data.value.checkedFilters)

        viewModelScope.launch {
            overviewDayRequests.requests.collect { request ->
                setDay(request.day)
                initializedDay = LocalDate.now()
                showsRequestedDay = true
                bringIntoView(request.reminderEvents)
            }
        }

        viewModelScope.launch {
            simulatedRemindersRepository.simulatedReminders.collect { reminders ->
                _simulatedReminders.value = reminders
            }
        }

        viewModelScope.launch {
            filterState.collect { fs ->
                // Expand past query when user scrolls beyond the default 6-day window
                if (fs.day < LocalDate.now().minusDays(6) && queryStart.value > Instant.EPOCH) {
                    queryStart.value = Instant.EPOCH
                }
                // Request a wider simulation window when scrolling far into the future
                val dayOffset = ChronoUnit.DAYS.between(LocalDate.now(), fs.day)
                if (dayOffset >= 21) {
                    simulatedRemindersRepository.requestWindow("overview", dayOffset + 28)
                } else {
                    simulatedRemindersRepository.releaseWindow("overview")
                }
            }
        }

    }

    override fun onCleared() {
        simulatedRemindersRepository.releaseWindow("overview")
    }

    fun refreshRelativeTime() {
        state.relativeTimeMinute = if (preferencesDataSource.preferences.value.useRelativeDateTime) {
            System.currentTimeMillis() / MILLIS_PER_MINUTE
        } else {
            null
        }
        relativeTimeRefresh.update { it + 1 }
    }

    fun toggleFilter(f: OverviewFilter) {
        setFilters(if (f in state.activeFilters) state.activeFilters - f else state.activeFilters + f)
        persistentDataDataSource.setCheckedFilters(state.activeFilters)
    }

    fun setFilters(filters: Set<OverviewFilter>) {
        state.activeFilters = filters.toPersistentSet()
        filterState.update { it.copy(activeFilters = filters) }
    }

    /** Long-pressing one event selects every event of its group, so the selection matches the card on screen. */
    fun selectSameTimeEvents(event: ReminderEventBase) {
        state.groups.firstOrNull { group -> group.events.any { it.stableKey == event.stableKey } }
            ?.events?.forEach(selection::toggleSelection)
    }

    fun refreshWarnings() {
        val persistentData = persistentDataDataSource.data.value
        state.warnings.showBatteryOptimizationWarning = showBatteryOptimizationWarning(
            warningsSuppressed = isDebugBuild,
            isIgnoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName),
            batteryWarningShown = persistentData.batteryWarningShown,
        )
        state.warnings.showExactRemindersWarning = showExactRemindersWarning(
            warningsSuppressed = isDebugBuild,
            reminderSchedulingMode = preferencesDataSource.preferences.value.reminderSchedulingMode,
            exactRemindersWarningShown = persistentData.exactRemindersWarningShown,
        )
    }

    fun dismissBatteryWarning() {
        persistentDataDataSource.setBatteryWarningShown(true)
        refreshWarnings()
    }

    fun dismissExactRemindersWarning() {
        persistentDataDataSource.setExactRemindersWarningShown(true)
        refreshWarnings()
    }

    fun enableExactReminders() {
        preferencesDataSource.setReminderSchedulingMode(ReminderSchedulingMode.EXACT)
        viewModelScope.launch { reminderCommandBus.scheduleNextNotification() }
        dismissExactRemindersWarning()
    }

    private fun getFiltered(
        events: List<ReminderEvent>,
        reminders: List<SimulatedReminder>,
        filterState: FilterState,
        preferences: UserPreferences,
        pendingSnoozes: List<PendingSnooze>
    ): List<ReminderEventBase> {
        val filteredReminderEventBases = mutableListOf<ReminderEventBase>()

        val pastReminderEventPreferences = PastReminderEventPreferences(
            showRemindedTime = preferences.showRemindedTimeInOverview,
            showStockChanges = preferences.showStockChangesInOverview,
            showTakenTime = preferences.showTakenTimeInOverview,
            useRelativeDateTime = preferences.useRelativeDateTime,
            remindersCannotBeSkipped = preferences.cannotSkipReminders
        )

        for (reminderEvent in events) {
            val overviewEvent = reminderEventFactory.create(
                reminderEvent,
                pastReminderEventPreferences,
                pendingSnoozes
            )
            if (isOverviewEventVisible(overviewEvent, filterState)) {
                filteredReminderEventBases.add(overviewEvent)
            }
        }

        val coveredSlots = events.map { it.reminderId to it.remindedTimestamp.epochSecond }.toSet()
        val simulatedReminderEventPreferences = SimulatedReminderEventPreferences(
            showReminderTime = preferences.showRemindedTimeInOverview,
            showStockChanges = preferences.showStockChangesInOverview,
            useRelativeDateTime = preferences.useRelativeDateTime,
            remindersCannotBeSkipped = preferences.cannotSkipReminders
        )

        for (simulatedReminder in reminders) {
            val scheduledReminder = simulatedReminder.scheduledReminder
            val slot = scheduledReminder.reminder.id to scheduledReminder.timestamp.epochSecond
            val overviewEvent =
                simulatedReminderEventFactory.create(simulatedReminder, simulatedReminderEventPreferences)
            if (slot !in coveredSlots && isOverviewEventVisible(overviewEvent, filterState)) {
                filteredReminderEventBases.add(overviewEvent)
            }
        }

        return filteredReminderEventBases.sortedWith(reminderEventBaseOrder)
    }

    private fun isOverviewEventVisible(
        reminderEventBase: ReminderEventBase,
        filterState: FilterState
    ): Boolean = isListedWithFilters(reminderEventBase.state, filterState.activeFilters)

    private fun Instant.epochDay(): Long = atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun minuteTickerFlow(
    refreshes: Flow<Long>,
    nowMillis: () -> Long = System::currentTimeMillis,
): Flow<Long?> = refreshes.flatMapLatest {
    flow {
        while (true) {
            val now = nowMillis()
            emit(now / MILLIS_PER_MINUTE)
            delay((MILLIS_PER_MINUTE - now % MILLIS_PER_MINUTE).milliseconds)
        }
    }
}

private const val MILLIS_PER_MINUTE = 60_000L

/** Whether an event in [state] is listed while [activeFilters] are checked; no checked filter lists every event. */
internal fun isListedWithFilters(state: ReminderEventState, activeFilters: Set<OverviewFilter>): Boolean =
    activeFilters.isEmpty() || when (state) {
        ReminderEventState.PENDING -> OverviewFilter.SCHEDULED
        ReminderEventState.RAISED, ReminderEventState.LOCATION -> OverviewFilter.RAISED
        ReminderEventState.TAKEN -> OverviewFilter.TAKEN
        ReminderEventState.SKIPPED -> OverviewFilter.SKIPPED
    } in activeFilters
