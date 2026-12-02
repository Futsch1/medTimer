package com.futsch1.medtimer.database.backup

import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.domain.repository.SymptomRepository
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement

internal class JSONSymptomsBackup(private val repository: SymptomRepository) : JSONBackup<SymptomHistory>(SymptomHistory::class.java) {
    override fun registerTypeAdapters(builder: GsonBuilder): GsonBuilder = builder

    override fun isInvalid(item: SymptomHistory?): Boolean =
        item == null || !runCatching { item.isValid() }.getOrDefault(false)

    fun parseSection(element: JsonElement): List<SymptomHistory>? = runCatching {
        val records = element.asJsonObject.getAsJsonArray("list")
        if (records.size() != 1) return null
        val section = records[0].asJsonObject
        val symptoms = section.getAsJsonArray("symptoms")
        val logs = section.getAsJsonArray("logs")
        if (symptoms.any { row -> !SYMPTOM_FIELDS.all(row.asJsonObject::has) } ||
            logs.any { row -> !LOG_FIELDS.all(row.asJsonObject::has) }
        ) return null
        parseBackup(element.toString())
    }.getOrNull()

    private companion object {
        val SYMPTOM_FIELDS = listOf("id", "name", "minimum", "maximum")
        val LOG_FIELDS = listOf("id", "symptomId", "day", "recordedAt", "value")
    }

    override suspend fun applyBackup(list: List<SymptomHistory>) {
        repository.restore(list.single())
    }
}
