package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent

class MultipleActions(
    val events: List<OverviewEvent>
) : Actions() {

    val allActions = events.mapNotNull { ActionsFactory().createActions(it) }
    override suspend fun buttonClicked(visitor: ActionsVisitor) {
        for (action in allActions) {
            action.buttonClicked(visitor)
        }
    }

    override fun supportsIntention(intention: Intention): Boolean {
        return (allActions.any { it.supportsIntention(intention) })
    }

    override fun buttonFor(intention: Intention): Button {
        return when (intention) {
            Intention.CONFIRM -> if (allActions.map { it.visibleButtons.contains(Button.TAKEN) }
                    .any()) Button.TAKEN else Button.ACKNOWLEDGED

            Intention.SKIP -> Button.SKIPPED
            Intention.RESCHEDULE -> Button.RESCHEDULE
            Intention.SET_TIME -> Button.TAKEN_AT
            Intention.RERAISE -> Button.RERAISE
            Intention.DELETE -> Button.DELETE
        }
    }
}