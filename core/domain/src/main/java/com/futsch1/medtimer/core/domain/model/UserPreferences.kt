package com.futsch1.medtimer.core.domain.model

import android.net.Uri
import android.provider.Settings
import java.time.LocalTime
import kotlin.time.Duration
import kotlin.time.DurationUnit
import kotlin.time.toDuration

enum class DismissNotificationAction {
    SKIP, SNOOZE, TAKE, NO_ACTION
}

enum class ThemeSetting {
    DEFAULT, ALTERNATIVE
}

enum class BackupInterval {
    NEVER, DAILY, WEEKLY, MONTHLY
}

data class UserPreferences(
    // Reminder settings
    val weekendStartTime: LocalTime,
    val weekendEndTime: LocalTime,
    val weekendMode: Boolean,
    val weekendDays: Set<String>,
    val reminderSchedulingMode: ReminderSchedulingMode,
    val repeatReminders: Boolean,
    val numberOfRepetitions: Int,
    val repeatDelay: Duration,
    val snoozeDuration: Duration,
    val overrideDnd: Boolean,
    val stickyOnLockscreen: Boolean,
    val dismissNotificationAction: DismissNotificationAction,
    val cannotSkipReminders: Boolean,
    // Display settings
    val bigNotifications: Boolean,
    val combineNotifications: Boolean,
    val useRelativeDateTime: Boolean,
    val showTakenTimeInOverview: Boolean,
    val showRemindedTimeInOverview: Boolean,
    val showStockChangesInOverview: Boolean,
    val groupOverviewEvents: Boolean,
    val systemLocale: Boolean,
    val theme: ThemeSetting,
    // Security settings
    val hideMedicineName: Boolean,
    val appAuthentication: Boolean,
    val useSecureWindow: Boolean,
    val disableWidget: Boolean,
    // Alarm settings
    val alarmRingtone: Uri?,
    val alarmVolumeRampSeconds: Int,
    val noAlarmSoundWhenSilent: Boolean,
    val noVibrationWhenSilent: Boolean,
    // Automatic backup settings
    val automaticBackupInterval: BackupInterval,
    val automaticBackupDirectory: Uri?,
    // Location based snooze
    val locationBasedSnooze: Boolean,
    val homeLocation: HomeLocation?
) {
    companion object {
        fun default(): UserPreferences {
            return UserPreferences(
                weekendStartTime = LocalTime.of(0, 0),
                weekendEndTime = LocalTime.of(9, 0),
                weekendMode = false,
                weekendDays = emptySet(),
                reminderSchedulingMode = ReminderSchedulingMode.BEST_EFFORT,
                repeatReminders = false,
                numberOfRepetitions = 3,
                repeatDelay = 10.toDuration(DurationUnit.MINUTES),
                snoozeDuration = 15.toDuration(DurationUnit.MINUTES),
                overrideDnd = false,
                stickyOnLockscreen = false,
                dismissNotificationAction = DismissNotificationAction.SKIP,
                cannotSkipReminders = false,
                bigNotifications = false,
                combineNotifications = false,
                useRelativeDateTime = false,
                showTakenTimeInOverview = true,
                showRemindedTimeInOverview = true,
                showStockChangesInOverview = true,
                groupOverviewEvents = true,
                systemLocale = false,
                theme = ThemeSetting.DEFAULT,
                hideMedicineName = false,
                appAuthentication = false,
                useSecureWindow = false,
                disableWidget = false,
                alarmRingtone = Settings.System.DEFAULT_ALARM_ALERT_URI,
                alarmVolumeRampSeconds = 0,
                noAlarmSoundWhenSilent = false,
                noVibrationWhenSilent = false,
                automaticBackupInterval = BackupInterval.NEVER,
                automaticBackupDirectory = null,
                locationBasedSnooze = false,
                homeLocation = null
            )
        }
    }
}
