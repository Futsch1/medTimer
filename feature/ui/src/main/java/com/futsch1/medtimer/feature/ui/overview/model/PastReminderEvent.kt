package com.futsch1.medtimer.feature.ui.overview.model

import com.futsch1.medtimer.core.common.helpers.displayTracking
import com.futsch1.medtimer.core.common.helpers.formatUnits
import com.futsch1.medtimer.core.common.helpers.inventoryAmount
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.time.Duration

class PastReminderEvent @AssistedInject constructor(
    preferencesDataSource: PreferencesDataSource,
    val persistentDataDataSource: PersistentDataDataSource,
    private val timeAccess: TimeAccess,
    @Assisted val reminderEvent: ReminderEvent,
    @Assisted private val medicine: Medicine? = null
) :
    OverviewEvent(preferencesDataSource) {

    @AssistedFactory
    fun interface Factory {
        fun create(reminderEvent: ReminderEvent, medicine: Medicine?): PastReminderEvent
    }

    private val tracking = reminderEvent.displayTracking(medicine?.tracking?.mode)

    private val trackedUnits = reminderEvent.trackedDose?.units

    private val preferences = preferencesDataSource.preferences.value

    override val content: OverviewEventContent = OverviewEventContent(
        reminderType = reminderEvent.reminderType,
        time = reminderEvent.remindedTimestamp.takeIf { preferences.showRemindedTimeInOverview },
        medicineName = medicine?.let { it.name + CYCLE_SUFFIX.find(reminderEvent.medicineName)?.value.orEmpty() } ?: reminderEvent.medicineName,
        dose = when {
            tracking != null && reminderEvent.reminderType == ReminderType.REFILL && reminderEvent.stockBefore >= 0 ->
                "${tracking.formatUnits(reminderEvent.stockBefore)} ➡ ${tracking.formatUnits(reminderEvent.stockAfter)}"
            tracking != null && trackedUnits != null -> tracking.formatUnits(trackedUnits)
            else -> reminderEvent.amount
        },
        takenTime = takenTime(reminderEvent).takeIf { preferences.showTakenTimeInOverview },
        interval = interval(reminderEvent),
        stock = stockChange(reminderEvent).takeUnless { reminderEvent.reminderType == ReminderType.REFILL }?.let { change ->
            if (tracking == null || change.before < 0 || change.after < 0) change
            else StockChange(tracking.displayAmount(change.before), tracking.displayAmount(change.after), tracking.displayUnit)
        }.takeIf { preferences.showStockChangesInOverview },
        useRelativeTime = preferences.useRelativeDateTime,
    )

    override val id: Int
        get() = reminderEvent.reminderEventId
    override val timestamp: Long
        get() = reminderEvent.remindedTimestamp.epochSecond
    override val icon: Int
        get() = medicine?.iconId ?: reminderEvent.iconId
    override val color: Int?
        get() = if (medicine == null) reminderEvent.color.takeIf { reminderEvent.useColor } else medicine.color.takeIf { medicine.useColor }
    override val state: OverviewState
        get() = mapReminderEventState(reminderEvent)
    override val reminderId: Int
        get() = reminderEvent.reminderId
    override val cannotSkipMedicine: Boolean
        get() = reminderEvent.cannotBeSkipped

    override val takenTimestamp: Long?
        get() = takenTime(reminderEvent)?.epochSecond.takeIf { reminderEvent.status == ReminderEvent.ReminderStatus.TAKEN }

    private fun takenTime(reminderEvent: ReminderEvent) =
        reminderEvent.processedTimestamp.takeIf { it.epochSecond != 0L && reminderEvent.isTaken }

    private companion object {
        val CYCLE_SUFFIX = Regex(""" \(\d+/\d+\)$""")
    }

    private fun interval(reminderEvent: ReminderEvent): Duration? {
        val lastIntervalMinutes = reminderEvent.lastIntervalReminderTimeInMinutes
        if (lastIntervalMinutes <= 0 || reminderEvent.status != ReminderEvent.ReminderStatus.TAKEN) return null
        val elapsed = Duration.ofSeconds(reminderEvent.processedTimestamp.epochSecond - lastIntervalMinutes * 60L)
        return elapsed.takeIf { !it.isNegative }
    }

    private fun stockChange(reminderEvent: ReminderEvent): StockChange? {
        if (reminderEvent.stockBefore != reminderEvent.stockAfter) {
            return StockChange(reminderEvent.stockBefore, reminderEvent.stockAfter, reminderEvent.stockUnit)
        }
        return plannedStockChange(reminderEvent)
    }

    /**
     * A dose that is still pending has not taken its stock yet, so the overview shows the stock the
     * dose plans to take, the way it shows it for the doses that are still upcoming.
     */
    private fun plannedStockChange(reminderEvent: ReminderEvent): StockChange? {
        if (reminderEvent.status != ReminderEvent.ReminderStatus.RAISED ||
            reminderEvent.stockBefore < 0 ||
            reminderEvent.askForAmount ||
            reminderEvent.reminderType == ReminderType.OUT_OF_STOCK ||
            reminderEvent.reminderType == ReminderType.EXPIRATION_DATE ||
            isInThePast(reminderEvent)
        ) {
            return null
        }

        val amount = reminderEvent.inventoryAmount(null) ?: return null
        return StockChange(
            reminderEvent.stockBefore,
            (reminderEvent.stockBefore - amount).coerceAtLeast(0.0),
            reminderEvent.stockUnit
        )
    }

    private fun isInThePast(reminderEvent: ReminderEvent): Boolean =
        reminderEvent.remindedTimestamp.atZone(timeAccess.systemZone()).toLocalDate()
            .isBefore(timeAccess.localDate())

    private fun mapReminderEventState(reminderEvent: ReminderEvent): OverviewState {
        return when (reminderEvent.status) {
            ReminderEvent.ReminderStatus.RAISED -> {
                if (reminderEvent.remindedTimestamp <= timeAccess.now()) {
                    if (isLocationSnooze(reminderEvent)) {
                        OverviewState.LOCATION
                    } else {
                        OverviewState.RAISED
                    }
                } else OverviewState.PENDING
            }

            ReminderEvent.ReminderStatus.TAKEN -> OverviewState.TAKEN
            ReminderEvent.ReminderStatus.SKIPPED -> OverviewState.SKIPPED
            ReminderEvent.ReminderStatus.ACKNOWLEDGED -> OverviewState.TAKEN
            ReminderEvent.ReminderStatus.DELETED -> OverviewState.SKIPPED
        }
    }

    private fun isLocationSnooze(reminderEvent: ReminderEvent): Boolean {
        return persistentDataDataSource.getPendingLocationSnoozes()
            .any { it.reminderEventIds.contains(reminderEvent.reminderEventId) }
    }
}

private val ReminderEvent.isTaken: Boolean
    get() = status == ReminderEvent.ReminderStatus.TAKEN || status == ReminderEvent.ReminderStatus.ACKNOWLEDGED
