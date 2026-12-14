package com.futsch1.medtimer.core.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class Reminder(
    val id: Int,
    val medicineRelId: Int,
    val time: ReminderTime,
    val createdTime: Instant,
    val consecutiveDays: Int,
    val pauseDays: Int,
    val instructions: String?,
    val cycleStartDay: LocalDate,
    val amount: String,
    val days: List<DayOfWeek>,
    val active: Boolean,
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val activeDaysOfMonth: List<Int>,
    val linkedReminderId: Int,
    val intervalStart: Instant,
    val intervalStartsFromProcessed: Boolean,
    val variableAmount: Boolean,
    val automaticallyTaken: Boolean,
    val intervalStartTimeOfDay: LocalTime,
    val intervalEndTimeOfDay: LocalTime,
    val windowedInterval: Boolean,
    val outOfStockThreshold: Double,
    val outOfStockReminderType: OutOfStockReminderType,
    val expirationReminderType: ExpirationReminderType,
    val notificationImportance: NotificationImportance
) {
    val reminderType: ReminderType
        get() = when {
            linkedReminderId != 0 -> ReminderType.LINKED
            intervalStart != Instant.EPOCH && !windowedInterval -> ReminderType.CONTINUOUS_INTERVAL
            windowedInterval -> ReminderType.WINDOWED_INTERVAL
            outOfStockReminderType != OutOfStockReminderType.OFF -> ReminderType.OUT_OF_STOCK
            expirationReminderType != ExpirationReminderType.OFF -> ReminderType.EXPIRATION_DATE
            else -> ReminderType.TIME_BASED
        }

    enum class OutOfStockReminderType {
        ONCE,
        ALWAYS,
        DAILY,
        OFF
    }

    enum class ExpirationReminderType {
        ONCE,
        DAILY,
        OFF
    }

    enum class NotificationImportance {
        SAME_AS_MEDICINE,
        DEFAULT,
        HIGH,
        HIGH_AND_ALARM
    }

    val isInterval: Boolean
        get() = this.reminderType == ReminderType.CONTINUOUS_INTERVAL || this.reminderType == ReminderType.WINDOWED_INTERVAL

    val isLinkedOrTimeBased: Boolean
        get() = this.reminderType == ReminderType.LINKED || this.reminderType == ReminderType.TIME_BASED

    val isOutOfStockOrExpirationReminder: Boolean
        get() = this.reminderType == ReminderType.OUT_OF_STOCK || this.reminderType == ReminderType.EXPIRATION_DATE

    val usesTimeInMinutes: Boolean
        get() = isLinkedOrTimeBased || this.reminderType == ReminderType.EXPIRATION_DATE || this.outOfStockReminderType == OutOfStockReminderType.DAILY

    /** True when the reminder runs on some weekdays only. No weekdays and all weekdays are no limit. */
    val isWeekdayLimited: Boolean
        get() = days.isNotEmpty() && days.size != DayOfWeek.entries.size

    /** True when the reminder runs on some days of the month only. No days and all 31 days are no limit. */
    val isDayOfMonthLimited: Boolean
        get() = activeDaysOfMonth.isNotEmpty() && activeDaysOfMonth.size != DAYS_IN_LONGEST_MONTH

    /**
     * Follows the links from this reminder up to the first reminder of its chain.
     * [lookup] gets a reminder by its id.
     */
    inline fun linkedChain(lookup: (id: Int) -> Reminder?): LinkedReminderChain {
        val links = mutableListOf<Reminder>()
        var current: Reminder? = this
        while (current != null && current.reminderType == ReminderType.LINKED) {
            links.add(current)
            current = lookup(current.linkedReminderId)
        }
        return LinkedReminderChain(current, links.reversed())
    }

    companion object {
        private const val DAYS_IN_LONGEST_MONTH = 31

        fun default(): Reminder = Reminder(
            id = 0,
            medicineRelId = 0,
            time = ReminderTime(LocalTime.of(8, 0)),
            createdTime = Instant.EPOCH,
            consecutiveDays = 1,
            pauseDays = 0,
            instructions = "",
            cycleStartDay = LocalDate.EPOCH,
            amount = "?",
            days = emptyList(),
            active = true,
            periodStart = LocalDate.EPOCH,
            periodEnd = LocalDate.EPOCH,
            activeDaysOfMonth = emptyList(),
            linkedReminderId = 0,
            intervalStart = Instant.EPOCH,
            intervalStartsFromProcessed = false,
            variableAmount = false,
            automaticallyTaken = false,
            intervalStartTimeOfDay = LocalTime.of(8, 0),
            intervalEndTimeOfDay = LocalTime.of(23, 0),
            windowedInterval = false,
            outOfStockThreshold = 0.0,
            outOfStockReminderType = OutOfStockReminderType.OFF,
            expirationReminderType = ExpirationReminderType.OFF,
            notificationImportance = NotificationImportance.SAME_AS_MEDICINE
        )
    }
}

/**
 * A chain of linked reminders.
 * [first] is the reminder that is not linked, or null when a link points to a missing reminder.
 * [links] are the linked reminders, the one next to [first] first.
 */
data class LinkedReminderChain(val first: Reminder?, val links: List<Reminder>)
