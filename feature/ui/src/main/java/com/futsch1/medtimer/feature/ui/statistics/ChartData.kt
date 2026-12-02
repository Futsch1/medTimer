package com.futsch1.medtimer.feature.ui.statistics

import androidx.compose.runtime.Immutable
import com.futsch1.medtimer.core.domain.model.SubstanceAmount
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ChartPeriod {
    DAY, WEEK, MONTH;

    fun start(day: LocalDate): LocalDate = when (this) {
        DAY -> day
        WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> day.withDayOfMonth(1)
    }
}

data class ChartSample(val id: String, val name: String, val day: LocalDate, val value: Double, val color: Int? = null)
data class ChartPoint(val day: LocalDate, val value: Double)
data class ChartLine(val name: String, val color: Int, val points: List<ChartPoint>)

@Immutable
data class ChartsState(
    val timing: List<ChartSample>,
    val days: Int,
    val substances: List<SubstanceAmount>,
)
