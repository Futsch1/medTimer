package com.futsch1.medtimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.symptoms.SymptomReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TimeChangeReceiver : BroadcastReceiver() {

    @Inject
    lateinit var commandBus: ReminderCommandBus

    @Inject
    lateinit var symptomReminderScheduler: SymptomReminderScheduler

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_TIME_CHANGED && intent.action != Intent.ACTION_TIMEZONE_CHANGED) {
            return
        }
        Log.i(LogTags.AUTOSTART, "Time or timezone changed (${intent.action}), requesting reschedule")
        val result = goAsync()
        applicationScope.launch {
            try {
                commandBus.scheduleNextNotification()
                symptomReminderScheduler.refresh()
            } finally {
                result.finish()
            }
        }
    }
}
