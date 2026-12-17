package com.futsch1.medtimer.feature.ui.overview

import com.futsch1.medtimer.core.domain.model.OverviewFilter
import com.futsch1.medtimer.feature.ui.event.ReminderEventState
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverviewFilterVisibilityTest {

    @Test
    fun `lists every event when no filter is checked`() {
        ReminderEventState.entries.forEach { assertTrue(isListedWithFilters(it, emptySet()), "$it") }
    }

    @Test
    fun `lists a raised or location event only with the raised filter`() {
        assertTrue(isListedWithFilters(ReminderEventState.RAISED, setOf(OverviewFilter.RAISED)))
        assertTrue(isListedWithFilters(ReminderEventState.LOCATION, setOf(OverviewFilter.RAISED)))
        assertFalse(isListedWithFilters(ReminderEventState.RAISED, setOf(OverviewFilter.TAKEN, OverviewFilter.SKIPPED)))
    }

    @Test
    fun `maps pending, taken and skipped events to their filters`() {
        assertTrue(isListedWithFilters(ReminderEventState.PENDING, setOf(OverviewFilter.SCHEDULED)))
        assertTrue(isListedWithFilters(ReminderEventState.TAKEN, setOf(OverviewFilter.TAKEN)))
        assertTrue(isListedWithFilters(ReminderEventState.SKIPPED, setOf(OverviewFilter.SKIPPED)))
        assertFalse(isListedWithFilters(ReminderEventState.TAKEN, setOf(OverviewFilter.SCHEDULED)))
    }
}
