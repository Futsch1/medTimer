package com.futsch1.medtimer.feature.ui.calendar

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.getIcon
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.formatDuration
import com.futsch1.medtimer.feature.ui.overview.EventContent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEventContent
import com.futsch1.medtimer.feature.ui.overview.model.OverviewState
import com.futsch1.medtimer.feature.ui.overview.model.StockChange
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object CalendarTestTags {
    const val DAY_EVENTS = "calendar_day_events"
}

@Composable
fun DayEventsCard(
    date: LocalDate,
    events: List<OverviewEventContent>,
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

private val PREVIEW_DATE = LocalDate.of(2026, 5, 28)
private val PREVIEW_TIME: Instant = PREVIEW_DATE.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()

internal fun getPreviewEvents(): List<OverviewEventContent> {
    return listOf(
        OverviewEventContent(
            state = OverviewState.TAKEN,
            reminderType = ReminderType.CONTINUOUS_INTERVAL,
            time = PREVIEW_TIME,
            medicineName = "Ibuprofen",
            dose = "",
            useRelativeTime = true,
            takenTime = PREVIEW_TIME.plus(Duration.ofMinutes(42)),
        ),
        OverviewEventContent(
            state = OverviewState.TAKEN,
            reminderType = ReminderType.TIME_BASED,
            time = PREVIEW_TIME,
            medicineName = "Vitamin D + Vitamin C + Vitamin E",
            dose = "1 tablet",
            takenTime = PREVIEW_TIME.plus(Duration.ofMinutes(42)),
            interval = Duration.ofMinutes(150),
        ),
        OverviewEventContent(
            state = OverviewState.TAKEN,
            reminderType = ReminderType.CONTINUOUS_INTERVAL,
            time = PREVIEW_TIME,
            medicineName = "Paracetamol",
            dose = "500 mg",
            stock = StockChange(before = 12.0, after = 11.0, unit = "pcs"),
        ),
        OverviewEventContent(
            state = OverviewState.SKIPPED,
            reminderType = ReminderType.EXPIRATION_DATE,
            time = PREVIEW_TIME,
            medicineName = "Amoxicillin",
            dose = "250 mg",
            expirationDate = LocalDate.of(2026, 12, 1),
        ),
    )
}

@MedTimerPreview
@Composable
private fun DayEventsCardPreview() {
    MedTimerTheme {
        Surface {
            DayEventsCard(
                date = PREVIEW_DATE,
                events = getPreviewEvents()
            )
        }
    }
}
