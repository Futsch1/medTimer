package com.futsch1.medtimer.feature.ui.event

import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.feature.ui.overview.model.OverviewEvent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.time.Duration

class PastReminderEvent @AssistedInject constructor(
    preferencesDataSource: PreferencesDataSource,
    val persistentDataDataSource: PersistentDataDataSource,
    private val timeAccess: TimeAccess,
    @Assisted val reminderEvent: ReminderEvent,
    @Assisted val ignorePreferences: Boolean
) :
    OverviewEvent(preferencesDataSource) {

    @AssistedFactory
    fun interface Factory {
        fun create(reminderEvent: ReminderEvent, ignorePreferences: Boolean): PastReminderEvent
    }

    private val preferences = preferencesDataSource.preferences.value

    override val content: ReminderEventContent = ReminderEventContent(
        state = mapReminderEventState(reminderEvent),
        reminderType = reminderEvent.reminderType,
        time = reminderEvent.remindedTimestamp.takeIf { preferences.showRemindedTimeInOverview || ignorePreferences },
        medicineName = reminderEvent.medicineName,
        dose = reminderEvent.amount,
        takenTime = takenTime(reminderEvent),
        interval = interval(reminderEvent),
        stock = stockChange(reminderEvent).takeIf { preferences.showStockChangesInOverview || ignorePreferences },
        useRelativeTime = preferences.useRelativeDateTime,
    )

    override val stableKey: String
        get() = "past:${reminderEvent.reminderEventId}"
    override val timestamp: Long
        get() = reminderEvent.remindedTimestamp.epochSecond
    override val icon: Int
        get() = reminderEvent.iconId
    override val color: Int?
        get() = if (reminderEvent.useColor) reminderEvent.color else null
    override val reminderId: Int
        get() = reminderEvent.reminderId
    override val cannotSkipMedicine: Boolean
        get() = reminderEvent.cannotBeSkipped

    private fun takenTime(reminderEvent: ReminderEvent) =
        reminderEvent.processedTimestamp.takeIf {
            it.epochSecond != 0L && reminderEvent.isTaken && (preferences.showTakenTimeInOverview || ignorePreferences)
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

        val amount = DoseAmountParser.parseAmount(reminderEvent.amount) ?: return null
        return StockChange(
            reminderEvent.stockBefore,
            (reminderEvent.stockBefore - amount).coerceAtLeast(0.0),
            reminderEvent.stockUnit
        )
    }

    private fun isInThePast(reminderEvent: ReminderEvent): Boolean =
        reminderEvent.remindedTimestamp.atZone(timeAccess.systemZone()).toLocalDate()
            .isBefore(timeAccess.localDate())

    private fun mapReminderEventState(reminderEvent: ReminderEvent): ReminderEventState {
        return when (reminderEvent.status) {
            ReminderEvent.ReminderStatus.RAISED -> {
                if (reminderEvent.remindedTimestamp <= timeAccess.now()) {
                    if (isLocationSnooze(reminderEvent)) {
                        ReminderEventState.LOCATION
                    } else {
                        ReminderEventState.RAISED
                    }
                } else ReminderEventState.PENDING
            }

            ReminderEvent.ReminderStatus.TAKEN -> ReminderEventState.TAKEN
            ReminderEvent.ReminderStatus.SKIPPED -> ReminderEventState.SKIPPED
            ReminderEvent.ReminderStatus.ACKNOWLEDGED -> ReminderEventState.TAKEN
            ReminderEvent.ReminderStatus.DELETED -> ReminderEventState.SKIPPED
        }
    }

    private fun isLocationSnooze(reminderEvent: ReminderEvent): Boolean {
        return persistentDataDataSource.getPendingLocationSnoozes()
            .any { it.reminderEventIds.contains(reminderEvent.reminderEventId) }
    }
}

private val ReminderEvent.isTaken: Boolean
    get() = status == ReminderEvent.ReminderStatus.TAKEN || status == ReminderEvent.ReminderStatus.ACKNOWLEDGED
