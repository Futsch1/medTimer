package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.ReminderEventBase
import com.futsch1.medtimer.feature.ui.event.SimulatedReminderEvent

class ActionsFactory {
    fun createActions(event: ReminderEventBase): Actions? {
        return when (event) {
            is PastReminderEvent -> ReminderEventActions(event)
            is SimulatedReminderEvent -> ScheduledReminderActions(event)
            else -> null
        }
    }
}