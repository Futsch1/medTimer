package com.futsch1.medtimer.feature.ui.medicine

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.futsch1.medtimer.core.common.di.Dispatcher
import com.futsch1.medtimer.core.common.di.MedTimerDispatchers
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.repository.ReminderRepository
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.feature.ui.helpers.DeleteHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class LinkedReminderHandling @AssistedInject constructor(
    @Assisted val reminder: Reminder,
    private val reminderRepository: ReminderRepository,
    @Assisted private val coroutineScope: CoroutineScope,
    @param:Dispatcher(MedTimerDispatchers.IO) private val dispatcher: CoroutineDispatcher
) {
    @AssistedFactory
    fun interface Factory {
        fun create(reminder: Reminder, coroutineScope: CoroutineScope): LinkedReminderHandling
    }

    fun deleteReminder(context: Context, postYesAction: () -> Unit, postNoAction: () -> Unit) {
        DeleteHelper.deleteItem(context, R.string.are_you_sure_delete_reminder, {
            coroutineScope.launch(dispatcher) {
                reminderRepository.delete(reminder.id)
                Handler(Looper.getMainLooper()).post(postYesAction)
            }
        }, { Handler(Looper.getMainLooper()).post(postNoAction) })
    }

}

