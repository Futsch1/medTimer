package com.futsch1.medtimer.database

import android.util.Log
import androidx.room.withTransaction
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.helpers.parseInput
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.database.dao.MedicineDao
import com.futsch1.medtimer.database.dao.ReminderDao
import com.futsch1.medtimer.database.toModel.toEntity
import com.futsch1.medtimer.database.toModel.toModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReminderRepositoryImpl(
    private val reminderDao: ReminderDao,
    private val medicineDao: MedicineDao,
    private val database: MedicineRoomDatabase,
) : ReminderRepository {
    override fun getAllFlow(medicineId: Int): Flow<List<Reminder>> {
        return reminderDao.getAllFlow(medicineId).map { list ->
            list.map { it.toModel() }
        }
    }

    override suspend fun getAll(medicineId: Int): List<Reminder> {
        return reminderDao.getAll(medicineId).map { it.toModel() }
    }

    override suspend fun fetch(reminderId: Int): Reminder? {
        return reminderDao.fetch(reminderId)?.toModel()
    }

    override fun getFlow(reminderId: Int): Flow<Reminder?> {
        return reminderDao.getFlow(reminderId).map { it?.toModel() }
    }

    override suspend fun getLinked(reminderId: Int): List<Reminder> {
        return reminderDao.getLinked(reminderId).map { it.toModel() }
    }

    override suspend fun create(reminder: Reminder): Int = database.withTransaction {
        val normalized = normalizeDose(reminder) ?: return@withTransaction 0
        val reminderId = reminderDao.create(normalized.toEntity()).toInt()
        Log.d(
            LogTags.DATABASE,
            "Created reminder: reminderId=$reminderId, medicineId=${reminder.medicineRelId}"
        )
        reminderId
    }

    override suspend fun createMany(reminders: List<Reminder>): List<Int> = database.withTransaction {
        val normalized = reminders.map { normalizeDose(it) ?: return@withTransaction emptyList() }
        val reminderIds = reminderDao.createAll(normalized.map { it.toEntity() }).map { it.toInt() }
        Log.d(LogTags.DATABASE, "Created many reminders: reminderIds=${reminderIds.joinToString(", ")}")
        reminderIds
    }

    override suspend fun update(reminder: Reminder) = database.withTransaction {
        normalizeDose(reminder, reminderDao.fetch(reminder.id))?.let { reminderDao.update(it.toEntity()) }
        Unit
    }

    override suspend fun updateMany(reminders: List<Reminder>) = database.withTransaction {
        val normalized = reminders.map {
            normalizeDose(it, reminderDao.fetch(it.id)) ?: return@withTransaction
        }
        reminderDao.updateAll(normalized.map { it.toEntity() })
    }

    private suspend fun normalizeDose(reminder: Reminder, previous: ReminderEntity? = null): Reminder? {
        if (reminder.isOutOfStockOrExpirationReminder ||
            previous?.amount == reminder.amount ||
            previous == null && reminder.doseUnits != null
        ) return reminder
        val tracking = medicineDao.getFull(reminder.medicineRelId)?.tracking?.toModel() ?: return reminder
        val units = tracking.parseInput(reminder.amount)
        return when {
            units != null -> reminder.copy(doseUnits = units)
            reminder.amount.trim() in setOf("", "?") -> reminder.copy(doseUnits = null)
            else -> null
        }
    }

    override suspend fun delete(reminderId: Int) {
        reminderDao.fetch(reminderId)?.let { reminderDao.delete(it) }
    }

    override suspend fun deleteAll() {
        reminderDao.deleteAll()
    }
}
