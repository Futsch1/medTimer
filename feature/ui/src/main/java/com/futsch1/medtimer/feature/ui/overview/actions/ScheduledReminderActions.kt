package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.feature.ui.overview.model.SimulatedReminderEvent

class ScheduledReminderActions(
    val event: SimulatedReminderEvent
) : Actions() {


    override suspend fun buttonClicked(visitor: ActionsVisitor) {
        visitor.visit(event)
    }

    override fun supportsIntention(intention: Intention): Boolean {
        return event.supportsIntention(intention)
    }

    override fun buttonFor(intention: Intention): Button {
        return when (intention) {
            Intention.CONFIRM -> if (event.isStockEvent()) Button.ACKNOWLEDGED else Button.TAKEN
            Intention.SKIP -> Button.SKIPPED
            Intention.RESCHEDULE -> Button.RESCHEDULE
            Intention.SET_TIME -> Button.TAKEN_AT
            Intention.RERAISE -> Button.RERAISE
            Intention.DELETE -> Button.DELETE
        }
    }
}

fun SimulatedReminderEvent.isStockEvent(): Boolean {
    return scheduledReminder.reminder.isOutOfStockOrExpirationReminder
}

fun SimulatedReminderEvent.supportsIntention(intention: Intention): Boolean {
    return when (intention) {
        Intention.CONFIRM -> true
        Intention.SKIP -> !cannotBeSkipped && !isStockEvent()
        Intention.RESCHEDULE -> true
        Intention.SET_TIME -> !isStockEvent()
        Intention.RERAISE -> false
        Intention.DELETE -> false
    }
}
