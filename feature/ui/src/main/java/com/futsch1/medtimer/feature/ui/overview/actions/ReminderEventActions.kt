package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.feature.ui.event.PastReminderEvent
import com.futsch1.medtimer.feature.ui.event.ReminderEventState

class ReminderEventActions(
    val event: PastReminderEvent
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

fun PastReminderEvent.isStockEvent(): Boolean {
    return reminderEvent.reminderType in setOf(
        ReminderType.OUT_OF_STOCK, ReminderType.EXPIRATION_DATE, ReminderType.REFILL
    )
}

fun PastReminderEvent.supportsIntention(intention: Intention): Boolean {
    return if (isStockEvent()) {
        when (intention) {
            Intention.CONFIRM -> state == ReminderEventState.RAISED
            Intention.DELETE -> state != ReminderEventState.RAISED
            else -> false
        }
    } else {
        when (intention) {
            Intention.CONFIRM -> state != ReminderEventState.TAKEN
            Intention.SKIP -> state != ReminderEventState.SKIPPED && !cannotBeSkipped
            Intention.RESCHEDULE -> state == ReminderEventState.RAISED || state == ReminderEventState.PENDING
            Intention.SET_TIME -> true
            Intention.RERAISE -> state != ReminderEventState.RAISED && state != ReminderEventState.PENDING && reminderId != -1
            Intention.DELETE -> state != ReminderEventState.RAISED && state != ReminderEventState.PENDING
        }
    }
}
