package com.futsch1.medtimer.symptoms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.futsch1.medtimer.core.common.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class SymptomReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: SymptomReminderScheduler
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val target = intent.getLongExtra(TARGET, 0L)
        if (target <= 0L) return
        val result = goAsync()
        scope.launch {
            try {
                scheduler.due(Instant.ofEpochMilli(target))
            } finally {
                result.finish()
            }
        }
    }

    internal companion object {
        const val TARGET = "symptom_reminder_target"
    }
}
