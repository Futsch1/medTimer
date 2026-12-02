package com.futsch1.medtimer.core.common.helpers

import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.TrackingMode
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.text.ParsePosition

/** Reads a configured input as a physical-unit count, allowing the displayed unit as a suffix. */
fun MedicineTracking.parseInput(text: String?, requireUnit: Boolean = false): Double? =
    parseAmount(text) { suffix -> if (suffix.isEmpty()) !requireUnit else basisOf(suffix) == mode }
        ?.let { toUnits(it).takeIf(Double::isFinite) }

/** Reads a quantity from a field whose unit is displayed separately. */
fun parseNumericQuantity(text: String?): Double? =
    text?.trim()?.takeIf(::isNumericQuantityInput)?.let { parseAmount(it, String::isEmpty) }

fun isNumericQuantityInput(text: String): Boolean {
    val separator = DecimalFormatSymbols.getInstance().decimalSeparator
    return text.all { it.isDigit() || it == separator } && text.count { it == separator } <= 1
}

fun MedicineTracking.parseQuantity(text: String?): Double? =
    parseNumericQuantity(text)?.let { toUnits(it).takeIf(Double::isFinite) }

private fun parseAmount(text: String?, acceptsSuffix: (String) -> Boolean): Double? {
    val input = text?.trim() ?: return null
    val position = ParsePosition(0)
    val format = NumberFormat.getNumberInstance().apply { isGroupingUsed = false }
    val amount = format.parse(input, position)?.toDouble() ?: return null
    val suffix = input.substring(position.index).trim()
    return amount.takeIf { acceptsSuffix(suffix) && it.isFinite() && it >= 0.0 }
}

fun MedicineTracking.basisOf(label: String): TrackingMode? = when {
    DoseUnitComparator.compare(unitName, label) != null -> TrackingMode.UNITS
    strengths.size == 1 && strengths.single().measurementUnit == label -> TrackingMode.DOSAGE
    else -> null
}

fun MedicineTracking.formatUnits(units: Double): String =
    MedicineHelper.formatTrackedQuantity(displayAmount(units), displayUnit)

fun MedicineTracking.formatInputQuantity(units: Double): String =
    MedicineHelper.formatTrackedQuantity(displayAmount(units))

/** Legacy logs with a known unit can still safely change stock after tracking is configured. */
fun ReminderEvent.inventoryAmount(currentTracking: MedicineTracking?): Double? {
    val dose = trackedDose
    if (dose != null) return dose.units
    val parsed = DoseAmountParser.parse(amount) ?: return null
    if (currentTracking == null) return parsed.amount
    val basis = currentTracking.basisOf(parsed.unit.ifBlank { stockUnit }) ?: return null
    return currentTracking.toUnits(parsed.amount, basis).takeIf { it.isFinite() && it >= 0.0 }
}

fun fixedDoseUnit(amount: String, fallback: String = ""): String? =
    (DoseAmountParser.parse(amount)?.unit.orEmpty().ifBlank { fallback }).takeIf(String::isNotBlank)

fun fixedDosePrefill(amount: String): String =
    DoseAmountParser.parseAmount(amount)?.takeIf(Double::isFinite)?.let { MedicineHelper.formatTrackedQuantity(it) }.orEmpty()

/** Reuses the recorded unit and any explanatory text for legacy doses. */
fun legacyDoseInput(input: String, unit: String?, previous: String = ""): String? {
    if (unit == null) return input
    if (parseNumericQuantity(input) == null) return null
    val number = input.trim()
    if (unit.isEmpty()) return number
    return if (fixedDoseUnit(previous) != null) {
        DoseAmountParser.replacePrimaryAmount(previous, number)
    } else "$number $unit"
}

fun ReminderEvent.withDoseInput(input: String, inputMode: TrackingMode? = null, fallbackUnit: String = ""): ReminderEvent? {
    val snapshot = trackedDose ?: return legacyDoseInput(input, fixedDoseUnit(amount, stockUnit.ifBlank { fallbackUnit }), amount)
        ?.let { copy(amount = it) }
    val format = displayTracking(inputMode) ?: return null
    val units = format.parseQuantity(input) ?: return null
    return copy(amount = format.formatUnits(units), trackedDose = snapshot.copy(units = units))
}

fun ReminderEvent.displayTracking(currentMode: TrackingMode?): MedicineTracking? {
    val snapshot = trackedDose?.tracking ?: return null
    return if (currentMode != null && snapshot.strengths.size == 1) snapshot.copy(mode = currentMode) else snapshot
}
