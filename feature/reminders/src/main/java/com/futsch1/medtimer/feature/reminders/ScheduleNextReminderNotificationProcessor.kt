package com.futsch1.medtimer.feature.reminders

import android.util.Log
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.time.TimeAccess
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.repository.MedicineRepository
import com.futsch1.medtimer.core.domain.repository.ReminderEventRepository
import com.futsch1.medtimer.feature.reminders.api.notificationData.ReminderNotificationData
import com.futsch1.medtimer.feature.reminders.api.scheduling.ReminderScheduler
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduleNextReminderNotificationProcessor @Inject constructor(
    private val alarmProcessor: AlarmProcessor,
    private val reminderNotificationProcessor: ReminderNotificationProcessor,
    private val medicineRepository: MedicineRepository,
    private val reminderEventRepository: ReminderEventRepository,
    private val timeAccess: TimeAccess,
    private val preferencesDataSource: PreferencesDataSource,
    private val simulatedRemindersRepository: SimulatedRemindersRepository
) {
    private val mutex = Mutex()

    suspend fun scheduleNextReminder() {
        simulatedRemindersRepository.triggerCalculation()
        mutex.withLock {
            val medicines = medicineRepository.getAll()
            val attemptedSchedules = mutableSetOf<Pair<List<Int>, Instant>>()

            repeat(MAX_SCHEDULING_ATTEMPTS) {
                val reminderEvents = reminderEventRepository.getForScheduling(medicines)
                Log.d(
                    LogTags.REMINDER,
                    "Schedule next reminders, considering events ${reminderEvents.map { it.reminderEventId }}"
                )

                val scheduledReminders =
                    ReminderScheduler(timeAccess, preferencesDataSource).schedule(
                        medicines,
                        reminderEvents
                    )
                if (scheduledReminders.isEmpty()) {
                    Log.d(LogTags.REMINDER, "No reminders scheduled")
                    alarmProcessor.cancelNextReminder()
                    return
                }

                val data = ReminderNotificationData.fromScheduledReminders(
                    if (preferencesDataSource.preferences.value.combineNotifications) scheduledReminders
                    else listOf(scheduledReminders[0])
                )

                val schedule = data.reminderIds.sorted() to data.remindInstant
                if (!attemptedSchedules.add(schedule)) {
                    Log.e(LogTags.REMINDER, "Stopping reminder scheduling because $data was already attempted")
                    return
                }

                if (alarmProcessor.setNextReminderAlarm(data, reminderNotificationProcessor)) {
                    return
                }
            }

            Log.e(LogTags.REMINDER, "Unable to schedule a future reminder after $MAX_SCHEDULING_ATTEMPTS unique attempts")
        }
    }

    private companion object {
        const val MAX_SCHEDULING_ATTEMPTS = 100
    }
}
