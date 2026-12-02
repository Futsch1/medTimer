package com.futsch1.medtimer.database

import android.util.Log
import androidx.room.withTransaction
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.common.helpers.basisOf
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.database.dao.MedicineDao
import com.futsch1.medtimer.database.dao.ReminderDao
import com.futsch1.medtimer.database.toModel.toEntity
import com.futsch1.medtimer.database.toModel.toModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MedicineRepositoryImpl(
    private val medicineDao: MedicineDao,
    private val reminderDao: ReminderDao,
    private val database: MedicineRoomDatabase,
) : MedicineRepository {
    override suspend fun fetch(medicineId: Int): Medicine? {
        return medicineDao.getFull(medicineId)?.toModel()
    }

    override fun getFlow(medicineId: Int): Flow<Medicine?> {
        return medicineDao.getFlow(medicineId).map { it?.toModel() }
    }

    override suspend fun getAll(): List<Medicine> {
        return medicineDao.getAll().map { it.toModel() }
    }

    override fun getAllFlow(): Flow<List<Medicine>> {
        return medicineDao.getAllFlow().map { medicines -> medicines.map { it.toModel() } }
    }

    override suspend fun create(medicine: Medicine): Int = database.withTransaction {
        val medicineId = medicineDao.create(medicine.toEntity()).toInt()
        Log.d(LogTags.DATABASE, "Created medicine: medicineId: $medicineId, name: ${medicine.name}")
        medicine.tracking?.let { database.trackingDao().save(medicineId, it) }
        medicineId
    }

    override suspend fun delete(medicineId: Int) {
        medicineDao.fetch(medicineId)?.let { medicineDao.delete(it) }
    }

    override suspend fun update(medicine: Medicine) {
        medicineDao.update(medicine.toEntity())
    }

    override suspend fun configureTracking(medicineId: Int, tracking: MedicineTracking): Boolean = database.withTransaction {
        if (!tracking.isValid) return@withTransaction false
        val medicine = fetch(medicineId) ?: return@withTransaction false
        if (medicine.tracking == null && !initializeTracking(medicine, tracking)) return@withTransaction false
        database.trackingDao().save(medicineId, tracking)
        true
    }

    private suspend fun initializeTracking(medicine: Medicine, tracking: MedicineTracking): Boolean {
        val doses = medicine.reminders.filterNot(Reminder::isOutOfStockOrExpirationReminder)
            .associate { it.id to DoseAmountParser.parse(it.amount) }
        val explicitBases = doses.values.filterNotNull().mapNotNull { it.unit.takeIf(String::isNotBlank) }.map {
            tracking.basisOf(it) ?: return false
        }.distinct()
        if (explicitBases.size > 1) return false
        val legacyBasis = explicitBases.singleOrNull() ?: tracking.mode
        val amount = tracking.toUnits(medicine.amount, legacyBasis)
        val refillSize = tracking.toUnits(medicine.refillSize, legacyBasis)
        val reminders = medicine.reminders.map { reminder ->
            when (reminder.reminderType) {
                ReminderType.OUT_OF_STOCK ->
                    reminder.copy(outOfStockThreshold = tracking.toUnits(reminder.outOfStockThreshold, legacyBasis))
                ReminderType.EXPIRATION_DATE -> reminder
                else -> reminder.copy(doseUnits = doses[reminder.id]?.amount?.let { tracking.toUnits(it, legacyBasis) })
            }
        }
        val quantities = listOf(amount, refillSize) + reminders.mapNotNull { it.doseUnits } + reminders.map { it.outOfStockThreshold }
        if (quantities.any { !it.isFinite() || it < 0.0 }) return false
        medicineDao.update(medicine.copy(amount = amount, refillSize = refillSize).toEntity())
        reminderDao.updateAll(reminders.map { it.toEntity() })
        return true
    }

    override suspend fun updateAll(medicines: List<Medicine>) {
        medicineDao.updateAll(medicines.map { it.toEntity() })
    }

    override suspend fun decreaseStock(medicineId: Int, decreaseAmount: Double): Medicine? {
        return medicineDao.decreaseStock(medicineId, decreaseAmount)?.toModel()
    }

    override suspend fun getHighestSortOrder(): Double {
        return medicineDao.getHighestSortOrder()
    }

    override suspend fun move(id: Int, toPosition: Int) {
        val medicines = medicineDao.getAll().toMutableList()
        val fromPosition = medicines.indexOfFirst { it.medicine.medicineId == id }
        if (fromPosition == toPosition || medicines.size < 2) return

        val moveMedicine = medicines.removeAt(fromPosition)
        medicines.add(toPosition, moveMedicine)

        val newSortOrder = when (toPosition) {
            0 -> medicines[1].medicine.sortOrder - 1.0
            medicines.size - 1 -> medicines[toPosition - 1].medicine.sortOrder + 1.0
            else -> (medicines[toPosition + 1].medicine.sortOrder + medicines[toPosition - 1].medicine.sortOrder) / 2.0
        }

        moveMedicine.medicine.sortOrder = newSortOrder
        medicineDao.update(moveMedicine.medicine)
    }

    override suspend fun deleteAll() {
        medicineDao.deleteAll()
    }
}
