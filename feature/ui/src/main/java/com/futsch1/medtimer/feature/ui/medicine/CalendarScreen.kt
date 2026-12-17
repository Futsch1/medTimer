package com.futsch1.medtimer.feature.ui.medicine

import androidx.compose.runtime.Composable
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.feature.ui.calendar.CalendarContent
import com.futsch1.medtimer.feature.ui.calendar.CalendarDayEvent
import kotlinx.collections.immutable.toImmutableMap
import java.time.LocalDate

@Composable
fun CalendarScreen(viewModel: CalendarScreenViewModel) {
    CalendarScreen(viewModel.state)
}

@Composable
fun CalendarScreen(state: CalendarScreenState) {
    CalendarContent(
        state.calendarDayEvents,
        pastMonths = state.pastMonths,
        futureMonths = state.futureMonths
    )
}

@MedTimerPreview
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.now()

    val state = MutableCalendarScreenState().apply {
        calendarDayEvents = mapOf(
            today to listOf(
                CalendarDayEvent(today.atTime(8, 0), "1 tablet", "Vitamin X 500 mg", CalendarDayEvent.Status.TAKEN),
            ),
            today.minusDays(2) to listOf(
                CalendarDayEvent(
                    today.minusDays(2).atTime(20, 0),
                    "2 ml",
                    "Medicine A",
                    CalendarDayEvent.Status.SKIPPED
                ),
            ),
        ).toImmutableMap()
    }
    CalendarScreen(state)
}
