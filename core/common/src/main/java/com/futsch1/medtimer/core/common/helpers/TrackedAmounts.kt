package com.futsch1.medtimer.core.common.helpers

import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.TrackingMode
import java.text.NumberFormat
import java.text.ParsePosition

/** Reads a configured input as a physical-unit count, allowing the displayed unit as a suffix. */
fun MedicineTracking.parseInput(text: String?, requireUnit: Boolean = false): Double? {
    val input = text?.trim() ?: return null
    val position = ParsePosition(0)
    val format = NumberFormat.getNumberInstance().apply { isGroupingUsed = false }
    val amount = format.parse(input, position)?.toDouble() ?: return null
    val suffix = input.substring(position.index).trim()
    if (suffix.isEmpty() && requireUnit || suffix.isNotEmpty() && basisOf(suffix) != mode) return null
    return toUnits(amount).takeIf { it.isFinite() && it >= 0.0 }
}

fun MedicineTracking.basisOf(label: String): TrackingMode? = when {
    DoseUnitComparator.compare(unitName, label) != null -> TrackingMode.UNITS
    strengths.size == 1 && strengths.single().measurementUnit == label -> TrackingMode.DOSAGE
    else -> null
}

fun MedicineTracking.formatUnits(units: Double): String =
    MedicineHelper.formatTrackedQuantity(displayAmount(units), displayUnit)

/** Legacy logs with a known unit can still safely change stock after tracking is configured. */
fun ReminderEvent.inventoryAmount(currentTracking: MedicineTracking?): Double? {
    val dose = trackedDose
    if (dose != null) return dose.units
    val parsed = DoseAmountParser.parse(amount) ?: return null
    if (currentTracking == null) return parsed.amount
    val basis = currentTracking.basisOf(parsed.unit.ifBlank { stockUnit }) ?: return null
    return currentTracking.toUnits(parsed.amount, basis).takeIf { it.isFinite() && it >= 0.0 }
}

fun ReminderEvent.withDoseInput(input: String, inputMode: TrackingMode? = null): ReminderEvent? {
    val snapshot = trackedDose ?: return copy(amount = input)
    val tracking = snapshot.tracking
    val format = if (inputMode != null && tracking.strengths.size == 1) tracking.copy(mode = inputMode) else tracking
    val units = format.parseInput(input) ?: return null
    return copy(amount = format.formatUnits(units), trackedDose = snapshot.copy(units = units))
}

fun ReminderEvent.displayTracking(currentMode: TrackingMode?): MedicineTracking? {
    val snapshot = trackedDose?.tracking ?: return null
    return if (currentMode != null && snapshot.strengths.size == 1) snapshot.copy(mode = currentMode) else snapshot
}
