package com.futsch1.medtimer.feature.ui.medicine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.ui.MedicineIcons
import com.futsch1.medtimer.core.ui.MedicineStringFormatter
import com.futsch1.medtimer.feature.reminders.api.SimulatedReminders
import com.futsch1.medtimer.feature.ui.TagFilterViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext


@HiltViewModel(assistedFactory = MedicinesScreenViewModel.Factory::class)
class MedicinesScreenViewModel @AssistedInject constructor(
    private val medicineRepository: MedicineRepository,
    @Assisted val tagFilterViewModel: TagFilterViewModel,
    private val medicineIcons: MedicineIcons,
    private val medicineStringFormatter: MedicineStringFormatter,
    private val simulatedRemindersRepository: SimulatedReminders,
    @Dispatcher(MedTimerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @AssistedFactory
    fun interface Factory {
        fun create(tagFilterViewModel: TagFilterViewModel): MedicinesScreenViewModel
    }

    private val liveMedicines = medicineRepository.getAllFlow()
    private val filteredMedicines =
        combine(liveMedicines, tagFilterViewModel.validTagIds) { medicines, tagIds ->
            tagFilterViewModel.getFiltered(medicines, tagIds ?: emptySet())
        }

    val medicines: StateFlow<List<Medicine>> =
        filteredMedicines.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val state: MedicineScreenState
        field = MutableMedicineScreenState()

    init {
        combine(
            filteredMedicines,
            simulatedRemindersRepository.stockRunOutDates,
            simulatedRemindersRepository.simulatedThrough
        ) { medicines, stockRunOutDates, simulatedThrough ->
            medicines.map { medicine ->
                MedicineScreenItem(
                    medicine.id,
                    medicine.name,
                    medicineStringFormatter.getReminderTimes(medicine).toImmutableList(),
                    StockState(
                        if (medicine.isStockManagementActive()) medicineStringFormatter.getStockText(
                            medicine
                        ) else null,
                        medicine.isOutOfStock(),
                        medicineStringFormatter.getStockRunOutText(
                            stockRunOutDates.getOrDefault(medicine.id, null),
                            simulatedThrough
                        )
                    ),
                    if (medicine.iconId != 0) medicineIcons.getIconBitmapUntinted(medicine.iconId) else null,
                    if (medicine.useColor) medicine.color else null,
                    medicine.tags.map { tag -> tag.name }.toImmutableList(),
                    medicine.reminders.isNotEmpty() && medicine.reminders.none { it.active }
                )
            }
        }.flowOn(ioDispatcher).onEach { medicines ->
            state.medicines = medicines.toImmutableList()
            state.isLoaded = true
        }.launchIn(viewModelScope)
    }

    /** Creates a medicine with [name] at the highest sort order and returns the medicine id. */
    suspend fun addMedicine(name: String): Int = withContext(ioDispatcher) {
        val medicine = Medicine.default()
            .copy(name = name, sortOrder = medicineRepository.getHighestSortOrder())
        medicineRepository.create(medicine)
    }
}
