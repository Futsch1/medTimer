package com.futsch1.medtimer.feature.ui.medicine

import androidx.compose.runtime.Composable
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.feature.ui.calendar.CalendarContent
import com.futsch1.medtimer.feature.ui.calendar.CalendarDayEvent
import com.futsch1.medtimer.feature.ui.event.previewReminderEventContents
import kotlinx.collections.immutable.toImmutableMap
import java.time.LocalDate

@Composable
fun CalendarScreen(viewModel: CalendarScreenViewModel) {
    CalendarScreen(viewModel.state)
}

@Composable
fun CalendarScreen(state: CalendarScreenState) {
    CalendarContent(
        state.eventContent,
        pastMonths = state.pastMonths,
        futureMonths = state.futureMonths
    )
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.now()

    val state = MutableCalendarScreenState().apply {
        eventContent = mapOf(
            today to previewReminderEventContents(),
            today.minusDays(2) to previewReminderEventContents(),
        ).toImmutableMap()
    }
    CalendarScreen(state)
}
