package com.futsch1.medtimer.feature.ui.calendar

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.event.EventContent
import com.futsch1.medtimer.feature.ui.event.PREVIEW_EVENT_DATE
import com.futsch1.medtimer.feature.ui.event.ReminderEventContent
import com.futsch1.medtimer.feature.ui.event.previewReminderEventContents
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object CalendarTestTags {
    const val DAY_EVENTS = "calendar_day_events"
}

@Composable
fun DayEventsCard(
    date: LocalDate,
    events: List<ReminderEventContent>,
    modifier: Modifier = Modifier,
) {
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag(CalendarTestTags.DAY_EVENTS),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = date.format(dateFormatter),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            if (events.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_reminders),
                    style = MaterialTheme.typography.bodySmall
                )
                return@Column
            }
            events.forEach { event ->
                // A divider before every row, including the first, separates the date title from the
                // events and the events from each other — matching the legacy calendar's per-row divider.
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                EventContent(
                    content = event,
                    showStatusIcon = true
                )
            }
        }
    }
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun DayEventsCardPreview() {
    MedTimerTheme {
        Surface {
            DayEventsCard(
                date = PREVIEW_EVENT_DATE,
                events = previewReminderEventContents()
            )
        }
    }
}
