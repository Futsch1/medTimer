package com.futsch1.medtimer.feature.ui.overview

import androidx.annotation.ColorInt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.MedicineStringFormatter
import com.futsch1.medtimer.core.ui.ReminderSummaryFormatter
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
        val stockText: String?,
        val isOutOfStock: Boolean,
        val productionDate: LocalDate?,
        val expirationDate: LocalDate?,
        val isExpired: Boolean,
        val notes: String,
        val reminderType: ReminderType,
        /** The reminder summary, one fact per line. */
        val reminderSummary: List<String>,
    ) : MedicineDetailsDialogUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = MedicineDetailsDialogViewModel.Factory::class)
class MedicineDetailsDialogViewModel @AssistedInject constructor(
    @Assisted reminderId: Int,
    medicineRepository: MedicineRepository,
    reminderRepository: ReminderRepository,
    private val reminderSummaryFormatter: ReminderSummaryFormatter,
    private val medicineStringFormatter: MedicineStringFormatter,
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
                            stockText = medicineStringFormatter.getStockText(medicine)
                                .takeIf { medicine.isStockManagementActive() },
                            isOutOfStock = medicine.isOutOfStock(),
                            productionDate = medicine.productionDate.takeUnless { it == LocalDate.EPOCH },
                            expirationDate = medicine.expirationDate.takeUnless { it == LocalDate.EPOCH },
                            isExpired = medicine.hasExpired(),
                            notes = medicine.notes,
                            reminderType = reminder.reminderType,
                            reminderSummary = reminderSummaryFormatter.formatReminderSummaryLines(reminder, medicine),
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

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
