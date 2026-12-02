package com.futsch1.medtimer.feature.ui.medicine

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.common.helpers.TimePickerDialogFactory
import com.futsch1.medtimer.core.common.helpers.fixedDoseUnit
import com.futsch1.medtimer.core.common.helpers.legacyDoseInput
import com.futsch1.medtimer.core.common.helpers.parseNumericQuantity
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderTime
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.ui.helpers.DeleteHelper
import com.futsch1.medtimer.feature.ui.helpers.TextInputDialogBuilder
import com.google.android.material.timepicker.TimeFormat
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class LinkedReminderHandling @AssistedInject constructor(
    @Assisted val reminder: Reminder,
    private val reminderRepository: ReminderRepository,
    private val medicineRepository: MedicineRepository,
    @Assisted private val coroutineScope: CoroutineScope,
    @param:Dispatcher(MedTimerDispatchers.IO) private val dispatcher: CoroutineDispatcher,
    private val timePickerDialogFactory: TimePickerDialogFactory
) {
    @AssistedFactory
    fun interface Factory {
        fun create(reminder: Reminder, coroutineScope: CoroutineScope): LinkedReminderHandling
    }

    fun addLinkedReminder(fragmentActivity: FragmentActivity) {
        fragmentActivity.lifecycleScope.launch {
            val medicine = medicineRepository.fetch(reminder.medicineRelId) ?: return@launch
            val unit = medicine.tracking?.displayUnit ?: fixedDoseUnit(reminder.amount, MedicineHelper.getUnit(medicine))
            TextInputDialogBuilder(fragmentActivity)
                .title(R.string.add_linked_reminder)
                .hint(if (unit == null) R.string.create_reminder_dosage_hint else R.string.dose)
                .apply {
                    if (unit != null) {
                        decimalQuantity(unit)
                        validate { if (parseNumericQuantity(it) == null) R.string.invalid_input else null }
                    }
                }
                .textSink { input ->
                    legacyDoseInput(input, unit)?.let { createReminder(fragmentActivity, it) }
                }
                .show()
        }
    }

    private fun createReminder(fragmentActivity: FragmentActivity, amount: String) {
        val linkedReminder = Reminder.default().copy(
            medicineRelId = reminder.medicineRelId,
            amount = amount,
            createdTime = Instant.now(),
            cycleStartDay = LocalDate.now().plusDays(1),
            instructions = "",
            linkedReminderId = reminder.id
        )

        timePickerDialogFactory.create(0, 0, R.string.linked_reminder_delay, TimeFormat.CLOCK_24H) { minutes: Int ->
            coroutineScope.launch {
                reminderRepository.create(linkedReminder.copy(time = ReminderTime(minutes, isDuration = true)))
                fragmentActivity.supportFragmentManager.popBackStack()
            }
        }.show(fragmentActivity.supportFragmentManager, TimePickerDialogFactory.DIALOG_TAG)
    }

    fun deleteReminder(context: Context, postYesAction: () -> Unit, postNoAction: () -> Unit) {
        DeleteHelper.deleteItem(context, R.string.are_you_sure_delete_reminder, {
            coroutineScope.launch(dispatcher) {
                internalDelete(reminder)
                Handler(Looper.getMainLooper()).post(postYesAction)
            }
        }, { Handler(Looper.getMainLooper()).post(postNoAction) })
    }

    private suspend fun internalDelete(
        reminder: Reminder
    ) {
        val reminders: List<Reminder> =
            reminderRepository.getLinked(reminder.id)
        for (r in reminders) {
            internalDelete(r)
        }

        reminderRepository.delete(reminder.id)
    }
}

