package com.futsch1.medtimer.core.domain.model

import com.google.gson.annotations.SerializedName
import java.util.Locale

enum class TrackingMode {
    @SerializedName("UNITS") UNITS,
    @SerializedName("DOSAGE") DOSAGE,
}

data class SubstanceStrength(
    @SerializedName("substance") val substance: String,
    @SerializedName("amount") val amount: Double,
    @SerializedName("measurementUnit") val measurementUnit: String,
) {
    val key: String get() = substance.trim().lowercase(Locale.ROOT)
}

data class SubstanceAmount(val substance: String, val amount: Double, val measurementUnit: String)

/** Stock and configured reminder quantities are stored as physical units in both modes. */
data class MedicineTracking(
    @SerializedName("mode") val mode: TrackingMode,
    @SerializedName("unitName") val unitName: String,
    @SerializedName("strengths") val strengths: List<SubstanceStrength>,
) {
    val isValid: Boolean
        get() = unitName.isNotBlank() && strengths.isNotEmpty() &&
            (mode == TrackingMode.UNITS || strengths.size == 1) &&
            strengths.all {
                it.substance.isNotBlank() && it.measurementUnit.isNotBlank() && it.amount.isFinite() && it.amount > 0.0
            } && strengths.map { it.key }.distinct().size == strengths.size

    val displayUnit: String
        get() = if (mode == TrackingMode.DOSAGE) strengths.single().measurementUnit else unitName

    fun toUnits(amount: Double, inputMode: TrackingMode = mode): Double =
        if (inputMode == TrackingMode.DOSAGE) amount / strengths.single().amount else amount

    fun displayAmount(units: Double): Double =
        if (mode == TrackingMode.DOSAGE) units * strengths.single().amount else units
}

/** A formulation snapshot keeps edits to the medicine from changing the historical substance amounts. */
data class TrackedDose(
    @SerializedName("tracking") val tracking: MedicineTracking,
    @SerializedName("units") val units: Double?,
) {
    fun substanceAmounts(): List<SubstanceAmount> {
        val count = units ?: return emptyList()
        return tracking.strengths.map { strength ->
            SubstanceAmount(strength.substance, strength.amount * count, strength.measurementUnit)
        }.filter { it.amount.isFinite() && it.amount >= 0.0 }
    }
}
