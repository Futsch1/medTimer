package com.futsch1.medtimer.feature.ui.overview.manualDose

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

enum class ManualDoseStep {
    MEDICINE,
    AMOUNT,
    TIME
}

data class ManualDoseState(
    val medicineEntries: ImmutableList<ManualDoseMedicineEntry> = persistentListOf(),
    val totalEntries: Int = 0,
    val amounts: ImmutableList<String> = persistentListOf(),
    val manualDoseIntervalReminders: ImmutableList<ManualDoseIntervalReminder> = persistentListOf(),
    val lastCustomDoses: ImmutableList<ManualDoseMedicineWithAmountEntry> = persistentListOf(),
    val selectedMedicine: ManualDoseMedicineEntry? = null,
    val selectedAmount: String? = null,
    val selectedDateTime: String? = null,
    val step: ManualDoseStep = ManualDoseStep.MEDICINE
)

