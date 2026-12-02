package com.futsch1.medtimer.symptoms

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.futsch1.medtimer.MainActivity
import com.futsch1.medtimer.core.common.ActivityCodes
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.domain.repository.SymptomRepository
import com.futsch1.medtimer.core.ui.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SymptomReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: SymptomRepository,
    private val time: TimeAccess,
    private val preferences: PreferencesDataSource,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val prompts = context.getSharedPreferences("symptom_prompts", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    fun observeChanges() {
        scope.launch { repository.observe().collect { refresh() } }
    }

    suspend fun refresh() = mutex.withLock { schedule(repository.read(), time.now(), time.systemZone()) }

    suspend fun due(target: Instant) = mutex.withLock {
        val history = repository.read()
        val now = time.now()
        val zone = time.systemZone()
        val today = now.atZone(zone).toLocalDate()
        if (target.atZone(zone).toLocalDate() == today && !target.isAfter(now)) {
            val due = history.unloggedDaily(today).filter { symptom ->
                val planned = plannedFor(symptom, today, zone)
                planned in target..now && !wasPrompted(symptom, today)
            }
            if (due.isNotEmpty() && postNotification()) {
                prompts.edit {
                    due.forEach { putLong(it.id.toString(), today.toEpochDay()) }
                }
            }
        }
        schedule(history, now, zone)
    }

    private fun schedule(history: SymptomHistory, now: Instant, zone: ZoneId) {
        val today = now.atZone(zone).toLocalDate()
        val todayCandidates = history.unloggedDaily(today).filterNot { wasPrompted(it, today) }
            .map { plannedFor(it, today, zone) }.filter { it > now }
        val tomorrow = today.plusDays(1)
        val tomorrowCandidates = history.symptoms.filter { !it.archived && it.reminderMinute != null }.map { plannedFor(it, tomorrow, zone) }
        val next = (todayCandidates + tomorrowCandidates).minOrNull()
        val intent = Intent(context, SymptomReminderReceiver::class.java)
            .putExtra(SymptomReminderReceiver.TARGET, next?.toEpochMilli() ?: 0L)
        val operation = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (next == null) {
            alarms.cancel(operation)
            return
        }
        val exact = preferences.preferences.value.exactReminders &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms())
        if (exact) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), operation)
                return
            } catch (_: SecurityException) {
                // Android can withdraw exact-alarm permission between the check and the call.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), operation)
    }

    private fun wasPrompted(symptom: Symptom, day: LocalDate): Boolean =
        prompts.getLong(symptom.id.toString(), Long.MIN_VALUE) == day.toEpochDay()

    private fun postNotification(): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.symptoms), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ActivityCodes.LOG_SYMPTOM_ACTIVITY)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.clipboard_plus)
            .setContentTitle(context.getString(R.string.log_symptom))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) return false
        manager.notify(CHANNEL, 0, notification)
        return true
    }

    private companion object {
        const val CHANNEL = "symptom_reminders"
    }
}

internal fun SymptomHistory.unloggedDaily(day: LocalDate): List<Symptom> {
    val logged = logs.filter { it.day == day.toEpochDay() }.mapTo(mutableSetOf()) { it.symptomId }
    return symptoms.filter { !it.archived && it.reminderMinute != null && it.id !in logged }
}

internal fun plannedFor(symptom: Symptom, day: LocalDate, zone: ZoneId): Instant =
    day.atTime(LocalTime.ofSecondOfDay(checkNotNull(symptom.reminderMinute) * 60L)).atZone(zone).toInstant()
