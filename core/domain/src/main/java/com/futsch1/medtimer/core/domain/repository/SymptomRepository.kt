package com.futsch1.medtimer.core.domain.repository

import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

interface SymptomRepository {
    fun observe(): Flow<SymptomHistory>
    suspend fun read(): SymptomHistory
    suspend fun save(symptom: Symptom): Boolean
    suspend fun log(symptomId: Long, day: LocalDate, recordedAt: Instant, value: Int): Boolean
    suspend fun restore(history: SymptomHistory)
}
