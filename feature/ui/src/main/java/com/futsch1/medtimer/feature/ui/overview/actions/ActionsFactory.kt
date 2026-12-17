package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent

class ActionsFactory {
    fun createActions(event: OverviewEvent): Actions? {
        return when (event) {
            is PastReminderEvent -> ReminderEventActions(event)
            is SimulatedReminderEvent -> ScheduledReminderActions(event)
            else -> null
        }
    }
}