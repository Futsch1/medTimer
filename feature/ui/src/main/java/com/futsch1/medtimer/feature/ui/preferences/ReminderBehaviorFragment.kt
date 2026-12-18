package com.futsch1.medtimer.feature.ui.preferences

import android.app.AlarmManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.helpers.safeStartActivity
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.CANNOT_SKIP_REMINDERS
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.DISMISS_NOTIFICATION_ACTION
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.REMINDER_SCHEDULING_MODE
import com.futsch1.medtimer.core.domain.model.DismissNotificationAction
import com.futsch1.medtimer.core.domain.model.ReminderSchedulingMode
import com.futsch1.medtimer.core.ui.preferences.MedTimerPreferenceFragment
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ReminderBehaviorFragment : MedTimerPreferenceFragment() {
    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var alarmManager: AlarmManager

    @Inject
    lateinit var commandBus: ReminderCommandBus

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    private var awaitingExactAlarmPermission = false

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = preferencesDataSource

        setPreferencesFromResource(R.xml.reminder_behavior, rootKey)

        setupReminderScheduling()
        setupCannotSkipReminders()
        setupPreferencesLink(
            this,
            "weekend_mode",
            R.id.action_reminderBehaviorFragment_to_weekendModePreferencesFragment
        )
        setupPreferencesLink(
            this,
            "repeat_reminders_preferences",
            R.id.action_reminderBehaviorFragment_to_repeatRemindersPreferencesFragment
        )
    }

    override fun onResume() {
        super.onResume()
        resumeReminderScheduling()
    }

    private fun setupReminderScheduling() {
        val preference = preferenceScreen.findPreference<ListPreference>(REMINDER_SCHEDULING_MODE) ?: return
        preference.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, newValue ->
            val mode = ReminderSchedulingMode.entries.firstOrNull { it.name == newValue }
                ?: return@OnPreferenceChangeListener false
            preferencesDataSource.setReminderSchedulingMode(mode)
            preference.value = mode.name
            if (mode != ReminderSchedulingMode.BEST_EFFORT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                showExactReminderDialog()
            }
            requestReschedule()
            false
        }
    }

    private fun setupCannotSkipReminders() {
        preferenceScreen.findPreference<Preference>(CANNOT_SKIP_REMINDERS)?.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, value ->
                if (true == value && preferencesDataSource.preferences.value.dismissNotificationAction == DismissNotificationAction.SKIP) {
                    preferencesDataSource.putString(DISMISS_NOTIFICATION_ACTION, "1")
                    findPreference<ListPreference>(DISMISS_NOTIFICATION_ACTION)?.value = "1"
                }
                true
            }
    }

    private fun requestReschedule() {
        applicationScope.launch { commandBus.scheduleNextNotification() }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private fun showExactReminderDialog() {
        if (!alarmManager.canScheduleExactAlarms()) {
            awaitingExactAlarmPermission = true
            val builder = MaterialAlertDialogBuilder(requireActivity())
            builder.setMessage(com.futsch1.medtimer.core.ui.R.string.enable_alarm_dialog)
            builder.setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ ->
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                safeStartActivity(context, intent)
            }
            builder.setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel) { _, _ ->
                try {
                    resetReminderSchedulingAndReload()
                    awaitingExactAlarmPermission = false
                    requestReschedule()
                } catch (_: IllegalStateException) {
                    // Intentionally empty (monkey test can cause this to fail)
                }
            }
            val d = builder.create()
            d.show()
        }
    }

    private fun resetReminderSchedulingAndReload() {
        preferencesDataSource.setReminderSchedulingMode(ReminderSchedulingMode.BEST_EFFORT)
        findPreference<ListPreference>(REMINDER_SCHEDULING_MODE)?.value = ReminderSchedulingMode.BEST_EFFORT.name
    }

    private fun resumeReminderScheduling() {
        val wasAwaitingPermission = awaitingExactAlarmPermission
        awaitingExactAlarmPermission = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms() &&
            preferencesDataSource.preferences.value.reminderSchedulingMode != ReminderSchedulingMode.BEST_EFFORT
        ) {
            resetReminderSchedulingAndReload()
            requestReschedule()
        } else if (wasAwaitingPermission) {
            requestReschedule()
        }
    }
}