package com.futsch1.medtimer.feature.ui.statistics.charts

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.feature.ui.statistics.ChartSample
import com.futsch1.medtimer.feature.ui.statistics.ChartsState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ChartsContentLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `timing chart renders a single observation and changes aggregation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            MedTimerTheme {
                ChartsContent(ChartsState(listOf(ChartSample("1", "Medicine A", LocalDate.of(2026, 1, 25), -5.0)), 7, emptyList()))
            }
        }
        compose.onNodeWithText(context.getString(R.string.timing_minutes)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.weekly)).performClick()
        compose.onNodeWithText(context.getString(R.string.monthly)).performClick()
    }
}
