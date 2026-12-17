package com.futsch1.medtimer.feature.ui.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.common.helpers.TimeHelper
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderEvent.ReminderStatus
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class EditEventUiState(
    val medicineName: String,
    val amount: String,
    val notes: String,
    /** The stored status of the event. It decides which fields the editor shows. */
    val originalStatus: ReminderStatus,
    /** The Taken or Skipped choice. Null when the event has no such choice. */
    val status: ReminderStatus?,
    val canToggleStatus: Boolean,
    val remindedTime: LocalTime,
    val remindedDate: LocalDate,
    val processedTime: LocalTime,
    val processedDate: LocalDate,
)

@HiltViewModel(assistedFactory = EditEventDialogViewModel.Factory::class)
class EditEventDialogViewModel @AssistedInject constructor(
    @Assisted reminderEventId: Int,
    private val reminderEventRepository: ReminderEventRepository,
    private val reminderRepository: ReminderRepository,
    private val commandBus: ReminderCommandBus,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
    @param:Dispatcher(MedTimerDispatchers.Main) private val mainDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @AssistedFactory
    fun interface Factory {
        fun create(reminderEventId: Int): EditEventDialogViewModel
    }

    private val zoneId = ZoneId.systemDefault()
    private var storedEvent: ReminderEvent? = null
    private var loadedState: EditEventUiState? = null

    private val _uiState = MutableStateFlow<EditEventUiState?>(null)

    /** Null until the event loads. */
    val uiState: StateFlow<EditEventUiState?> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val event = reminderEventRepository.getFlow(reminderEventId).filterNotNull().first()
            storedEvent = event
            loadedState = initialState(event)
            _uiState.value = loadedState
        }
    }

    fun setMedicineName(value: String) = edit { copy(medicineName = value) }

    fun setAmount(value: String) = edit { copy(amount = value) }

    fun setNotes(value: String) = edit { copy(notes = value) }

    fun setStatus(value: ReminderStatus) = edit { copy(status = value) }

    fun setRemindedTime(value: LocalTime) = edit { copy(remindedTime = value) }

    fun setRemindedDate(value: LocalDate) = edit { copy(remindedDate = value) }

    fun setProcessedTime(value: LocalTime) = edit { copy(processedTime = value) }

    fun setProcessedDate(value: LocalDate) = edit { copy(processedDate = value) }

    private fun edit(change: EditEventUiState.() -> EditEventUiState) {
        _uiState.update { it?.change() }
    }

    /** True when an edit differs from the loaded event. */
    val hasChanges: Boolean
        get() = _uiState.value != loadedState

    /**
     * The dialog store clears this ViewModel right after the dialog closes,
     * so the save runs in the application scope.
     * [onSaved] runs on the main thread after the save.
     */
    fun saveEvent(onSaved: () -> Unit = {}) {
        val event = storedEvent ?: return
        val edits = _uiState.value ?: return
        applicationScope.launch {
            val updatedEvent = event.copy(
                medicineName = edits.medicineName,
                amount = edits.amount,
                notes = edits.notes,
                remindedTimestamp = computeTimestamp(event.remindedTimestamp, edits.remindedTime, edits.remindedDate),
                processedTimestamp = computeTimestamp(
                    event.processedTimestamp,
                    edits.processedTime,
                    edits.processedDate
                ),
                status = edits.status ?: event.status
            )

            reminderEventRepository.update(correctStock(event, updatedEvent))
            if (
                updatedEvent.remindedTimestamp != event.remindedTimestamp ||
                updatedEvent.processedTimestamp != event.processedTimestamp ||
                updatedEvent.status != event.status
            ) {
                commandBus.scheduleNextNotification()
            }
            withContext(mainDispatcher) { onSaved() }
        }
    }

    private fun initialState(event: ReminderEvent): EditEventUiState {
        val reminded = event.remindedTimestamp.toLocalMinute()
        val processed = event.processedTimestamp.toLocalMinute()
        val status = when (event.status) {
            ReminderStatus.TAKEN -> ReminderStatus.TAKEN
            ReminderStatus.SKIPPED, ReminderStatus.RAISED -> ReminderStatus.SKIPPED
            else -> null
        }
        return EditEventUiState(
            medicineName = event.medicineName,
            amount = event.amount,
            notes = event.notes,
            originalStatus = event.status,
            status = status,
            canToggleStatus = status != null && !event.cannotBeSkipped,
            remindedTime = reminded.toLocalTime(),
            remindedDate = reminded.toLocalDate(),
            processedTime = processed.toLocalTime(),
            processedDate = processed.toLocalDate(),
        )
    }

    /**
     * Deducts or returns the difference between the edited taken amount and the amount deducted at processing.
     * A manual dose has no reminder and thus no medicine, so its stock does not change.
     */
    private suspend fun correctStock(original: ReminderEvent, edited: ReminderEvent): ReminderEvent {
        val medicineId = reminderRepository.fetch(original.reminderId)?.medicineRelId ?: return edited
        val deducted = if (original.stockHandled) DoseAmountParser.parseAmount(original.amount) ?: 0.0 else 0.0
        val toDeduct = if (edited.status == ReminderStatus.TAKEN) DoseAmountParser.parseAmount(edited.amount) else null
        val correction = (toDeduct ?: 0.0) - deducted
        val corrected = edited.copy(stockHandled = toDeduct != null)
        if (correction == 0.0) {
            return corrected
        }

        commandBus.processStockHandling(correction, medicineId, edited.processedTimestamp.epochSecond)
        return if (corrected.stockAfter >= 0) corrected.copy(
            stockAfter = maxOf(
                0.0,
                corrected.stockAfter - correction
            )
        ) else corrected
    }

    private fun Instant.toLocalMinute(): LocalDateTime =
        atZone(zoneId).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES)

    private fun computeTimestamp(original: Instant, time: LocalTime, date: LocalDate): Instant {
        val withTime = TimeHelper.changeTimeMinutes(original, time.hour * 60 + time.minute)
        return TimeHelper.changeInstantDate(withTime, date)
    }
}
