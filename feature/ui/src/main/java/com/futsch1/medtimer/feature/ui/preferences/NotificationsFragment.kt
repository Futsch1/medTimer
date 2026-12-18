package com.futsch1.medtimer.feature.ui.preferences

import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.OVERRIDE_DND
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.STICKY_ON_LOCKSCREEN
import com.futsch1.medtimer.core.ui.preferences.MedTimerPreferenceFragment
import com.futsch1.medtimer.feature.ui.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class NotificationsFragment : MedTimerPreferenceFragment() {
    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var notificationManager: NotificationManager

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = preferencesDataSource

        setPreferencesFromResource(R.xml.notifications, rootKey)

        preferenceScreen.findPreference<Preference>(OVERRIDE_DND)?.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, value ->
                if (true == value) {
                    showDndPermissions()
                }
                true
            }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            preferenceScreen.findPreference<Preference?>(STICKY_ON_LOCKSCREEN)?.isVisible = false
        }
    }

    override fun onResume() {
        super.onResume()
        resumeOverrideDnd()
    }

    private fun cancelOverrideDnd() {
        try {
            preferenceManager.preferenceDataStore?.putBoolean(OVERRIDE_DND, false)
            preferenceScreen.findPreference<SwitchPreferenceCompat?>(OVERRIDE_DND)?.isChecked = false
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

    private fun resumeOverrideDnd() {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            preferenceManager.preferenceDataStore?.putBoolean(OVERRIDE_DND, false)
        }
    }
}