package com.futsch1.medtimer.feature.reminders.api.scheduling

import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import java.time.Instant
import java.time.LocalDate
import kotlin.math.ceil

open class IntervalScheduling(
    reminder: Reminder,
    reminderEventList: List<ReminderEvent>,
    timeAccess: TimeAccess
) : SchedulingBase(reminder, reminderEventList, timeAccess) {

    override fun getNextScheduledTime(): Instant? {
        return adjustToPeriod(adjustToToday(getNextScheduledTimeInternal()))
    }

    private fun getNextScheduledTimeInternal(): Instant? {
        val lastReminderEvent: ReminderEvent? =
            findLastReminderEvent()
        return if (lastReminderEvent != null) {
            getNextIntervalTimeFromReminderEvent(lastReminderEvent)
        } else {
            reminder.intervalStart
        }
    }

    protected fun getNextIntervalTimeFromReminderEvent(lastReminderEvent: ReminderEvent): Instant? {
        if (reminder.time.seconds <= 0) {
            return null
        }
        val instant =
            if (reminder.intervalStartsFromProcessed) {
                val processedTimestamp = lastReminderEvent.processedTimestamp
                if (processedTimestamp != Instant.EPOCH) {
                    // Edited timestamps can be out of order; don't schedule before this event's reminded time.
                    if (processedTimestamp.plusSeconds(reminder.time.seconds) > lastReminderEvent.remindedTimestamp) {
                        processedTimestamp
                    } else {
                        lastReminderEvent.remindedTimestamp
                    }
                } else null
            } else {
                lastReminderEvent.remindedTimestamp
            }
        return instant?.plusSeconds(reminder.time.seconds)
    }

    protected fun adjustToToday(instant: Instant?): Instant? {
        var adjustedInstant = instant
        if (instant != null) {
            // If the interval has been missed several times, do not re-raise the interval for all the past,
            // limit to the first interval today.
            val today = timeAccess.localDate().atStartOfDay()
            val todayInstant = today.toInstant(timeAccess.systemZone().rules.getOffset(today))
            if (instant.isBefore(todayInstant)) {
                // First interval that is triggered today
                val deltaMinutes: Long = (todayInstant.epochSecond - instant.epochSecond) / 60L
                val numIntervals = ceil(deltaMinutes.toDouble() / (reminder.time.minutes)).toLong()
                adjustedInstant = instant.plusSeconds(numIntervals * reminder.time.seconds)
            }
        }
        return adjustedInstant
    }

    protected fun adjustToPeriod(instant: Instant?): Instant? {
        var adjustedInstant = instant
        if (instant != null) {
            val instantDay = instant.atZone(timeAccess.systemZone()).toLocalDate()
            if (reminder.periodStart != LocalDate.EPOCH && instantDay < reminder.periodStart) {
                val instantTimeOfDay = instant.atZone(timeAccess.systemZone()).toLocalTime()
                val periodStartLocalDateTime = reminder.periodStart.atTime(instantTimeOfDay)
                adjustedInstant =
                    periodStartLocalDateTime.toInstant(timeAccess.systemZone().rules.getOffset(periodStartLocalDateTime))
            }

            if (reminder.periodEnd != LocalDate.EPOCH && instantDay > reminder.periodEnd) {
                adjustedInstant = null
            }
        }

        return adjustedInstant
    }
}
