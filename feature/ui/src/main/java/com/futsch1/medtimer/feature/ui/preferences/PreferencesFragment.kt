package com.futsch1.medtimer.feature.ui.preferences

import android.os.Bundle
import androidx.annotation.IdRes
import androidx.navigation.Navigation.findNavController
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.futsch1.medtimer.core.ui.preferences.MedTimerPreferenceFragment
import com.futsch1.medtimer.feature.ui.AppOptionsActions
import com.futsch1.medtimer.feature.ui.AppOptionsActionsFactory
import com.futsch1.medtimer.feature.ui.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

fun setupPreferencesLink(
    fragment: PreferenceFragmentCompat,
    preferenceKey: String,
    @IdRes actionId: Int
) {
    val preference = fragment.findPreference<Preference?>(preferenceKey)
    preference?.onPreferenceClickListener = Preference.OnPreferenceClickListener { _ ->
        val navController = findNavController(fragment.requireView())
        try {
            navController.navigate(actionId)
        } catch (_: IllegalArgumentException) {
            // Intentionally empty (monkey test can cause this to fail)
        }
        true
    }
}

@AndroidEntryPoint
class PreferencesFragment : MedTimerPreferenceFragment() {
    @Inject
    lateinit var appOptionsActionsFactory: AppOptionsActionsFactory

    private lateinit var appOptionsActions: AppOptionsActions

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appOptionsActions = appOptionsActionsFactory.create(this)
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.root_preferences, rootKey)

        setupPreferencesLink(
            this,
            "reminder_behavior",
            R.id.action_preferencesFragment_to_reminderBehaviorFragment
        )
        setupPreferencesLink(
            this,
            "notifications",
            R.id.action_preferencesFragment_to_notificationsFragment
        )
        setupPreferencesLink(
            this,
            "alarms_and_snooze",
            R.id.action_preferencesFragment_to_alarmsAndSnoozeFragment
        )
        setupPreferencesLink(
            this,
            "overview",
            R.id.action_preferencesFragment_to_overviewSettingsFragment
        )
        setupPreferencesLink(
            this,
            "privacy_and_security",
            R.id.action_preferencesFragment_to_privacyPreferencesFragment
        )
        setupPreferencesLink(
            this,
            "general_and_system",
            R.id.action_preferencesFragment_to_generalSystemFragment
        )

        preferenceScreen.findPreference<Preference>("notifications_missing_or_late")?.setOnPreferenceClickListener {
            appOptionsActions.openHelp("notifications-missing-or-late")
            true
        }
    }

    override fun onDestroy() {
        appOptionsActions.onDestroy()
        super.onDestroy()
    }
}