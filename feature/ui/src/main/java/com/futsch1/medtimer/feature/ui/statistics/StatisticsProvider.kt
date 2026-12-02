package com.futsch1.medtimer.feature.ui.statistics

import com.futsch1.medtimer.core.common.helpers.MedicineHelper.normalizeMedicineName
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.SubstanceAmount
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

class StatisticsProvider @Inject constructor() {
    fun timing(events: List<ReminderEvent>, medicines: List<Medicine>, zone: ZoneId = ZoneId.systemDefault()): List<ChartSample> {
        val byId = medicines.associateBy { it.id }
        val byReminder = medicines.flatMap { medicine -> medicine.reminders.map { it.id to medicine } }.toMap()
        return events.mapNotNull { event ->
            if (event.status != ReminderEvent.ReminderStatus.TAKEN || event.reminderId <= 0 ||
                event.processedTimestamp == Instant.EPOCH || event.remindedTimestamp == Instant.EPOCH ||
                event.reminderType == ReminderType.REFILL || event.reminderType == ReminderType.OUT_OF_STOCK ||
                event.reminderType == ReminderType.EXPIRATION_DATE
            ) return@mapNotNull null
            val medicine = event.medicineId?.let(byId::get) ?: byReminder[event.reminderId]
            val name = medicine?.name ?: normalizeMedicineName(event.medicineName)
            val id = (event.medicineId ?: medicine?.id)?.let { "medicine:$it" } ?: "name:$name"
            val elapsed = Duration.between(event.remindedTimestamp, event.processedTimestamp)
            val minutes = (elapsed.seconds + elapsed.nano / 1_000_000_000.0) / 60.0
            ChartSample(id, name, event.remindedTimestamp.atZone(zone).toLocalDate(), minutes, medicine?.color?.takeIf { medicine.useColor })
        }
    }

    fun substanceTotals(events: List<ReminderEvent>, days: Int): List<SubstanceAmount> {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val start = today.minusDays(days - 1L)
        return events.asSequence()
            .filter { event ->
                val date = event.processedTimestamp.takeUnless { it == Instant.EPOCH }
                    ?.atZone(zone)?.toLocalDate() ?: event.remindedTimestamp.atZone(zone).toLocalDate()
                event.status == ReminderEvent.ReminderStatus.TAKEN && (days == 0 || date in start..today)
            }
            .flatMap { it.trackedDose?.substanceAmounts().orEmpty() }
            .groupBy { it.substance.trim().lowercase(Locale.ROOT) to it.measurementUnit }
            .values.map { entries -> entries.first().copy(amount = entries.sumOf { it.amount }) }
            .filter { it.amount.isFinite() }
            .sortedWith(compareBy({ it.substance.lowercase(Locale.ROOT) }, { it.measurementUnit }))
    }
}
