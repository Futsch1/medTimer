package com.futsch1.medtimer.database.backup

import com.futsch1.medtimer.core.domain.backup.ReminderEventBackup
import com.futsch1.medtimer.core.domain.repository.BackupRepository
import com.google.gson.GsonBuilder

class JSONReminderEventBackup(
    private val backupRepository: BackupRepository,
    private val restoredMedicineIds: Map<Int, Int> = emptyMap(),
) : JSONBackup<ReminderEventBackup>(ReminderEventBackup::class.java) {
    override fun isInvalid(item: ReminderEventBackup?): Boolean {
        return item == null || item.trackedDose?.let { dose ->
            !runCatching { dose.tracking.isValid }.getOrDefault(false) ||
                dose.units?.let { !it.isFinite() || it < 0 } == true
        } == true
    }

    override fun registerTypeAdapters(builder: GsonBuilder): GsonBuilder {
        return builder
            .registerTypeAdapter(ReminderEventBackup::class.java, FullDeserialize<ReminderEventBackup>())
    }

    override suspend fun applyBackup(list: List<ReminderEventBackup>) {
        backupRepository.clearReminderEvents()
        list.forEach { event -> event.medicineId = event.medicineId?.let(restoredMedicineIds::get) }
        backupRepository.insertReminderEvents(list)
    }
}
