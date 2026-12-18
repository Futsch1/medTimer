package com.futsch1.medtimer.feature.ui.preferences

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.helpers.safeStartActivity
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.CANNOT_SKIP_REMINDERS
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.DISMISS_NOTIFICATION_ACTION
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.OVERRIDE_DND
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.REMINDER_SCHEDULING_MODE
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.STICKY_ON_LOCKSCREEN
import com.futsch1.medtimer.core.domain.model.DismissNotificationAction
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.domain.model.ReminderSchedulingMode
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.AppOptionsActions
import com.futsch1.medtimer.feature.ui.AppOptionsActionsFactory
import com.futsch1.medtimer.feature.ui.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationSettingsFragment : PreferencesFragment() {
    @Inject
    lateinit var appOptionsActionsFactory: AppOptionsActionsFactory

    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var powerManager: PowerManager

    @Inject
    lateinit var alarmManager: AlarmManager

    @Inject
    lateinit var notificationManager: NotificationManager

    @Inject
    lateinit var commandBus: ReminderCommandBus

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    private var awaitingExactAlarmPermission = false
    private lateinit var appOptionsActions: AppOptionsActions

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appOptionsActions = appOptionsActionsFactory.create(this)
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = preferencesDataSource

        setPreferencesFromResource(R.xml.notification_settings, rootKey)

        setupNotificationSettings()
        setupReminderScheduling()
        setupBatteryOptimization()
        preferenceScreen.findPreference<Preference>("notifications_missing_or_late")?.setOnPreferenceClickListener {
            appOptionsActions.openHelp("notifications-missing-or-late")
            true
        }

        setupPreferencesLink(
            this,
            "repeat_reminders_preferences",
            R.id.action_notificationSettingsFragment_to_repeatRemindersPreferencesFragment
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            preferenceScreen.findPreference<Preference?>(STICKY_ON_LOCKSCREEN)?.isVisible = false
        }
    }


    private fun setupNotificationSettings() {
        var preference =
            preferenceScreen.findPreference<Preference?>("notification_settings_high")
        if (preference != null) {
            setupNotificationSettingsPreference(preference, Medicine.ReminderChannel.HIGH)
        }
        preference =
            preferenceScreen.findPreference("notification_settings_default")
        if (preference != null) {
            setupNotificationSettingsPreference(preference, Medicine.ReminderChannel.DEFAULT)
        }
        preference =
            preferenceScreen.findPreference("notification_settings_out_of_stock")
        if (preference != null) {
            setupNotificationSettingsPreference(preference, Medicine.ReminderChannel.OUT_OF_STOCK)
        }
        preferenceScreen.findPreference<Preference>(OVERRIDE_DND)?.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, value ->
                if (true == value) {
                    showDndPermissions()
                }
                true
            }
        preferenceScreen.findPreference<Preference>(CANNOT_SKIP_REMINDERS)?.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, value ->
                if (true == value && preferencesDataSource.preferences.value.dismissNotificationAction == DismissNotificationAction.SKIP) {
                    preferencesDataSource.putString(DISMISS_NOTIFICATION_ACTION, "1")
                    findPreference<ListPreference>(DISMISS_NOTIFICATION_ACTION)?.value = "1"
                }
                true
            }
    }


    private fun setupNotificationSettingsPreference(
        preference: Preference,
        reminderChannel: Medicine.ReminderChannel
    ) {
        preference.onPreferenceClickListener = Preference.OnPreferenceClickListener { _ ->
            val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
            intent.putExtra(Settings.EXTRA_CHANNEL_ID, reminderChannel.channelId)
            startActivity(intent)
            true
        }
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

    private fun requestReschedule() {
        applicationScope.launch { commandBus.scheduleNextNotification() }
    }

    @SuppressLint("BatteryLife")
    private fun setupBatteryOptimization() {
        val preference = preferenceScreen.findPreference<Preference?>("ignore_battery_optimization")

        if (powerManager.isIgnoringBatteryOptimizations(requireContext().packageName)) {
            preference?.isVisible = false
        } else {
            preference?.isVisible = true
            preference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { _ ->
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                intent.data = "package:${requireContext().packageName}".toUri()
                safeStartActivity(context, intent)
                true
            }
        }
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

    private fun cancelOverrideDnd() {
        try {
            preferenceManager.preferenceDataStore?.putBoolean(OVERRIDE_DND, false)
        } catch (_: IllegalStateException) {
            // Intentionally empty (monkey test can cause this to fail)
        }
    }


    private fun showDndPermissions() {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            val builder = MaterialAlertDialogBuilder(requireActivity())
            builder.setMessage(com.futsch1.medtimer.core.ui.R.string.enable_dnd_dialog)
            builder.setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ ->
                val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                startActivity(intent)
            }

            builder.setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel) { _, _ -> cancelOverrideDnd() }
            builder.show()
        }
    }

    override fun onResume() {
        super.onResume()
        resumeReminderScheduling()
        resumeOverrideDnd()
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

    private fun resumeOverrideDnd() {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            preferenceManager.preferenceDataStore?.putBoolean(OVERRIDE_DND, false)
        }
    }

    override fun onDestroy() {
        appOptionsActions.onDestroy()
        super.onDestroy()
    }
}
