package com.futsch1.medtimer.feature.ui.overview

import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class ReminderDetails(
    val type: ReminderType,
    val isActive: Boolean,
    val instructions: String?,
    val schedule: ReminderSchedule,
)

sealed interface ReminderSchedule {
    data class Interval(val everyMinutes: Int, val window: IntervalWindow) : ReminderSchedule

    data class TimeBased(
        /** Empty when the reminder runs on every weekday. */
        val weekdays: List<DayOfWeek>,
        val daysOfMonthLimited: Boolean,
        val cycle: Cycle?,
    ) : ReminderSchedule

    /**
     * [baseTime] is the time of the first reminder in the chain.
     * [baseTime] is null when the chain is broken.
     */
    data class Linked(val baseTime: LocalTime?, val delays: List<Duration>) : ReminderSchedule

    data class OutOfStock(
        val frequency: Reminder.OutOfStockReminderType,
        val threshold: Double,
        val unit: String
    ) : ReminderSchedule

    data class Expiration(val frequency: Reminder.ExpirationReminderType) : ReminderSchedule

    data object Refill : ReminderSchedule
}

sealed interface IntervalWindow {
    data class Continuous(val start: Instant) : IntervalWindow
    data class Daily(val start: LocalTime, val end: LocalTime) : IntervalWindow
}

data class Cycle(val consecutiveDays: Int, val pauseDays: Int, val start: LocalDate)
