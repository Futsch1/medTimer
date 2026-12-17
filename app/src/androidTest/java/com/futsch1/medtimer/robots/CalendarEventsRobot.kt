package com.futsch1.medtimer.robots

import androidx.compose.ui.test.hasText
import com.futsch1.medtimer.feature.ui.calendar.CalendarTestTags

/** Assertions for the shared calendar day-events display. */
class CalendarEventsRobot(ui: ComposeUi) {

    private val dayEvents = ui.scope(CalendarTestTags.DAY_EVENTS)

    fun assertDayEventsContain(substring: String) {
        val eventText = hasText(substring, substring = true)
        dayEvents.await { dayEvents.exists(eventText) }
    }

    fun assertNoDayEventContains(substring: String) {
        val eventText = hasText(substring, substring = true)
        dayEvents.self().assertExists()
        dayEvents.waitForIdle()
        dayEvents.await { !dayEvents.exists(eventText) }
    }
}
