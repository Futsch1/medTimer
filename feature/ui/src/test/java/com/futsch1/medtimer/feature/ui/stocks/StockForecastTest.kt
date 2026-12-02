package com.futsch1.medtimer.feature.ui.stocks

import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit.DAYS
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StockForecastTest {
    private val now = Instant.parse("2026-10-12T00:00:00Z")
    private val end = now.atOffset(ZoneOffset.UTC).toLocalDate().plusDays(STOCK_FORECAST_DAYS)
    private val fixed = Reminder.default().copy(id = 1, amount = "2 tablets")
    private val variable = Reminder.default().copy(id = 2, amount = "1 tablet", variableAmount = true)
    private val medicine = Medicine.default().copy(id = 1, amount = 14.0, reminders = listOf(fixed, variable))

    @Test
    fun `fixed slots and the mean of recent taken variable doses contribute to one rate`() {
        val forecast = forecast(
            reminders = daily(fixed) + daily(variable),
            history = listOf(
                taken("1 tablet"),
                taken("3 tablets"),
                taken("20 tablets").copy(status = ReminderEvent.ReminderStatus.SKIPPED),
                taken("100 tablets").copy(processedTimestamp = now.minus(29, DAYS)),
                taken("100 tablets").copy(reminderId = -1),
                taken("100 tablets").copy(processedTimestamp = now.plus(1, DAYS)),
            ),
        )

        assertEquals(14.0, forecast.quantity)
        assertEquals(4.0, forecast.dailyUse)
        assertEquals(3.5, forecast.daysRemaining)
    }

    @Test
    fun `unreadable variable history and incompatible units prevent partial estimates`() {
        val reminders = daily(fixed) + daily(variable)
        assertNull(forecast(reminders, listOf(taken("?"))).dailyUse)
        assertNull(forecast(reminders, listOf(taken("2 mL"))).daysRemaining)
        assertNull(forecast(daily(variable), listOf(taken("2 mL"))).dailyUse)
    }

    @Test
    fun `the forecast ignores other medicines and times outside the window`() {
        val otherMedicine = medicine.copy(id = 87)
        val reminders = daily(fixed) + listOf(
            SimulatedReminder(ScheduledReminder(medicine, variable, now.minus(1, DAYS)), 0.0, 0.0),
            SimulatedReminder(ScheduledReminder(medicine, variable, now.plus(STOCK_FORECAST_DAYS, DAYS)), 0.0, 0.0),
            SimulatedReminder(ScheduledReminder(otherMedicine, variable, now.plus(1, DAYS)), 0.0, 0.0),
        )

        assertEquals(2.0, forecast(reminders, emptyList()).dailyUse)
    }

    @Test
    fun `empty tracked stock and unknown stock have different meanings`() {
        val tracked = medicine.copy(amount = 0.0, refillSize = 10.0)
        val untracked = tracked.copy(id = 2, refillSize = 0.0)
        val (depleted, unknown) = stockForecasts(listOf(tracked, untracked), emptyList(), emptyList(), end, now, ZoneOffset.UTC)

        assertEquals(0.0, depleted.daysRemaining)
        assertNull(unknown.quantity)
        assertNull(unknown.daysRemaining)
    }

    @Test
    fun `a simulation that has not reached the forecast window leaves usage unknown`() {
        val forecast = stockForecasts(listOf(medicine), daily(fixed), emptyList(), end.minusDays(1), now, ZoneOffset.UTC).single()

        assertEquals(14.0, forecast.quantity)
        assertNull(forecast.dailyUse)
    }

    private fun forecast(reminders: List<SimulatedReminder>, history: List<ReminderEvent>): StockForecast =
        stockForecasts(listOf(medicine), reminders, history, end, now, ZoneOffset.UTC).single()

    private fun daily(reminder: Reminder): List<SimulatedReminder> = (0 until STOCK_FORECAST_DAYS).map { day ->
        SimulatedReminder(ScheduledReminder(medicine, reminder, now.plus(day, DAYS).plusSeconds(3600)), 0.0, 0.0)
    }

    private fun taken(amount: String): ReminderEvent = ReminderEvent.default().copy(
        reminderId = variable.id,
        status = ReminderEvent.ReminderStatus.TAKEN,
        amount = amount,
        remindedTimestamp = now.minus(31, DAYS),
        processedTimestamp = now.minus(2, DAYS),
    )
}
