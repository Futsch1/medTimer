package com.futsch1.medtimer.core.datastore

import android.content.Context
import android.util.AtomicFile
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.domain.model.SymptomLog
import com.futsch1.medtimer.core.domain.repository.SymptomRepository
import com.google.gson.Gson
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SymptomStore @Inject constructor(
    @param:ApplicationContext context: Context,
    @param:Dispatcher(MedTimerDispatchers.IO) private val io: CoroutineDispatcher,
) : SymptomRepository {
    private val file = AtomicFile(File(context.filesDir, "symptoms.json"))
    private val gson = Gson()
    private val mutex = Mutex()
    private val state = MutableStateFlow<SymptomHistory?>(null)

    override fun observe(): Flow<SymptomHistory> = flow {
        read()
        emitAll(state.filterNotNull())
    }

    override suspend fun read(): SymptomHistory = access { current() }

    override suspend fun save(symptom: Symptom): Boolean = access {
        if (!symptom.isValid()) return@access false
        val previous = current()
        val existing = previous.symptoms.find { it.id == symptom.id }
        if (symptom.id > 0 && existing == null) return@access false
        if (existing != null && previous.logs.any { it.symptomId == symptom.id } &&
            (existing.minimum != symptom.minimum || existing.maximum != symptom.maximum)
        ) return@access false

        val updated = if (existing == null) {
            previous.symptoms + symptom.copy(id = (previous.symptoms.maxOfOrNull { it.id } ?: 0L) + 1L)
        } else previous.symptoms.map { if (it.id == symptom.id) symptom else it }
        tryWrite(previous.copy(symptoms = updated))
    }

    override suspend fun log(symptomId: Long, day: LocalDate, recordedAt: Instant, value: Int): Boolean = access {
        val history = current()
        val symptom = history.symptoms.find { it.id == symptomId && !it.archived } ?: return@access false
        if (value !in symptom.minimum..symptom.maximum || day.isAfter(LocalDate.now())) return@access false
        val epochDay = day.toEpochDay()
        val lastForDay = if (symptom.reminderMinute != null) {
            history.logs.filter { it.symptomId == symptomId && it.day == epochDay }.maxByOrNull { it.recordedAt }
        } else null
        val updatedLog = SymptomLog(
            id = lastForDay?.id ?: (history.logs.maxOfOrNull { it.id } ?: 0L) + 1L,
            symptomId = symptomId,
            day = epochDay,
            recordedAt = recordedAt.toEpochMilli(),
            value = value,
        )
        val logs = if (lastForDay == null) history.logs + updatedLog else history.logs.map { if (it.id == lastForDay.id) updatedLog else it }
        tryWrite(history.copy(logs = logs))
    }

    override suspend fun restore(history: SymptomHistory) = access {
        require(history.isValid())
        write(history)
    }

    private suspend fun <T> access(block: () -> T): T = withContext(io) { mutex.withLock { block() } }

    private fun current(): SymptomHistory = state.value ?: readFile().also { state.value = it }

    private fun readFile(): SymptomHistory = try {
        file.openRead().bufferedReader().use { reader ->
            gson.fromJson(reader, SymptomHistory::class.java).also { check(it.isValid()) }
        }
    } catch (_: FileNotFoundException) {
        SymptomHistory()
    }

    private fun tryWrite(history: SymptomHistory): Boolean = try {
        write(history)
        true
    } catch (_: IOException) {
        false
    }

    private fun write(history: SymptomHistory) {
        val contents = gson.toJson(history).toByteArray(Charsets.UTF_8)
        val output = file.startWrite()
        try {
            output.write(contents)
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
        state.value = history
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SymptomStoreModule {
    @Binds abstract fun symptomRepository(store: SymptomStore): SymptomRepository
}
