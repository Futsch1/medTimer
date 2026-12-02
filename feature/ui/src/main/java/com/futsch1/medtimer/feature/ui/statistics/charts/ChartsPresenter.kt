package com.futsch1.medtimer.feature.ui.statistics.charts

import com.futsch1.medtimer.feature.ui.statistics.ChartLine
import com.futsch1.medtimer.feature.ui.statistics.ChartPeriod
import com.futsch1.medtimer.feature.ui.statistics.ChartPoint
import com.futsch1.medtimer.feature.ui.statistics.ChartSample

internal fun chartLines(samples: List<ChartSample>, period: ChartPeriod, averageDailyValues: Boolean): List<ChartLine> {
    val groups = samples.groupBy { it.id }.values.sortedBy { it.first().name }
    val colors = ChartSeriesColors.assign(groups.map { it.first().id }, samples.mapNotNull { sample -> sample.color?.let { sample.id to it } }.toMap())
    return groups.mapIndexed { index, group ->
        val sample = group.first()
        val values = if (averageDailyValues && period != ChartPeriod.DAY) {
            group.groupBy { it.day }.map { (day, rows) -> sample.copy(day = day, value = rows.map { it.value }.average()) }
        } else group
        val points = values.groupBy { period.start(it.day) }.toSortedMap().map { (day, rows) ->
            ChartPoint(day, rows.map { it.value }.average())
        }
        ChartLine(sample.name, colors[index], points)
    }
}
