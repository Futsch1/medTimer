package com.futsch1.medtimer.feature.ui.stocks

import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.common.helpers.DoseUnitComparator
import com.futsch1.medtimer.core.common.helpers.inventoryAmount
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal const val STOCK_FORECAST_DAYS = 28L
private const val SECONDS_PER_DAY = 86_400.0

internal data class StockForecast(
    val medicine: Medicine,
    val quantity: Double?,
    val unit: String,
    val dailyUse: Double?,
) {
    val daysRemaining: Double?
        get() = when {
            quantity == 0.0 -> 0.0
            quantity != null && dailyUse != null && dailyUse > 0.0 -> (quantity / dailyUse).takeIf(Double::isFinite)
            else -> null
        }
}

internal fun stockForecasts(
    medicines: List<Medicine>,
    simulatedReminders: List<SimulatedReminder>,
    takenEvents: List<ReminderEvent>,
    simulatedThrough: LocalDate,
    now: Instant,
    zone: ZoneId,
): List<StockForecast> {
    val endDay = now.atZone(zone).toLocalDate().plusDays(STOCK_FORECAST_DAYS)
    val end = endDay.atStartOfDay(zone).toInstant()
    val days = Duration.between(now, end).seconds / SECONDS_PER_DAY
    val historyStart = now.minus(Duration.ofDays(STOCK_FORECAST_DAYS))
    val upcoming = simulatedReminders.asSequence().map { it.scheduledReminder }
        .filter { it.timestamp >= now && it.timestamp < end }
        .groupBy { it.medicine.id }
    val history = takenEvents.filter { event ->
        val takenAt = event.processedTimestamp.takeUnless { it == Instant.EPOCH } ?: event.remindedTimestamp
        event.status == ReminderEvent.ReminderStatus.TAKEN &&
            event.reminderType != ReminderType.OUT_OF_STOCK && event.reminderType != ReminderType.EXPIRATION_DATE &&
            takenAt >= historyStart && takenAt <= now
    }.groupBy { it.reminderId }

    return medicines.map { medicine ->
        val reminders = medicine.reminders.filter { it.active && !it.isOutOfStockOrExpirationReminder }.associateBy { it.id }
        val counts = upcoming[medicine.id].orEmpty().asSequence().filter { it.reminder.id in reminders }
            .groupingBy { it.reminder.id }.eachCount()
        val tracking = medicine.tracking
        val stockUnit = tracking?.displayUnit ?: DoseAmountParser.summarize(reminders.values.map { it.amount }).unit
        val stockKnown = medicine.isStockManagementActive() || medicine.refillSize > 0 ||
            medicine.reminders.any { reminder -> history[reminder.id].orEmpty().any { it.stockBefore >= 0.0 } }
        val quantity = medicine.amount.takeIf { stockKnown && it.isFinite() && it >= 0.0 }
        val usage = when {
            quantity == null || simulatedThrough < endDay || stockUnit == null -> null
            tracking != null -> {
                val total = forecastTotal(counts) { id ->
                    val reminder = reminders.getValue(id)
                    reminder.doseUnits ?: if (reminder.variableAmount) {
                        history[id].orEmpty().mapNotNull { it.inventoryAmount(tracking) }.average()
                    } else null
                }
                total?.let { ForecastUsage(tracking.displayAmount(it), tracking.displayUnit) }
            }
            else -> {
                val amounts = reminders.mapValues { (id, reminder) ->
                    val configuredAmount = DoseAmountParser.parseAmount(reminder.amount)
                    if (configuredAmount?.isFinite() == true || !reminder.variableAmount) listOf(reminder.amount)
                    else history[id].orEmpty().map { it.amount }
                }
                forecastUsage(counts, amounts)?.takeIf {
                    stockUnit.isEmpty() || DoseUnitComparator.compare(stockUnit, it.unit) != null
                }
            }
        }
        StockForecast(
            medicine = medicine,
            quantity = quantity?.let { tracking?.displayAmount(it) ?: it }?.takeIf(Double::isFinite),
            unit = stockUnit.orEmpty().ifEmpty { usage?.unit.orEmpty() },
            dailyUse = usage?.let { it.total / days }?.takeIf(Double::isFinite),
        )
    }
}

private fun forecastTotal(counts: Map<Int, Int>, amount: (Int) -> Double?): Double? {
    if (counts.isEmpty()) return null
    var total = 0.0
    for ((id, count) in counts) {
        val quantity = amount(id)?.takeIf(Double::isFinite) ?: return null
        total += quantity * count
    }
    return total.takeIf(Double::isFinite)
}

private data class ForecastUsage(val total: Double, val unit: String)

private fun forecastUsage(counts: Map<Int, Int>, amountsByReminder: Map<Int, List<String>>): ForecastUsage? {
    if (counts.isEmpty()) return null
    var total = 0.0
    val usedAmounts = mutableListOf<String>()
    for ((id, count) in counts) {
        val samples = amountsByReminder.getValue(id)
            .mapNotNull { text -> DoseAmountParser.parseAmount(text)?.takeIf(Double::isFinite)?.let { text to it } }
        if (samples.isEmpty()) return null
        total += samples.map { it.second }.average() * count
        usedAmounts += samples.map { it.first }
    }
    val units = DoseAmountParser.summarize(usedAmounts.distinct())
    if (!total.isFinite() || !units.consistent) return null
    return ForecastUsage(total, units.unit.orEmpty())
}
