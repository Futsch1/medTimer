package com.futsch1.medtimer.feature.ui.overview

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.helpers.displayTracking
import com.futsch1.medtimer.core.common.helpers.fixedDosePrefill
import com.futsch1.medtimer.core.common.helpers.fixedDoseUnit
import com.futsch1.medtimer.core.common.helpers.formatInputQuantity
import com.futsch1.medtimer.core.common.helpers.parseNumericQuantity
import com.futsch1.medtimer.core.common.helpers.parseQuantity
import com.futsch1.medtimer.core.common.helpers.withDoseInput
import com.futsch1.medtimer.core.domain.model.ReminderEvent
import com.futsch1.medtimer.core.domain.model.TrackingMode
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.reminders.api.notificationData.toReminderNotificationData
import com.futsch1.medtimer.feature.ui.helpers.TextInputDialogBuilder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.resume

class VariableAmountHandler @Inject constructor(
    private val reminderEventRepository: ReminderEventRepository,
    private val reminderRepository: ReminderRepository,
    private val medicineRepository: MedicineRepository,
    private val commandBus: ReminderCommandBus,
    @param:Dispatcher(MedTimerDispatchers.IO) private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun show(activity: AppCompatActivity, intent: Intent) {
        val reminderNotificationData = intent.extras!!.toReminderNotificationData()
        if (!reminderNotificationData.valid) return

        val eventsAskingForAmount = withContext(ioDispatcher) { takeDosesWithoutAmount(reminderNotificationData.reminderEventIds) }
        for (event in eventsAskingForAmount) {
            val eventId = event.reminderEventId
            val reminder = reminderRepository.fetch(event.reminderId) ?: continue
            val medicine = medicineRepository.fetch(reminder.medicineRelId) ?: continue

            suspendCancellableCoroutine { continuation ->
                val tracking = event.displayTracking(medicine.tracking?.mode)
                val fallback = fixedDoseUnit(reminder.amount, MedicineHelper.getUnit(medicine)).orEmpty()
                val unit = tracking?.displayUnit ?: fixedDoseUnit(event.amount, event.stockUnit.ifBlank { fallback })
                val initial = when {
                    tracking != null -> event.trackedDose?.units?.let(tracking::formatInputQuantity)
                    unit != null -> fixedDosePrefill(event.amount)
                    else -> reminder.amount
                }
                TextInputDialogBuilder(activity)
                    .title(medicine.name)
                    .hint(R.string.dose)
                    .initialText(initial)
                    .apply {
                        if (unit != null) {
                            decimalQuantity(unit)
                            validate {
                                val amount = if (tracking != null) tracking.parseQuantity(it) else parseNumericQuantity(it)
                                if (amount == null) R.string.invalid_input else null
                            }
                        }
                    }
                    .textSink { amountLocal: String? ->
                        amountLocal?.let {
                            activity.lifecycleScope.launch(ioDispatcher) {
                                confirmAmount(eventId, it, medicine.tracking?.mode, fallback)
                            }
                        }
                        continuation.resume(Unit)
                    }
                    .cancelCallback {
                        activity.lifecycleScope.launch {
                            cancelAmount(eventId)
                        }
                        continuation.resume(Unit)
                    }
                    .show()
            }
        }
    }

    /**
     * A combined notification opens the amount dialog as soon as one of its doses asks for an amount.
     * Takes the open doses that don't ask right away and returns the open ones that do, so no dose of
     * the notification is left unprocessed.
     */
    internal suspend fun takeDosesWithoutAmount(eventIds: List<Int>): List<ReminderEvent> {
        val openEvents = eventIds.mapNotNull { openReminderEvent(it) }
        val (askingEvents, plainEvents) = openEvents.partition { it.askForAmount }
        if (plainEvents.isNotEmpty()) {
            commandBus.markReminderEvents(plainEvents.map { it.reminderEventId }, ReminderEvent.ReminderStatus.TAKEN)
        }
        return askingEvents
    }

    /**
     * Each Taken tap on the notification opens its own dialog, so several can be open for one event.
     * The event is re-read here and only an open dose is taken; writing back the copy read when the
     * dialog opened would reset stockHandled and deduct the stock once per dialog.
     */
    internal suspend fun confirmAmount(
        eventId: Int,
        amount: String,
        mode: TrackingMode? = null,
        fallbackUnit: String = "",
    ) {
        val event = openReminderEvent(eventId) ?: return
        val updated = event.withDoseInput(amount, mode, fallbackUnit) ?: return
        reminderEventRepository.update(updated)
        commandBus.markReminderEvents(listOf(eventId), ReminderEvent.ReminderStatus.TAKEN)
    }

    /** Leaves an event another dialog already processed untouched instead of reverting it to its earlier state. */
    internal suspend fun cancelAmount(eventId: Int) {
        val event = openReminderEvent(eventId) ?: return
        reminderEventRepository.update(event.copy(processedTimestamp = Instant.now()))
    }

    private suspend fun openReminderEvent(eventId: Int): ReminderEvent? =
        reminderEventRepository.fetch(eventId)?.takeIf { it.status == ReminderEvent.ReminderStatus.RAISED }
}
