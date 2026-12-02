package com.futsch1.medtimer.feature.ui.stocks

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.MedTimerTopAppBar
import java.text.NumberFormat

@Composable
internal fun StocksScreen(
    forecasts: List<StockForecast>?,
    onRefill: (Int) -> Unit,
    onConfigureRefill: (Int) -> Unit,
    onCreateReminder: (Medicine) -> Unit,
    onEnableReminder: (Int) -> Unit,
) {
    var selectedMedicineId by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize()) {
        MedTimerTopAppBar(title = stringResource(R.string.tab_stocks))
        when {
            forecasts == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            forecasts.isEmpty() -> Text(stringResource(R.string.stocks_empty), Modifier.padding(16.dp))
            else -> StockTable(forecasts, onMedicineSelected = { selectedMedicineId = it })
        }
    }

    val medicine = forecasts?.firstOrNull { it.medicine.id == selectedMedicineId }?.medicine
    if (medicine != null) {
        StockActionsDialog(
            medicine = medicine,
            onRefill = {
                selectedMedicineId = null
                onRefill(medicine.id)
            },
            onConfigureRefill = {
                selectedMedicineId = null
                onConfigureRefill(medicine.id)
            },
            onCreateReminder = {
                selectedMedicineId = null
                onCreateReminder(medicine)
            },
            onEnableReminder = {
                selectedMedicineId = null
                onEnableReminder(medicine.id)
            },
            onDismiss = { selectedMedicineId = null },
        )
    }
}

@Composable
private fun StockTable(forecasts: List<StockForecast>, onMedicineSelected: (Int) -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = forecasts.mapIndexed { index, forecast ->
        forecast.daysRemaining?.takeIf { it > 0 }?.let {
            Color.hsl((index * 137.5f) % 360f, 0.72f, if (dark) 0.68f else 0.36f)
        }
    }
    LazyColumn(Modifier.fillMaxWidth()) {
        if (colors.any { it != null }) {
            item { StockChart(forecasts.map { it.daysRemaining }.zip(colors)) }
        }
        stickyHeader {
            StockGridRow(Modifier.background(MaterialTheme.colorScheme.surface)) {
                val style = MaterialTheme.typography.labelLarge
                Text(stringResource(R.string.medicine), Modifier.weight(1.3f), style = style)
                Text(stringResource(R.string.remaining_stock), Modifier.weight(1f), style = style)
                Text(stringResource(R.string.stocks_per_day), Modifier.weight(1f), style = style)
                Text(stringResource(R.string.stocks_time_left), Modifier.weight(1f), style = style)
            }
            HorizontalDivider()
        }
        itemsIndexed(forecasts, key = { _, forecast -> forecast.medicine.id }) { index, forecast ->
            StockGridRow(Modifier.clickable(role = Role.Button) { onMedicineSelected(forecast.medicine.id) }) {
                Row(Modifier.weight(1.3f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    colors[index]?.let { Box(Modifier.size(8.dp).background(it, CircleShape)) }
                    Text(forecast.medicine.name)
                }
                Text(
                    forecast.quantity?.let { formatQuantity(it, forecast) } ?: stringResource(R.string.stocks_untracked),
                    Modifier.weight(1f),
                )
                Text(
                    forecast.dailyUse?.let { MedicineHelper.formatAmount(it, forecast.unit) } ?: stringResource(R.string.stocks_unknown),
                    Modifier.weight(1f),
                )
                val timeLeft = when (val days = forecast.daysRemaining) {
                    null -> stringResource(R.string.stocks_unknown)
                    0.0 -> stringResource(R.string.stocks_depleted)
                    else -> stringResource(R.string.stocks_days_value, NumberFormat.getIntegerInstance().format(days))
                }
                Text(timeLeft, Modifier.weight(1f))
            }
            HorizontalDivider()
        }
    }
}

private fun formatQuantity(amount: Double, forecast: StockForecast): String =
    if (forecast.medicine.tracking == null) MedicineHelper.formatAmount(amount, forecast.unit)
    else MedicineHelper.formatTrackedQuantity(amount, forecast.unit)

@Composable
private fun StockGridRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun StockChart(series: List<Pair<Double?, Color?>>) {
    val description = stringResource(R.string.stocks_chart_description)
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.stocks_chart_title), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val percent = NumberFormat.getPercentInstance()
            Column(Modifier.height(116.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Text(percent.format(1), style = MaterialTheme.typography.labelSmall)
                Text(percent.format(0), style = MaterialTheme.typography.labelSmall)
            }
            Canvas(Modifier.weight(1f).height(116.dp).semantics { contentDescription = description }) {
                val width = size.width
                val height = size.height
                val inset = 6.dp.toPx()
                for (fraction in listOf(0f, 0.5f, 1f)) {
                    val y = inset + (height - 2 * inset) * fraction
                    drawLine(grid, Offset(0f, y), Offset(width, y), 1.dp.toPx())
                }
                for ((days, color) in series) {
                    if (days == null || color == null) continue
                    val elapsed = days.coerceAtMost(STOCK_FORECAST_DAYS.toDouble())
                    val endX = width * (elapsed / STOCK_FORECAST_DAYS).toFloat()
                    val endY = inset + (height - 2 * inset) * (elapsed / days).toFloat()
                    drawLine(color, Offset(0f, inset), Offset(endX, endY), 2.dp.toPx())
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.stocks_today), style = MaterialTheme.typography.labelMedium)
            Text(
                stringResource(R.string.stocks_days_value, STOCK_FORECAST_DAYS.toString()),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
