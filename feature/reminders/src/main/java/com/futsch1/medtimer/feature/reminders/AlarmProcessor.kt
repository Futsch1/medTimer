package com.futsch1.medtimer.feature.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ReminderSchedulingMode
import com.futsch1.medtimer.feature.reminders.ReminderProcessorBroadcastReceiver.Companion.receiverPermission
import com.futsch1.medtimer.feature.reminders.api.notificationData.ReminderNotificationData
import com.futsch1.medtimer.feature.reminders.api.notificationData.writeTo
import com.futsch1.medtimer.feature.reminders.notificationData.toPendingIntent
import com.futsch1.medtimer.feature.reminders.widgets.WidgetUpdateReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject

class AlarmProcessor @Inject constructor(
    @param:ApplicationContext
    private val context: Context,
    private val alarmManager: AlarmManager,
    private val timeAccess: TimeAccess,
    private val preferencesDataSource: PreferencesDataSource
) {

    // Slot 0 — owns the next-scheduled-reminder alarm.
    // AlarmManager.set with same PendingIntent atomically replaces, so no explicit cancel.
    suspend fun setNextReminderAlarm(
        scheduledReminderNotificationData: ReminderNotificationData,
        reminderNotificationProcessor: ReminderNotificationProcessor
    ): Boolean {
        scheduledReminderNotificationData.remindInstant =
            adjustTimestamp(timeAccess, scheduledReminderNotificationData.remindInstant)

        if (!scheduledReminderNotificationData.remindInstant.isAfter(timeAccess.now())) {
            Log.i(
                LogTags.REMINDER,
                String.format("Show reminder notification now: %s", scheduledReminderNotificationData)
            )
            reminderNotificationProcessor.processReminders(scheduledReminderNotificationData)
            return false
        }

        scheduleAlarm(
            scheduledReminderNotificationData.remindInstant,
            scheduledReminderNotificationData.toPendingIntent(context)
        )

        Log.i(
            LogTags.REMINDER,
            String.format("Set alarm for reminder notification: %s", scheduledReminderNotificationData)
        )

        updateNextReminderWidget()

        return true
    }

    // Per-event slots — snooze/repeat/show/location-snooze. Leaves slot 0 untouched.
    fun setSecondaryAlarm(reminderNotificationData: ReminderNotificationData): Boolean {
        lastSecondaryAlarmForTests = reminderNotificationData.remindInstant
        reminderNotificationData.remindInstant = adjustTimestamp(timeAccess, reminderNotificationData.remindInstant)

        for (reminderEventId in reminderNotificationData.reminderEventIds) {
            if (reminderEventId != 0) {
                cancelPendingReminderNotifications(reminderEventId)
            }
        }

        if (!reminderNotificationData.remindInstant.isAfter(timeAccess.now())) {
            Log.i(
                LogTags.REMINDER,
                String.format("Show reminder notification now: %s", reminderNotificationData)
            )
            val reminderIntent = getReminderAction(context)
            reminderNotificationData.writeTo(reminderIntent)
            context.sendBroadcast(reminderIntent, receiverPermission(context))
            return false
        }

        scheduleAlarm(reminderNotificationData.remindInstant, reminderNotificationData.toPendingIntent(context))

        Log.i(
            LogTags.REMINDER,
            String.format("Set secondary alarm for reminder notification: %s", reminderNotificationData)
        )

        updateNextReminderWidget()

        return true
    }

    private fun scheduleAlarm(instant: Instant, pendingIntent: PendingIntent) {
        val triggerAtMillis = instant.toEpochMilli()

        if (canScheduleExactAlarms() && preferencesDataSource.preferences.value.reminderSchedulingMode == ReminderSchedulingMode.EXACT) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else if (canScheduleExactAlarms() && preferencesDataSource.preferences.value.reminderSchedulingMode == ReminderSchedulingMode.ALARM) {
            val showIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(context.packageName),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun cancelNextReminder() {
        val intent = getReminderAction(context)
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        alarmManager.cancel(pendingIntent)
    }

    fun cancelPendingReminderNotifications(reminderEventId: Int) {
        alarmManager.cancel(
            PendingIntent.getBroadcast(
                context, reminderEventId,
                getReminderAction(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        Log.d(LogTags.REMINDER, "Cancel pending reminder notification alarms for reID $reminderEventId")
    }

    fun cancelPendingReminderNotifications(reminderNotificationData: ReminderNotificationData) {
        for (id in reminderNotificationData.reminderEventIds) {
            cancelPendingReminderNotifications(id)
        }
    }

    private fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun updateNextReminderWidget() {
        val intent = Intent(context, WidgetUpdateReceiver::class.java).apply {
            action = "com.futsch1.medtimer.NEXT_REMINDER_WIDGET_UPDATE"
        }

        context.sendBroadcast(intent, receiverPermission(context))
    }

    companion object {
        fun adjustTimestamp(timeAccess: TimeAccess, instant: Instant): Instant {
            return if (delay >= 0) {
                Log.d(LogTags.REMINDER, "Debug schedule reminder in $delay milliseconds")
                val instantDebug = timeAccess.now().plusMillis(delay)
                repeats -= 1
                if (repeats < 0) {
                    delay = -1
                }
                instantDebug
            } else {
                instant
            }
        }

        var delay: Long = -1
        var repeats: Int = -1

        /**
         * Test-only seam: the time the last per-event alarm (a snooze, a repeat) was asked for, before
         * [adjustTimestamp] moves it, so a test can check the interval without waiting it out.
         */
        @Volatile
        var lastSecondaryAlarmForTests: Instant? = null
    }
}
