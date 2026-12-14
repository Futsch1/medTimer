package com.futsch1.medtimer.feature.ui.overview.actions

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The doses of one Taken at action, in screen order, waiting for the time the user really took them. One picked
 * time applies to all of them.
 */
class TakenTimeRequest(val events: List<VisitedEvent>) {
    init {
        require(events.isNotEmpty())
    }
}

/** The instant of [time] on [date], or null when that instant lies after [now]. */
internal fun takenTimeOrNull(date: LocalDate, time: LocalTime, zone: ZoneId, now: Instant): Instant? =
    date.atTime(time).atZone(zone).toInstant().takeIf { it <= now }
