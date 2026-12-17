package com.futsch1.medtimer.feature.reminders.api.scheduling

import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

class WindowedIntervalScheduling(
    reminder: Reminder,
    reminderEventList: List<ReminderEvent>,
    timeAccess: TimeAccess
) : IntervalScheduling(reminder, reminderEventList, timeAccess) {
    override fun getNextScheduledTime(): Instant? {
        return adjustToPeriod(getNextScheduledTimeInternal())
    }

    class Interval(reminder: Reminder, private val date: LocalDate, private val timeAccess: TimeAccess) {
        val startInstant: Instant
        val endInstant: Instant
        val isOvernightInterval: Boolean = reminder.intervalStartTimeOfDay > reminder.intervalEndTimeOfDay

        init {
            startInstant = calcInstant(reminder.intervalStartTimeOfDay)
            if (!isOvernightInterval) {
                endInstant = calcInstant(reminder.intervalEndTimeOfDay)
            } else {
                endInstant = calcInstant(reminder.intervalEndTimeOfDay).plus(1, ChronoUnit.DAYS)
            }
        }


        fun isInInterval(instant: Instant): Boolean {
            return instant in startInstant..endInstant
        }

        private fun calcInstant(localTime: LocalTime): Instant {
            val dateTime = date.atTime(localTime)
            return dateTime.toInstant(timeAccess.systemZone().rules.getOffset(dateTime))
        }
    }

    fun getNextScheduledTimeInternal(): Instant? {
        val lastReminderEvent: ReminderEvent? =
            findLastReminderEvent()
        return if (lastReminderEvent != null) {
            getNextWindowedIntervalTimeFromReminderEvent(lastReminderEvent)
        } else {
            getStartInstant(timeAccess.localDate())
        }
    }

    private fun getStartInstant(date: LocalDate): Instant {
        val interval = Interval(reminder, date, timeAccess)
        val createdInstant = reminder.createdTime
        return if (interval.startInstant.isAfter(createdInstant)) {
            interval.startInstant
        } else {
            interval.startInstant.plus(1, ChronoUnit.DAYS)
        }
    }

    private fun getNextWindowedIntervalTimeFromReminderEvent(lastReminderEvent: ReminderEvent): Instant? {
        val lastRemindedInstant = lastReminderEvent.remindedTimestamp
        val nextTime = getNextIntervalTimeFromReminderEvent(lastReminderEvent) ?: return null

        val interval = Interval(reminder, timeAccess.localDate(), timeAccess)
        val previousInterval = Interval(reminder, timeAccess.localDate().minusDays(1), timeAccess)

        return scheduleForIntervals(lastRemindedInstant, nextTime, interval, previousInterval)
            ?: scheduleAfterFutureWindow(lastRemindedInstant, nextTime)
    }

    private fun scheduleForIntervals(
        lastRemindedInstant: Instant,
        nextTime: Instant,
        interval: Interval,
        previousInterval: Interval
    ): Instant? {
        return when {
            // If the last reminder was raised in the last interval and the next time is also in the last interval, use it
            previousInterval.isInInterval(lastRemindedInstant) && previousInterval.isInInterval(nextTime) -> nextTime
            // If the last reminder was before the current interval started, start on the interval start
            lastRemindedInstant.isBefore(interval.startInstant) -> interval.startInstant
            // The last reminder is in the current interval: advance within it or move to the next day
            interval.isInInterval(lastRemindedInstant) ->
                if (interval.isInInterval(nextTime)) nextTime else interval.startInstant.plus(1, ChronoUnit.DAYS)
            // The last reminder is already past the current interval (e.g. weekend mode, reschedule, or edited timestamp)
            else -> null
        }
    }

    private fun scheduleAfterFutureWindow(lastRemindedInstant: Instant, nextTime: Instant): Instant {
        val eventDate = lastRemindedInstant.atZone(timeAccess.systemZone()).toLocalDate()
        val eventInterval = Interval(reminder, eventDate, timeAccess)
        val eventPreviousInterval = Interval(reminder, eventDate.minusDays(1), timeAccess)
        return scheduleForIntervals(lastRemindedInstant, nextTime, eventInterval, eventPreviousInterval)
            ?: eventInterval.startInstant.plus(1, ChronoUnit.DAYS)
    }
}
