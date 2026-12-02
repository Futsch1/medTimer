package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.helpers.inventoryAmount
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.ScheduledReminder
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.reminders.api.getVariableAmountActivityIntent
import com.futsch1.medtimer.feature.reminders.api.notificationData.ReminderNotificationData
import com.futsch1.medtimer.feature.ui.helpers.DeleteHelper
import com.futsch1.medtimer.feature.ui.overview.model.PastReminderEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

class ActionsVisitor @Inject constructor(
    private val reminderEventRepository: ReminderEventRepository,
    private val medicineRepository: MedicineRepository,
    private val reminderRepository: ReminderRepository,
    private val fragmentActivity: FragmentActivity,
    private val reminderEventCreator: ReminderEventCreator,
    private val commandBus: ReminderCommandBus,
    @param:ApplicationScope private val applicationScope: CoroutineScope
) {
    private val visitScheduledReminder: MutableList<ScheduledReminder> = mutableListOf()
    private val visitedPastReminderEvents: MutableList<PastReminderEvent> = mutableListOf()

    /** Receives the events to reschedule; the time is picked by the UI. */
    var onRescheduleRequested: (RescheduleRequest) -> Unit = {}

    fun startVisit(button: Button): AutoCloseable {
        visitScheduledReminder.clear()
        visitedPastReminderEvents.clear()
        return AutoCloseable {
            fragmentActivity.lifecycleScope.launch {
                complete(button)
            }
        }
    }

    fun visit(scheduledReminder: ScheduledReminder) {
        visitScheduledReminder.add(scheduledReminder)
    }

    fun visit(pastReminderEvent: PastReminderEvent) {
        visitedPastReminderEvents.add(pastReminderEvent)
    }

    private suspend fun complete(button: Button) {
        if (button == Button.RESCHEDULE) {
            if (visitScheduledReminder.isNotEmpty() || visitedPastReminderEvents.isNotEmpty()) {
                onRescheduleRequested(RescheduleRequest(visitScheduledReminder.toList(), visitedPastReminderEvents.toList()))
            }
        } else {
            for (scheduledReminder in visitScheduledReminder) {
                when (button) {
                    Button.ACKNOWLEDGED -> processStockAcknowledged(scheduledReminder)
                    Button.TAKEN -> processFutureReminder(scheduledReminder, true)
                    Button.SKIPPED -> processFutureReminder(scheduledReminder, false)
                    else -> Unit
                }
            }
            for (pastReminderEvent in visitedPastReminderEvents) {
                when (button) {
                    Button.TAKEN -> processTakenOrSkipped(pastReminderEvent.reminderEvent, true)
                    Button.SKIPPED -> processTakenOrSkipped(pastReminderEvent.reminderEvent, false)
                    Button.RERAISE -> processDeleteReRaiseReminderEvent(pastReminderEvent.reminderEvent)
                    Button.DELETE -> processDeleteReminderEvent(pastReminderEvent.reminderEvent)
                    Button.ACKNOWLEDGED -> applicationScope.launch {
                        commandBus.markReminderEvents(
                            listOf(pastReminderEvent.reminderEvent.reminderEventId),
                            ReminderEvent.ReminderStatus.ACKNOWLEDGED
                        )
                    }
                }
            }
        }
    }

    private fun processTakenOrSkipped(reminderEvent: ReminderEvent, taken: Boolean) {
        val status = if (taken) ReminderEvent.ReminderStatus.TAKEN else ReminderEvent.ReminderStatus.SKIPPED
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
            val medicineId = reminderEvent.medicineId ?: reminderRepository.fetch(reminderEvent.reminderId)?.medicineRelId ?: return
            val tracking = if (reminderEvent.trackedDose == null) medicineRepository.fetch(medicineId)?.tracking else null
            val amount = reminderEvent.inventoryAmount(tracking) ?: return
            medicineRepository.decreaseStock(medicineId, -amount)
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
        taken: Boolean
    ) {
        val reminderEvent = reminderEventCreator.getOrCreateReminderEvent(
            scheduledReminder,
            scheduledReminder.timestamp.epochSecond
        )
        if (taken && scheduledReminder.reminder.variableAmount) {
            fragmentActivity.startActivity(
                getVariableAmountActivityIntent(
                    fragmentActivity,
                    ReminderNotificationData.fromReminderEvent(reminderEvent)
                )
            )
        } else {
            val status = if (taken) ReminderEvent.ReminderStatus.TAKEN else ReminderEvent.ReminderStatus.SKIPPED
            applicationScope.launch { commandBus.markReminderEvents(listOf(reminderEvent.reminderEventId), status) }
        }
    }

    private suspend fun processStockAcknowledged(scheduledReminder: ScheduledReminder) {
        val reminderEvent = reminderEventCreator.getOrCreateReminderEvent(
            scheduledReminder,
            scheduledReminder.timestamp.epochSecond
        )
        applicationScope.launch {
            commandBus.markReminderEvents(
                listOf(reminderEvent.reminderEventId),
                ReminderEvent.ReminderStatus.ACKNOWLEDGED
            )
        }
    }
}
