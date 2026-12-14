package com.futsch1.medtimer.feature.ui.overview.actions

import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent

class MultipleActions(
    val events: List<OverviewEvent>
) : Actions {

    val allActions = events.map { ActionsFactory().createActions(it) }
    override suspend fun buttonClicked(visitor: ActionsVisitor) {
        for (action in allActions) {
            action?.buttonClicked(visitor)
        }
    }

    override val visibleButtons: MutableList<Button> = mutableListOf()

    init {
        for (action in allActions) {
            for (button in Button.entries) {
                if (action?.visibleButtons?.contains(button) == true && !visibleButtons.contains(button)) {
                    visibleButtons.add(button)
                }
            }
        }
        if (Button.ACKNOWLEDGED in visibleButtons && Button.TAKEN in visibleButtons) {
            visibleButtons.remove(Button.ACKNOWLEDGED)
        }
        if (Button.RESCHEDULE in visibleButtons && Button.RERAISE in visibleButtons) {
            visibleButtons.remove(Button.RERAISE)
        }
    }
}