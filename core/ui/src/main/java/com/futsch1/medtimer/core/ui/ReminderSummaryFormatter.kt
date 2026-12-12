package com.futsch1.medtimer.core.ui

import android.content.Context
import com.futsch1.medtimer.core.common.helpers.isReminderActive
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderSummaryFormatter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reminderRepository: ReminderRepository,
    private val medicineRepository: MedicineRepository,
    private val timeFormatter: TimeFormatter
) {
    suspend fun formatExportReminderSummary(reminder: Reminder, medicine: Medicine): String {
        val reminderSummary = formatReminderSummary(reminder, medicine)
        if (!reminder.usesTimeInMinutes) {
            return reminderSummary
        }

        val time: String = timeFormatter.toTimeString(reminder.time)
        return "$time, $reminderSummary"
    }

    suspend fun formatReminderSummary(reminder: Reminder, medicine: Medicine): String =
        formatReminderSummaryLines(reminder, medicine).joinToString(", ")

    /** The parts of [formatReminderSummary], one fact per line. */
    suspend fun formatReminderSummaryLines(reminder: Reminder, medicine: Medicine): List<String> = buildList {
        if (!isReminderActive(reminder)) {
            add(context.getString(R.string.inactive))
        }
        when (reminder.reminderType) {
            ReminderType.LINKED -> add(linkedReminderString(reminder, medicine))
            ReminderType.CONTINUOUS_INTERVAL, ReminderType.WINDOWED_INTERVAL -> {
                add(everyIntervalText(context, reminder))
                add(getIntervalTypeSummary(reminder))
            }

            ReminderType.TIME_BASED -> addAll(timeBasedReminderLines(reminder))
            ReminderType.OUT_OF_STOCK -> add(outOfStockText(context, reminder, medicine))
            ReminderType.EXPIRATION_DATE -> {
                add(context.getString(R.string.expiration_date))
                add(context.resources.getStringArray(R.array.expiration_reminder)[reminder.expirationReminderType.ordinal])
            }

            ReminderType.REFILL -> add(context.getString(R.string.refill))
        }
        reminder.instructions?.let { add(it) }
    }.filter { it.isNotEmpty() }

    fun getIntervalTypeSummary(reminder: Reminder): String = intervalWindowText(context, timeFormatter, reminder)

    /** The time of the first reminder of the chain, followed by the delays of the links before [reminder]. */
    private suspend fun linkedReminderString(reminder: Reminder, medicine: Medicine): String {
        val previous = reminderRepository.fetch(reminder.linkedReminderId) ?: return BROKEN_CHAIN_TEXT
        val chain = previous.linkedChain { reminderRepository.fetch(it) }
        val names = (listOfNotNull(chain.first) + chain.links + reminder)
            .map { it.medicineRelId }
            .distinct()
            .associateWith { id -> if (id == medicine.id) medicine.name else medicineRepository.fetch(id)?.name }
        return linkedChainText(
            timeFormatter,
            chain,
            medicineName = { names[it.medicineRelId] },
            followingReminder = reminder,
        ) { context.getString(R.string.linked_reminder_summary, it) }
    }

    private fun timeBasedReminderLines(reminder: Reminder): List<String> = buildList {
        if (reminder.isWeekdayLimited) {
            add(context.getString(R.string.weekday_limited))
        }
        if (reminder.isDayOfMonthLimited) {
            add(context.getString(R.string.day_of_month_limited))
        }
        add(getCyclicReminderString(reminder))
        if (!reminder.isWeekdayLimited && reminder.pauseDays == 0) {
            add(context.getString(R.string.every_day))
        }
    }

    fun getCyclicReminderString(reminder: Reminder): String {
        return if (reminder.pauseDays > 0) context.getString(R.string.cycle_reminder) +
                " " +
                reminder.consecutiveDays +
                "/" +
                reminder.pauseDays +
                ", " +
                firstToLower(context.getString(R.string.cycle_start_date)) +
                " " +
                timeFormatter.daysSinceEpochToDateString(reminder.cycleStartDay.toEpochDay())
        else ""
    }

    private fun firstToLower(string: String): String {
        return string.take(1).lowercase(Locale.getDefault()) + string.substring(1)
    }
}
