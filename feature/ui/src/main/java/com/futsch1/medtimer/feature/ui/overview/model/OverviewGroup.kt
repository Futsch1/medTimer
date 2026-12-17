package com.futsch1.medtimer.feature.ui.overview.model

import com.futsch1.medtimer.feature.reminders.api.scheduling.groupBySameTime
import com.futsch1.medtimer.feature.ui.event.ReminderEventBase
import com.futsch1.medtimer.feature.ui.event.ReminderEventState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toPersistentList

/** The events of one day that share one reminder time, shown as one card. */
data class OverviewGroup(val timestamp: Long, val events: ImmutableList<ReminderEventBase>)

/** Taken or skipped: nothing is left to do for the event. */
val ReminderEventState.isResolved: Boolean get() = this == ReminderEventState.TAKEN || this == ReminderEventState.SKIPPED

/**
 * The order of the overview events: by reminder time, then by reminder, so that a row keeps its slot
 * in its group when it goes from scheduled to raised or resolved. The stable key only breaks ties
 * between two events of the same reminder at the same time.
 */
internal val reminderEventBaseOrder: Comparator<ReminderEventBase> =
    compareBy<ReminderEventBase> { it.timestamp }.thenBy { it.reminderId }.thenBy { it.stableKey }

/**
 * Groups the already sorted [events] by their reminder time. Without [groupByReminderTime] every
 * event forms its own group.
 */
fun groupOverviewEvents(events: List<ReminderEventBase>, groupByReminderTime: Boolean): ImmutableList<OverviewGroup> {
    val groups = if (groupByReminderTime) groupBySameTime(events) { it.timestamp } else events.map(::listOf)
    return groups.map { OverviewGroup(it.first().timestamp, it.toPersistentList()) }.toPersistentList()
}
