package com.futsch1.medtimer.feature.ui.event

import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.model.SimulatedReminder
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

class SimulatedReminderEvent @AssistedInject constructor(
    preferencesDataSource: PreferencesDataSource,
    @Assisted private val simulatedReminder: SimulatedReminder,
    @Assisted private val ignorePreferences: Boolean
) :
    OverviewEvent(preferencesDataSource) {

    @AssistedFactory
    fun interface Factory {
        fun create(simulatedReminder: SimulatedReminder, ignorePreferences: Boolean): SimulatedReminderEvent
    }

    val scheduledReminder = simulatedReminder.scheduledReminder

    override val content: ReminderEventContent = ReminderEventContent(
        state = ReminderEventState.PENDING,
        reminderType = scheduledReminder.reminder.reminderType,
        time = scheduledReminder.timestamp.takeIf { preferencesDataSource.preferences.value.showRemindedTimeInOverview || ignorePreferences },
        medicineName = scheduledReminder.medicine.name,
        dose = dose(scheduledReminder),
        stock = projectedStock(simulatedReminder).takeIf {
            preferencesDataSource.preferences.value.showStockChangesInOverview || ignorePreferences
        },
        expirationDate = scheduledReminder.medicine.expirationDate
            .takeIf { scheduledReminder.reminder.reminderType == ReminderType.EXPIRATION_DATE },
        useRelativeTime = preferencesDataSource.preferences.value.useRelativeDateTime,
    )
    override val stableKey: String =
        "scheduled:${scheduledReminder.reminder.id}:${scheduledReminder.timestamp.epochSecond}"

    override val timestamp: Long
        get() = scheduledReminder.timestamp.epochSecond
    override val icon: Int
        get() = scheduledReminder.medicine.iconId
    override val color: Int?
        get() = if (scheduledReminder.medicine.useColor) scheduledReminder.medicine.color else null
    override val reminderId: Int
        get() = scheduledReminder.reminder.id
    override val cannotSkipMedicine: Boolean
        get() = scheduledReminder.medicine.cannotBeSkipped

    private fun dose(scheduledReminder: ScheduledReminder) =
        if (scheduledReminder.reminder.isOutOfStockOrExpirationReminder) "" else scheduledReminder.reminder.amount

    /** The stock this dose is projected to consume; absent when the amount or the stock is unknown. */
    private fun projectedStock(simulatedReminder: SimulatedReminder): StockChange? {
        val reminder = simulatedReminder.scheduledReminder.reminder
        val medicine = simulatedReminder.scheduledReminder.medicine
        if (reminder.reminderType == ReminderType.EXPIRATION_DATE ||
            reminder.variableAmount ||
            !medicine.isStockManagementActive()
        ) {
            return null
        }
        return StockChange(
            simulatedReminder.stockBefore,
            simulatedReminder.stockAfter,
            MedicineHelper.getUnit(medicine)
        )
    }
}
