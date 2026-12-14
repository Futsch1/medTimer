package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.reminders.api.getVariableAmountActivityIntent
import com.futsch1.medtimer.feature.reminders.api.notificationData.ReminderNotificationData
import com.futsch1.medtimer.feature.ui.helpers.DeleteHelper
import com.futsch1.medtimer.feature.ui.overview.VariableAmountHandler
import com.futsch1.medtimer.feature.ui.overview.model.PastReminderEvent
import com.futsch1.medtimer.feature.ui.overview.model.SimulatedReminderEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/** One upcoming dose or one dose with an event row, in the order the caller visited them, which is screen order. */
sealed interface VisitedEvent {
    fun supportsIntention(intention: Intention): Boolean {
        return when (this) {
            is Scheduled -> simulatedReminder.supportsIntention(intention)
            is Past -> pastReminderEvent.supportsIntention(intention)
        }
    }

    data class Scheduled(val simulatedReminder: SimulatedReminderEvent) : VisitedEvent
    data class Past(val pastReminderEvent: PastReminderEvent) : VisitedEvent
}

class ActionsVisitor @Inject constructor(
    private val reminderEventRepository: ReminderEventRepository,
    private val medicineRepository: MedicineRepository,
    private val reminderRepository: ReminderRepository,
    private val fragmentActivity: FragmentActivity,
    private val reminderEventCreator: ReminderEventCreator,
    private val commandBus: ReminderCommandBus,
    private val variableAmountHandler: VariableAmountHandler,
    @param:ApplicationScope private val applicationScope: CoroutineScope
) {
    private val visitedEvents: MutableList<VisitedEvent> = mutableListOf()

    /** Receives the events to reschedule; the time is picked by the UI. */
    var onRescheduleRequested: (RescheduleRequest) -> Unit = {}

    /** Receives the events of a Taken at action; the time is picked by the UI, which then calls [takeAt]. */
    var onTakenTimeRequested: (TakenTimeRequest) -> Unit = {}

    fun startVisit(button: Button): AutoCloseable {
        visitedEvents.clear()
        return AutoCloseable {
            fragmentActivity.lifecycleScope.launch {
                complete(button.intention)
            }
        }
    }

    fun visit(simulatedReminder: SimulatedReminderEvent) {
        visitedEvents.add(VisitedEvent.Scheduled(simulatedReminder))
    }

    fun visit(pastReminderEvent: PastReminderEvent) {
        visitedEvents.add(VisitedEvent.Past(pastReminderEvent))
    }

    private suspend fun complete(intention: Intention) {
        when (intention) {
            Intention.RESCHEDULE -> requestReschedule()
            Intention.SET_TIME -> requestSetTime()
            else -> {
                for (visitedEvent in visitedEvents) {
                    if (!visitedEvent.supportsIntention(intention)) {
                        continue
                    }
                    when (visitedEvent) {
                        is VisitedEvent.Scheduled -> processScheduledReminder(
                            visitedEvent.simulatedReminder.scheduledReminder,
                            intention
                        )

                        is VisitedEvent.Past -> processPastReminderEvent(visitedEvent.pastReminderEvent, intention)
                    }
                }
            }
        }
    }

    private suspend fun processScheduledReminder(scheduledReminder: ScheduledReminder, intention: Intention) {
        when (intention) {
            Intention.CONFIRM -> if (scheduledReminder.reminder.isOutOfStockOrExpirationReminder) {
                processFutureReminder(scheduledReminder, ReminderEvent.ReminderStatus.ACKNOWLEDGED)
            } else {
                processFutureReminder(scheduledReminder, ReminderEvent.ReminderStatus.TAKEN)
            }

            Intention.SKIP -> processFutureReminder(scheduledReminder, ReminderEvent.ReminderStatus.SKIPPED)
            else -> Unit
        }
    }

    private fun processPastReminderEvent(pastReminderEvent: PastReminderEvent, intention: Intention) {
        when (intention) {
            Intention.CONFIRM -> if (pastReminderEvent.reminderEvent.reminderType in setOf(
                    ReminderType.OUT_OF_STOCK, ReminderType.EXPIRATION_DATE, ReminderType.REFILL
                )
            ) {
                processEventStatus(pastReminderEvent.reminderEvent, ReminderEvent.ReminderStatus.ACKNOWLEDGED)
            } else {
                processEventStatus(pastReminderEvent.reminderEvent, ReminderEvent.ReminderStatus.TAKEN)
            }

            Intention.SKIP -> processEventStatus(pastReminderEvent.reminderEvent, ReminderEvent.ReminderStatus.SKIPPED)
            Intention.RERAISE -> processDeleteReRaiseReminderEvent(pastReminderEvent.reminderEvent)
            Intention.DELETE -> processDeleteReminderEvent(pastReminderEvent.reminderEvent)

            // Both open a picker first and are handled in complete.
            Intention.SET_TIME -> Unit
            Intention.RESCHEDULE -> Unit
        }
    }

    private fun requestReschedule() {
        val eligibleEvents = visitedEvents.filter { it.supportsIntention(Intention.RESCHEDULE) }
        val firstEligibleEvent = eligibleEvents.firstOrNull() ?: return
        val remindedInstant = when (firstEligibleEvent) {
            is VisitedEvent.Scheduled -> firstEligibleEvent.simulatedReminder.scheduledReminder.timestamp
            is VisitedEvent.Past -> Instant.ofEpochSecond(firstEligibleEvent.pastReminderEvent.timestamp)
        }
        onRescheduleRequested(
            RescheduleRequest(
                eligibleEvents.filterIsInstance<VisitedEvent.Scheduled>()
                    .map { it.simulatedReminder.scheduledReminder },
                eligibleEvents.filterIsInstance<VisitedEvent.Past>().map { it.pastReminderEvent },
                remindedInstant,
            )
        )
    }

    /**
     * One picker serves every visited event, so a whole group or a whole selection records the
     * same taken time. The visited events are copied: a later visit clears the list while
     * the picker is still open.
     */
    private fun requestSetTime() {
        if (visitedEvents.isEmpty()) {
            return
        }
        onTakenTimeRequested(
            TakenTimeRequest(
                visitedEvents.toList().filter { it.supportsIntention(Intention.SET_TIME) })
        )
    }

    /** Takes the doses of [request] at the picked [takenTime]. */
    fun takeAt(request: TakenTimeRequest, takenTime: Instant) {
        fragmentActivity.lifecycleScope.launch {
            take(request.events, takenTime)
        }
    }

    /**
     * Marks the doses that don't ask for the dosage at once, so a canceled amount dialog does not lose [takenTime]
     * for them. Then each dose that asks gets its amount dialog in screen order. An upcoming one gets its row only
     * on OK: a left-over RAISED row would keep the scheduler from ever notifying it.
     */
    private suspend fun take(events: List<VisitedEvent>, takenTime: Instant) {
        val (askingEvents, plainEvents) = events.partition { it.asksForAmount() }
        val reminderEventIds = plainEvents.filterIsInstance<VisitedEvent.Scheduled>().map {
            createReminderEvent(it.simulatedReminder.scheduledReminder).reminderEventId
        } + plainEvents.filterIsInstance<VisitedEvent.Past>().map { it.pastReminderEvent.reminderEvent.reminderEventId }
        if (reminderEventIds.isNotEmpty()) {
            applicationScope.launch {
                commandBus.markReminderEvents(reminderEventIds, ReminderEvent.ReminderStatus.TAKEN, takenTime)
            }
        }
        if (askingEvents.isNotEmpty()) {
            variableAmountHandler.takeWithAmounts(
                fragmentActivity,
                askingEvents.map { it.toAmountRequest() },
                takenTime
            )
        }
    }

    /**
     * A row asks whenever its reminder asks for the dosage: the overview amount dialog takes Reminded and Skipped
     * rows, and Taken rows never offer Taken.
     */
    private fun VisitedEvent.asksForAmount(): Boolean = when (this) {
        is VisitedEvent.Scheduled -> simulatedReminder.scheduledReminder.reminder.variableAmount
        is VisitedEvent.Past -> pastReminderEvent.reminderEvent.askForAmount
    }

    private fun VisitedEvent.toAmountRequest(): VariableAmountHandler.AmountRequest = when (this) {
        is VisitedEvent.Scheduled -> VariableAmountHandler.AmountRequest(
            simulatedReminder.scheduledReminder.medicine.name,
            simulatedReminder.scheduledReminder.reminder.amount
        ) {
            createReminderEvent(simulatedReminder.scheduledReminder).reminderEventId
        }

        is VisitedEvent.Past -> pastReminderEvent.reminderEvent.let { reminderEvent ->
            VariableAmountHandler.AmountRequest(
                reminderEvent.medicineName,
                reminderEvent.amount
            ) { reminderEvent.reminderEventId }
        }
    }

    private suspend fun createReminderEvent(scheduledReminder: ScheduledReminder): ReminderEvent =
        reminderEventCreator.getOrCreateReminderEvent(scheduledReminder, scheduledReminder.timestamp.epochSecond)

    private fun processEventStatus(reminderEvent: ReminderEvent, status: ReminderEvent.ReminderStatus) {
        applicationScope.launch { commandBus.markReminderEvents(listOf(reminderEvent.reminderEventId), status) }
    }

    private fun processDeleteReRaiseReminderEvent(reminderEvent: ReminderEvent) {
        DeleteHelper.deleteItem(fragmentActivity, R.string.delete_re_raise_event, {
            fragmentActivity.lifecycleScope.launch {
                undoStock(reminderEvent)
                reminderEventRepository.delete(reminderEvent)
                applicationScope.launch { commandBus.scheduleNextNotification() }
            }
        }, {})
    }

    private suspend fun undoStock(reminderEvent: ReminderEvent) {
        if (reminderEvent.stockHandled) {
            val amount = DoseAmountParser.parseAmount(reminderEvent.amount) ?: return
            val reminder = reminderRepository.fetch(reminderEvent.reminderId) ?: return
            medicineRepository.decreaseStock(reminder.medicineRelId, -amount)
        }
    }

    private fun processDeleteReminderEvent(reminderEvent: ReminderEvent) {
        DeleteHelper.deleteItem(fragmentActivity, R.string.are_you_sure_delete_reminder_event, {
            fragmentActivity.lifecycleScope.launch {
                undoStock(reminderEvent)
                reminderEventRepository.update(
                    reminderEvent.copy(
                        status = ReminderEvent.ReminderStatus.DELETED,
                        stockHandled = false
                    )
                )
            }
        }, {})
    }

    private suspend fun processFutureReminder(
        scheduledReminder: ScheduledReminder,
        status: ReminderEvent.ReminderStatus
    ) {
        val reminderEvent = reminderEventCreator.getOrCreateReminderEvent(
            scheduledReminder,
            scheduledReminder.timestamp.epochSecond
        )
        if (status == ReminderEvent.ReminderStatus.TAKEN && scheduledReminder.reminder.variableAmount) {
            fragmentActivity.startActivity(
                getVariableAmountActivityIntent(
                    fragmentActivity,
                    ReminderNotificationData.fromReminderEvent(reminderEvent)
                )
            )
        } else {
            applicationScope.launch { commandBus.markReminderEvents(listOf(reminderEvent.reminderEventId), status) }
        }
    }
}
