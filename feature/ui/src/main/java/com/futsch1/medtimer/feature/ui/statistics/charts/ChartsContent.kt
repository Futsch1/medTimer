package com.futsch1.medtimer.feature.ui.statistics.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.ui.statistics.ChartLine
import com.futsch1.medtimer.feature.ui.statistics.ChartPeriod
import com.futsch1.medtimer.feature.ui.statistics.ChartSample
import com.futsch1.medtimer.feature.ui.statistics.ChartsState
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Scroll
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.LegendItem
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.rememberHorizontalLegend
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun ChartsContent(state: ChartsState) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeSeriesContent(state.timing, symptoms = false, days = state.days, modifier = Modifier.weight(1f))
        if (state.substances.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.tracking_substance_totals), style = MaterialTheme.typography.titleSmall)
                    LazyColumn(Modifier.heightIn(max = 100.dp)) {
                        items(state.substances) { entry ->
                            Text("${entry.substance} · ${MedicineHelper.formatTrackedQuantity(entry.amount)} ${entry.measurementUnit}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimeSeriesContent(samples: List<ChartSample>, symptoms: Boolean, days: Int, modifier: Modifier = Modifier) {
    var period by rememberSaveable { mutableStateOf(ChartPeriod.DAY) }
    val lines = remember(samples, period, symptoms) { chartLines(samples, period, averageDailyValues = symptoms) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (symptoms) R.string.symptom_average else R.string.timing_minutes),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ChartPeriod.DAY to R.string.daily,
                ChartPeriod.WEEK to R.string.weekly,
                ChartPeriod.MONTH to R.string.monthly,
            ).forEach { (value, label) ->
                FilterChip(period == value, { period = value }, { Text(stringResource(label)) })
            }
        }
        if (lines.isEmpty()) {
            Text(stringResource(R.string.chart_no_data))
        } else {
            ProvideVicoTheme(rememberM3VicoTheme()) {
                key(period, days) {
                    HistoryChart(lines, period, days, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun HistoryChart(lines: List<ChartLine>, period: ChartPeriod, days: Int, modifier: Modifier) {
    val colors = lines.map { Color(it.color) }
    val lineStyles = colors.map { color ->
        val fill = Fill(color)
        LineCartesianLayer.rememberLine(
            fill = remember(color) { LineCartesianLayer.LineFill.single(fill) },
            pointProvider = LineCartesianLayer.PointProvider.single(LineCartesianLayer.Point(ShapeComponent(fill, CircleShape), 5.dp)),
        )
    }
    val labelStyle = rememberTextComponent(TextStyle(MaterialTheme.colorScheme.onSurface))
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT) }
    val chart = rememberCartesianChart(
        rememberLineCartesianLayer(lineProvider = LineCartesianLayer.LineProvider.series(lineStyles)),
        startAxis = VerticalAxis.rememberStart(valueFormatter = remember { CartesianValueFormatter.decimal(decimalCount = 1) }),
        bottomAxis = HorizontalAxis.rememberBottom(
            valueFormatter = remember { CartesianValueFormatter { _, x, _ -> LocalDate.ofEpochDay(x.toLong()).format(dateFormatter) } },
            itemPlacer = remember { HorizontalAxis.ItemPlacer.aligned() },
            guideline = null,
        ),
        legend = rememberHorizontalLegend(
            items = {
                lines.forEachIndexed { index, line ->
                    add(LegendItem(ShapeComponent(Fill(colors[index]), CircleShape), labelStyle, line.name))
                }
            },
            padding = Insets(top = 8.dp),
        ),
        getXStep = { _, _, _ -> 1.0 },
    )
    val model = remember(lines) {
        CartesianChartModel(LineCartesianLayerModel.build {
            lines.forEach { line -> series(x = line.points.map { it.day.toEpochDay() }, y = line.points.map { it.value }) }
        })
    }
    val lastDay = lines.maxOf { it.points.last().day.toEpochDay() }
    val visible = when (period) {
        ChartPeriod.DAY -> days.coerceAtLeast(7)
        ChartPeriod.WEEK -> days.coerceAtLeast(56)
        ChartPeriod.MONTH -> days.coerceAtLeast(240)
    }
    val zoom = rememberVicoZoomState(zoomEnabled = true, initialZoom = remember(visible) { Zoom.x(visible.toDouble()) })
    val scroll = rememberVicoScrollState(
        scrollEnabled = true,
        initialScroll = remember(lastDay) { Scroll.Absolute.x(lastDay.toDouble(), bias = 1f) },
    )
    CartesianChartHost(chart, model, modifier = modifier, scrollState = scroll, zoomState = zoom)
}
