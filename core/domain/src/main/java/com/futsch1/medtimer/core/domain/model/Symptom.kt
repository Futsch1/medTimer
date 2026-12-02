package com.futsch1.medtimer.core.domain.model

import com.google.gson.annotations.SerializedName

data class Symptom(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String,
    @SerializedName("minimum") val minimum: Int,
    @SerializedName("maximum") val maximum: Int,
    @SerializedName("reminderMinute") val reminderMinute: Int? = null,
    @SerializedName("archived") val archived: Boolean = false,
) {
    fun isValid(): Boolean =
        name.isNotBlank() && minimum < maximum && (reminderMinute == null || reminderMinute in 0 until 1_440)
}

data class SymptomLog(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("symptomId") val symptomId: Long,
    @SerializedName("day") val day: Long,
    @SerializedName("recordedAt") val recordedAt: Long,
    @SerializedName("value") val value: Int,
)

data class SymptomHistory(
    @SerializedName("symptoms") val symptoms: List<Symptom> = emptyList(),
    @SerializedName("logs") val logs: List<SymptomLog> = emptyList(),
) {
    fun isValid(): Boolean {
        val byId = symptoms.associateBy { it.id }
        return byId.size == symptoms.size && symptoms.all { it.id > 0 && it.isValid() } &&
            logs.map { it.id }.distinct().size == logs.size && logs.all { log ->
                val symptom = byId[log.symptomId]
                log.id > 0 && log.day in MIN_DAY..MAX_DAY && symptom != null && log.value in symptom.minimum..symptom.maximum
            }
    }

    private companion object {
        val MIN_DAY = java.time.LocalDate.MIN.toEpochDay()
        val MAX_DAY = java.time.LocalDate.MAX.toEpochDay()
    }
}
