package com.futsch1.medtimer.feature.reminders.api

import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.helpers.TimeHelper
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.TrackedDose
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.feature.reminders.api.scheduling.CyclesHelper
import java.time.Instant
import java.time.LocalDate

suspend fun buildReminderEvent(
    remindedTimeStamp: Long,
    medicine: Medicine,
    reminder: Reminder,
    reminderEventRepository: ReminderEventRepository,
    remainingRepeats: Int,
    formatExpirationDate: (LocalDate) -> String
): ReminderEvent {
    val remindedInstant = Instant.ofEpochSecond(remindedTimeStamp)
    val amount = when (reminder.reminderType) {
        ReminderType.OUT_OF_STOCK -> {
            MedicineHelper.formatAmount(medicine.amount, medicine)
        }

        ReminderType.EXPIRATION_DATE -> {
            formatExpirationDate(medicine.expirationDate)
        }

        else -> {
            MedicineHelper.formatReminderAmount(reminder, medicine)
        }
    }

    val lastIntervalReminderTimeInMinutes = if (reminder.isInterval) {
        getLastReminderEventTimeInMinutes(
            reminderEventRepository,
            reminder.id,
            remindedInstant,
            reminder.reminderType == ReminderType.WINDOWED_INTERVAL
        )
    } else {
        0
    }

    return ReminderEvent(
        reminderEventId = 0,
        reminderId = reminder.id,
        medicineName = medicine.name + CyclesHelper.getCycleCountString(reminder),
        amount = amount,
        color = medicine.color,
        useColor = medicine.useColor,
        status = ReminderEvent.ReminderStatus.RAISED,
        remindedTimestamp = remindedInstant,
        processedTimestamp = Instant.EPOCH,
        notificationId = 0,
        iconId = medicine.iconId,
        remainingRepeats = remainingRepeats,
        notes = "",
        reminderType = reminder.reminderType,
        stockHandled = false,
        askForAmount = reminder.variableAmount,
        tags = medicine.tags.map { it.name },
        lastIntervalReminderTimeInMinutes = lastIntervalReminderTimeInMinutes,
        stockBefore = if (medicine.isStockManagementActive()) medicine.amount else -1.0,
        stockAfter = if (medicine.isStockManagementActive()) medicine.amount else -1.0,
        stockUnit = medicine.tracking?.unitName ?: MedicineHelper.getUnit(medicine),
        cannotBeSkipped = medicine.cannotBeSkipped,
        medicineId = medicine.id.takeIf { it > 0 },
        trackedDose = medicine.tracking?.let { TrackedDose(it, reminder.doseUnits) },
    )
}

private suspend fun getLastReminderEventTimeInMinutes(
    reminderEventRepository: ReminderEventRepository,
    reminderId: Int,
    remindedTimestamp: Instant,
    isWindowedInterval: Boolean
): Int {
    val lastReminderEvent = reminderEventRepository.getLast(reminderId) ?: return 0
    if (lastReminderEvent.status != ReminderEvent.ReminderStatus.TAKEN) return 0

    if (isWindowedInterval &&
        TimeHelper.isSameDay(lastReminderEvent.remindedTimestamp, remindedTimestamp)
    ) {
        return 0
    }

    return (lastReminderEvent.processedTimestamp.epochSecond / 60).toInt()
}
