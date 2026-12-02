package com.futsch1.medtimer.feature.reminders

import android.util.Log
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.TrackedDose
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import javax.inject.Inject

class RefillProcessor @Inject constructor(
    private val notificationProcessor: NotificationProcessor,
    private val medicineRepository: MedicineRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderEventRepository: ReminderEventRepository,
    private val timeAccess: TimeAccess
) {
    suspend fun processRefill(reminderEventIds: List<Int>) {
        if (reminderEventIds.isEmpty()) return
        val reminderEvent = reminderEventRepository.fetch(reminderEventIds[0])
        val reminder = reminderEvent?.let { reminderRepository.fetch(it.reminderId) }
        reminder?.let { processRefill(it.medicineRelId, reminderEvent) }
    }

    suspend fun processRefill(medicineId: Int?, reminderEvent: ReminderEvent? = null) {
        if (medicineId == null) {
            return
        }
        val medicine = medicineRepository.fetch(medicineId) ?: return

        val refillEvent = processRefillInternal(medicine, medicineRepository)
        reminderEventRepository.create(refillEvent)

        if (reminderEvent != null) {
            notificationProcessor.processReminderEventsInNotification(
                listOf(reminderEvent.reminderEventId),
                ReminderEvent.ReminderStatus.ACKNOWLEDGED
            )
        }
    }

    private suspend fun processRefillInternal(
        medicine: Medicine,
        medicineRepository: MedicineRepository
    ): ReminderEvent {
        val medicine = medicine.copy(amount = medicine.amount + medicine.refillSize)
        medicineRepository.update(medicine)
        Log.d(
            LogTags.STOCK_HANDLING,
            "Refill medicine ${medicine.name} with ${medicine.refillSize} to amount ${medicine.amount + medicine.refillSize}"
        )

        return buildReminderEvent(medicine)
    }

    fun buildReminderEvent(medicine: Medicine): ReminderEvent {
        val reminderEvent = ReminderEvent.default().copy(
            medicineName = medicine.name,
            color = medicine.color,
            useColor = medicine.useColor,
            iconId = medicine.iconId,
            tags = medicine.tags.map { it.name },
            amount = "${MedicineHelper.formatAmount(medicine.amount - medicine.refillSize, medicine)} ➡ ${
                MedicineHelper.formatAmount(
                    medicine.amount,
                    medicine
                )
            }",
            status = ReminderEvent.ReminderStatus.ACKNOWLEDGED,
            remindedTimestamp = timeAccess.now(),
            processedTimestamp = timeAccess.now(),
            reminderId = -1,
            reminderType = ReminderType.REFILL,
            medicineId = medicine.id.takeIf { it > 0 },
            trackedDose = medicine.tracking?.let { TrackedDose(it, null) },
            stockBefore = if (medicine.tracking != null) medicine.amount - medicine.refillSize else -1.0,
            stockAfter = if (medicine.tracking != null) medicine.amount else -1.0,
            stockUnit = medicine.tracking?.unitName.orEmpty(),
        )

        return reminderEvent
    }
}
