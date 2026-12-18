package com.futsch1.medtimer.feature.ui.preferences

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri
import androidx.preference.Preference
import com.futsch1.medtimer.core.common.helpers.safeStartActivity
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.THEME
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.ui.preferences.MedTimerPreferenceFragment
import com.futsch1.medtimer.feature.ui.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class GeneralSystemFragment : MedTimerPreferenceFragment() {
    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var powerManager: PowerManager

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = preferencesDataSource

        setPreferencesFromResource(R.xml.general_and_system, rootKey)

        setupNotificationChannels()
        setupBatteryOptimization()
        setupTheme()
    }

    private fun setupNotificationChannels() {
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

    private fun setupTheme() {
        val preference = preferenceScreen.findPreference<Preference?>(THEME)
        preference?.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, _ ->
                try {
                    val intent = Intent().setClassName(requireActivity(), "com.futsch1.medtimer.MainActivity")
                    intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    requireActivity().finish()
                    startActivity(intent)
                    return@OnPreferenceChangeListener true
                } catch (_: IllegalStateException) {
                    return@OnPreferenceChangeListener false
                }
            }
    }
}