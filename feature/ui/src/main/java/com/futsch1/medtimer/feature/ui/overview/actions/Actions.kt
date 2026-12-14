package com.futsch1.medtimer.feature.ui.overview.actions

abstract class Actions {
    abstract suspend fun buttonClicked(visitor: ActionsVisitor)
    abstract fun supportsIntention(intention: Intention): Boolean
    abstract fun buttonFor(intention: Intention): Button

    val visibleButtons: MutableList<Button> by lazy {
        val buttons = mutableListOf<Button>()
        for (intention in Intention.entries) {
            if (supportsIntention(intention)) {
                val button = buttonFor(intention)
                if (!buttons.contains(button)) {
                    buttons.add(button)
                }
            }
        }
        buttons
    }
}
