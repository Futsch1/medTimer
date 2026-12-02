package com.futsch1.medtimer.core.ui

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import androidx.core.content.ContextCompat
import androidx.core.text.bold
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.helpers.TimeHelper
import com.futsch1.medtimer.core.common.helpers.TintedImageSpan
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderStringFormatter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesDataSource: PreferencesDataSource,
    private val timeFormatter: TimeFormatter
) {
    fun formatReminderEvent(reminderEvent: ReminderEvent): Spanned {
        var takenTime = if (preferencesDataSource.preferences.value.showRemindedTimeInOverview) {
            timeFormatter.toConfigurableTimeString(reminderEvent.remindedTimestamp, false)
        } else {
            ""
        }
        val reminderTypeSpan = getReminderTypeSpan(reminderEvent)
        val processedTimestamp = reminderEvent.processedTimestamp.epochSecond
        if (processedTimestamp != 0L && (reminderEvent.status == ReminderEvent.ReminderStatus.TAKEN || reminderEvent.status == ReminderEvent.ReminderStatus.ACKNOWLEDGED) &&
            preferencesDataSource.preferences.value.showTakenTimeInOverview
        ) {
            val processedTime = if (TimeHelper.isSameDay(
                    reminderEvent.remindedTimestamp,
                    reminderEvent.processedTimestamp
                )
            )
                timeFormatter.toConfigurableTimeString(reminderEvent.processedTimestamp, false)
            else
                timeFormatter.toConfigurableDateTimeString(reminderEvent.processedTimestamp)

            takenTime = if (takenTime.isEmpty()) processedTime else "$takenTime ➡ $processedTime"
        }

        val intervalTime = getLastIntervalTime(reminderEvent)
        val stockText = getStockChangeText(reminderEvent)

        return SpannableStringBuilder().append(reminderTypeSpan).append(takenTime)
            .append(intervalTime).append(stockText).append("\n")
            .bold { append(reminderEvent.medicineName) }
            .append(if (reminderEvent.amount.isNotEmpty()) " (${reminderEvent.amount})" else "")
    }

    fun formatSimulatedReminder(simulatedReminder: SimulatedReminder): Spanned {
        val scheduledTime = if (preferencesDataSource.preferences.value.showRemindedTimeInOverview) {
            timeFormatter.toConfigurableTimeString(simulatedReminder.scheduledReminder.timestamp, false)
        } else {
            ""
        }
        val reminderTypeSpan = getReminderTypeSpan(simulatedReminder.scheduledReminder.reminder.reminderType)
        val expectedStockOrExpirationDateSpan = getExpectedStockOrExpirationDateText(simulatedReminder)

        return SpannableStringBuilder()
            .append(reminderTypeSpan)
            .append(scheduledTime)
            .append(expectedStockOrExpirationDateSpan)
            .append("\n")
            .bold {
                append(simulatedReminder.scheduledReminder.medicine.name)
            }.append(getAmountString(simulatedReminder.scheduledReminder))
    }

    fun formatReminderForWidget(reminderEvent: ReminderEvent, isShort: Boolean): Spanned {
        val takenTime = (if (isShort)
            timeFormatter.toConfigurableTimeString(
                reminderEvent.remindedTimestamp, true
            )
        else
            timeFormatter.toConfigurableDateTimeString(
                reminderEvent.remindedTimestamp
            )) + ": "
        val reminderTypeSpan = getReminderTypeSpan(reminderEvent)

        val amountStatusString =
            "${reminderEvent.amount} ${statusToString(reminderEvent.status)}".trim()

        return SpannableStringBuilder().append(reminderTypeSpan).append(takenTime)
            .bold { append(reminderEvent.medicineName) }
            .append(if (amountStatusString.isNotEmpty()) " ($amountStatusString)" else "")
    }

    fun formatSimulatedReminderForWidget(
        simulatedReminder: SimulatedReminder,
        isShort: Boolean
    ): Spanned {
        val scheduledTime = (if (isShort)
            timeFormatter.toConfigurableTimeString(
                simulatedReminder.scheduledReminder.timestamp, true
            )
        else
            timeFormatter.toConfigurableDateTimeString(
                simulatedReminder.scheduledReminder.timestamp
            )) + ": "
        val reminderTypeSpan = getReminderTypeSpan(simulatedReminder.scheduledReminder.reminder.reminderType)

        return SpannableStringBuilder().append(reminderTypeSpan).append(scheduledTime)
            .bold { append(simulatedReminder.scheduledReminder.medicine.name) }.append(
                getAmountString(simulatedReminder.scheduledReminder)
            )
    }

    fun getReminderTypeSpan(reminderType: ReminderType): Spanned {
        val span = SpannableStringBuilder()
        val drawable = ContextCompat.getDrawable(context, reminderType.getIcon())

        if (drawable != null) {
            val imageSpan = TintedImageSpan(drawable, ImageSpan.ALIGN_BASELINE)

            span.append("  ")
            span.setSpan(imageSpan, 0, 1, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
        }

        return span
    }

    private fun getAmountString(scheduledReminder: ScheduledReminder): String {
        if (scheduledReminder.reminder.isOutOfStockOrExpirationReminder) {
            return ""
        }

        val amount =
            when (scheduledReminder.reminder.reminderType) {
                ReminderType.OUT_OF_STOCK -> {
                    MedicineHelper.formatAmount(
                        scheduledReminder.medicine.amount,
                        scheduledReminder.medicine
                    )
                }

                ReminderType.EXPIRATION_DATE -> {
                    timeFormatter.localDateToString(scheduledReminder.medicine.expirationDate)
                }

                else -> {
                    MedicineHelper.formatReminderAmount(scheduledReminder.reminder, scheduledReminder.medicine)
                }
            }
        return if (amount.isNotEmpty()) " (${amount})" else ""
    }


    private fun getExpectedStockOrExpirationDateText(simulatedReminder: SimulatedReminder): Spanned {
        val span = SpannableStringBuilder()

        if (!preferencesDataSource.preferences.value.showStockChangesInOverview &&
            simulatedReminder.scheduledReminder.reminder.reminderType != ReminderType.EXPIRATION_DATE
        ) return span

        if (simulatedReminder.scheduledReminder.reminder.reminderType == ReminderType.EXPIRATION_DATE) {
            span.append(", ")
            span.append(timeFormatter.localDateToString(simulatedReminder.scheduledReminder.medicine.expirationDate))
        } else {
            if (simulatedReminder.scheduledReminder.reminder.variableAmount
                || !simulatedReminder.scheduledReminder.medicine.isStockManagementActive()
            ) return SpannableStringBuilder()

            val drawable = ContextCompat.getDrawable(context, R.drawable.medication_pill_bottle)
            if (drawable != null) {
                span.append(", ")
                val iconStart = span.length
                span.append("  ")
                span.setSpan(
                    TintedImageSpan(drawable, ImageSpan.ALIGN_BASELINE),
                    iconStart,
                    iconStart + 1,
                    Spanned.SPAN_INCLUSIVE_EXCLUSIVE
                )
            }
            span.append(
                MedicineHelper.formatAmount(
                    simulatedReminder.stockBefore,
                    simulatedReminder.scheduledReminder.medicine
                )
            )
            if (simulatedReminder.stockAfter != simulatedReminder.stockBefore) {
                span.append(" ➡ ")
                span.append(
                    MedicineHelper.formatAmount(
                        simulatedReminder.stockAfter,
                        simulatedReminder.scheduledReminder.medicine
                    )
                )
            }
        }
        return span
    }

    private fun getStockChangeText(reminderEvent: ReminderEvent): Spanned {
        if (!preferencesDataSource.preferences.value.showStockChangesInOverview ||
            reminderEvent.stockBefore == reminderEvent.stockAfter
        ) return SpannableStringBuilder()
        val span = SpannableStringBuilder()
        val drawable = ContextCompat.getDrawable(context, R.drawable.medication_pill_bottle)
        if (drawable != null) {
            span.append(", ")
            val iconStart = span.length
            span.append("  ")
            span.setSpan(
                TintedImageSpan(drawable, ImageSpan.ALIGN_BASELINE),
                iconStart,
                iconStart + 1,
                Spanned.SPAN_INCLUSIVE_EXCLUSIVE
            )
        }
        span.append(MedicineHelper.formatAmount(reminderEvent.stockBefore, reminderEvent.stockUnit))
        if (reminderEvent.stockAfter != reminderEvent.stockBefore) {
            span.append(" ➡ ")
            span.append(
                MedicineHelper.formatAmount(
                    reminderEvent.stockAfter,
                    reminderEvent.stockUnit
                )
            )
        }
        return span
    }

    private fun getReminderTypeSpan(reminderEvent: ReminderEvent): Spanned =
        getReminderTypeSpan(reminderEvent.reminderType)

    private fun getLastIntervalTime(reminderEvent: ReminderEvent): String {
        val lastIntervalTime = reminderEvent.lastIntervalReminderTimeInMinutes
        val processedTimestamp = reminderEvent.processedTimestamp.epochSecond
        val durationMillis = processedTimestamp * 1000L - lastIntervalTime * 60_000L
        return if (lastIntervalTime > 0 && reminderEvent.status == ReminderEvent.ReminderStatus.TAKEN && durationMillis >= 0) {
            " (" + context.getString(
                R.string.interval_time,
                formatDuration(durationMillis).toString()
            ) + ")"
        } else {
            ""
        }
    }

    private fun statusToString(status: ReminderEvent.ReminderStatus?): String {
        return when (status) {
            ReminderEvent.ReminderStatus.TAKEN -> context.getString(R.string.taken)
            ReminderEvent.ReminderStatus.SKIPPED -> context.getString(R.string.skipped)
            else -> ""
        }
    }

    private fun formatDuration(durationMillis: Long): String? {
        val totalSeconds = durationMillis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60

        val measures: MutableList<Measure> = mutableListOf()
        if (hours > 0) measures.add(Measure(hours, MeasureUnit.HOUR))
        if (minutes >= 0) measures.add(Measure(minutes, MeasureUnit.MINUTE))

        val formatter =
            MeasureFormat.getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.SHORT)
        return formatter.formatMeasures(*measures.toTypedArray<Measure>())
    }
}
