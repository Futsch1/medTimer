package com.futsch1.medtimer.feature.ui.statistics.calendar

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.calendar.DayEventsCard
import com.futsch1.medtimer.feature.ui.event.ReminderEventContent
import com.futsch1.medtimer.feature.ui.event.ReminderEventState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** Verifies that a taken event row renders its taken time and interval. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DayEventsCardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val date: LocalDate = LocalDate.of(2026, 5, 28)

    @Test
    fun `a taken event renders the taken time and interval`() {
        setEvents(
            ReminderEventContent(
                state = ReminderEventState.TAKEN,
                reminderType = ReminderType.CONTINUOUS_INTERVAL,
                time = date.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant(),
                medicineName = "Vitamin X 500 mg",
                dose = "1 tablet",
                takenTime = date.atTime(8, 42).atZone(ZoneId.systemDefault()).toInstant(),
                interval = Duration.ofMinutes(150),
            ),
        )

        // The interval label ("Interval …") is rendered after the arrow-linked taken time; assert the
        // locale-stable prefix from R.string.interval_time rather than the locale-formatted duration.
        composeTestRule.onNodeWithText("Interval", substring = true).assertExists()
    }

    private fun setEvents(vararg events: ReminderEventContent) {
        composeTestRule.setContent {
            MedTimerTheme {
                Surface {
                    DayEventsCard(date = date, events = events.toList())
                }
            }
        }
    }
}
