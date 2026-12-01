package com.futsch1.medtimer.feature.ui.overview

import androidx.annotation.ColorInt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.helpers.isReminderActive
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate

sealed interface MedicineDetailsDialogUiState {
    data object Loading : MedicineDetailsDialogUiState
    data object NotFound : MedicineDetailsDialogUiState
    data class Loaded(
        val medicineName: String,
        /** Null when the medicine has no icon. */
        val iconId: Int?,
        /** Null when the medicine has no color. */
        @param:ColorInt val color: Int?,
        /** Null when stock management is off for the medicine. */
        val stock: MedicineStock?,
        val isOutOfStock: Boolean,
        val productionDate: LocalDate?,
        val expirationDate: LocalDate?,
        val isExpired: Boolean,
        val notes: String,
        val reminder: ReminderDetails,
    ) : MedicineDetailsDialogUiState
}

data class MedicineStock(val amount: Double, val unit: String)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = MedicineDetailsDialogViewModel.Factory::class)
class MedicineDetailsDialogViewModel @AssistedInject constructor(
    @Assisted reminderId: Int,
    medicineRepository: MedicineRepository,
    private val reminderRepository: ReminderRepository,
    @Dispatcher(MedTimerDispatchers.IO) ioDispatcher: CoroutineDispatcher
) : ViewModel() {

    @AssistedFactory
    fun interface Factory {
        fun create(reminderId: Int): MedicineDetailsDialogViewModel
    }

    val uiState: StateFlow<MedicineDetailsDialogUiState> = reminderRepository.getFlow(reminderId)
        .flatMapLatest { reminder ->
            if (reminder == null) {
                flowOf(MedicineDetailsDialogUiState.NotFound)
            } else {
                medicineRepository.getFlow(reminder.medicineRelId).map { medicine ->
                    if (medicine == null) {
                        MedicineDetailsDialogUiState.NotFound
                    } else {
                        MedicineDetailsDialogUiState.Loaded(
                            medicineName = medicine.name,
                            iconId = medicine.iconId.takeUnless { it == 0 },
                            color = medicine.color.takeIf { medicine.useColor },
                            stock = if (medicine.isStockManagementActive()) MedicineStock(
                                medicine.amount,
                                MedicineHelper.getUnit(medicine)
                            ) else null,
                            isOutOfStock = medicine.isOutOfStock(),
                            productionDate = medicine.productionDate.takeUnless { it == LocalDate.EPOCH },
                            expirationDate = medicine.expirationDate.takeUnless { it == LocalDate.EPOCH },
                            isExpired = medicine.hasExpired(),
                            notes = medicine.notes,
                            reminder = reminderDetails(reminder, medicine),
                        )
                    }
                }
            }
        }
        .flowOn(ioDispatcher)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            MedicineDetailsDialogUiState.Loading
        )

    private suspend fun reminderDetails(reminder: Reminder, medicine: Medicine) = ReminderDetails(
        type = reminder.reminderType,
        isActive = isReminderActive(reminder),
        instructions = reminder.instructions?.takeIf { it.isNotEmpty() },
        schedule = reminderSchedule(reminder, medicine),
    )

    private suspend fun reminderSchedule(reminder: Reminder, medicine: Medicine): ReminderSchedule =
        when (reminder.reminderType) {
            ReminderType.CONTINUOUS_INTERVAL, ReminderType.WINDOWED_INTERVAL -> ReminderSchedule.Interval(
                everyMinutes = reminder.time.minutes,
                window = if (reminder.windowedInterval) {
                    IntervalWindow.Daily(
                        reminder.intervalStartTimeOfDay,
                        reminder.intervalEndTimeOfDay
                    )
                } else {
                    IntervalWindow.Continuous(reminder.intervalStart)
                },
            )

            ReminderType.TIME_BASED -> ReminderSchedule.TimeBased(
                weekdays = reminder.days.takeIf { it.size != DayOfWeek.entries.size }.orEmpty()
                    .sorted(),
                daysOfMonthLimited = reminder.activeDaysOfMonth.isNotEmpty() && reminder.activeDaysOfMonth.size != DAYS_IN_LONGEST_MONTH,
                cycle = Cycle(
                    reminder.consecutiveDays,
                    reminder.pauseDays,
                    reminder.cycleStartDay
                ).takeIf { reminder.pauseDays > 0 },
            )

            ReminderType.LINKED -> linkedSchedule(reminder)
            ReminderType.OUT_OF_STOCK -> ReminderSchedule.OutOfStock(
                reminder.outOfStockReminderType,
                reminder.outOfStockThreshold,
                MedicineHelper.getUnit(medicine)
            )

            ReminderType.EXPIRATION_DATE -> ReminderSchedule.Expiration(reminder.expirationReminderType)
            ReminderType.REFILL -> ReminderSchedule.Refill
        }

    /**
     * Follows the links up to the first reminder of the chain.
     * The delays of the links between follow the time of the first reminder, nearest link first.
     */
    private suspend fun linkedSchedule(reminder: Reminder): ReminderSchedule.Linked {
        val delays = mutableListOf<Duration>()
        var current = reminderRepository.fetch(reminder.linkedReminderId)
        while (current != null && current.reminderType == ReminderType.LINKED) {
            delays.add(Duration.ofMinutes(current.time.minutes.toLong()))
            current = reminderRepository.fetch(current.linkedReminderId)
        }
        return ReminderSchedule.Linked(
            baseTime = current?.time?.getLocalTime(),
            delays = delays.reversed()
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val DAYS_IN_LONGEST_MONTH = 31
    }
}
