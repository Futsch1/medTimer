package com.futsch1.medtimer.core.ui

import android.content.Context
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.LinkedReminderChain
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.Reminder

// Text parts that ReminderSummaryFormatter and MedicineStringFormatter share.

/** The time of a broken chain of linked reminders. */
internal const val BROKEN_CHAIN_TEXT = "?"

internal fun everyIntervalText(context: Context, reminder: Reminder): String =
    context.getString(R.string.every_interval, Interval(reminder.time).toTranslatedString(context))

internal fun intervalWindowText(context: Context, timeFormatter: TimeFormatter, reminder: Reminder): String =
    if (reminder.windowedInterval) {
        context.getString(
            R.string.daily_from_to,
            timeFormatter.toTimeString(reminder.intervalStartTimeOfDay),
            timeFormatter.toTimeString(reminder.intervalEndTimeOfDay)
        )
    } else {
        context.getString(R.string.continuous_from, timeFormatter.toDateTimeString(reminder.intervalStart))
    }

internal fun outOfStockText(context: Context, reminder: Reminder, medicine: Medicine): String =
    context.resources.getStringArray(R.array.stock_reminder)[reminder.outOfStockReminderType.ordinal] + " " +
            MedicineHelper.formatAmount(reminder.outOfStockThreshold, medicine)

/** [firstText] followed by the delay of each link, such as "8:00 + 0:30 + 1:30". */
internal fun linkedChainText(timeFormatter: TimeFormatter, chain: LinkedReminderChain, firstText: (String) -> String): String {
    val first = chain.first ?: return BROKEN_CHAIN_TEXT
    return (listOf(firstText(timeFormatter.toTimeString(first.time))) + chain.links.map { timeFormatter.toTimeString(it.time) })
        .joinToString(" + ")
}
