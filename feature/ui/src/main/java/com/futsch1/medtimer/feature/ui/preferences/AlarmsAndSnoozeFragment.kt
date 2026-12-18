package com.futsch1.medtimer.feature.ui.preferences

import android.Manifest
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.net.toUri
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.futsch1.medtimer.core.common.helpers.safeStartActivity
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.LOCATION_SNOOZE_ENABLED
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.SNOOZE_DURATION
import com.futsch1.medtimer.core.domain.model.HomeLocation
import com.futsch1.medtimer.core.location.GeofenceRegistrar
import com.futsch1.medtimer.core.location.LocationProvider
import com.futsch1.medtimer.core.ui.Interval
import com.futsch1.medtimer.core.ui.preferences.MedTimerPreferenceFragment
import com.futsch1.medtimer.feature.ui.R
import com.futsch1.medtimer.feature.ui.helpers.TextInputDialogBuilder
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class AlarmsAndSnoozeFragment : MedTimerPreferenceFragment() {
    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var geofenceRegistrar: GeofenceRegistrar

    @Inject
    lateinit var locationProvider: LocationProvider

    private lateinit var requestFineLocationLauncher: ActivityResultLauncher<String>
    private lateinit var requestBackgroundLocationLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        parentFragmentManager.setFragmentResultListener(
            RingtonePreferenceDialogFragment.RESULT,
            this
        ) { _, result ->
            val key = result.getString(RingtonePreferenceDialogFragment.KEY_PREFERENCE)
                ?: return@setFragmentResultListener
            val preference = preferenceManager.findPreference<RingtonePreference>(key)
                ?: return@setFragmentResultListener
            preference.setRingtone(
                result.getString(RingtonePreferenceDialogFragment.KEY_URI)?.let(Uri::parse)
            )
        }
        requestFineLocationLauncher = registerForActivityResult(RequestPermission()) { granted ->
            when {
                granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !geofenceRegistrar.hasRequiredPermissions() -> showBackgroundLocationRationale()
                granted -> onLocationPermissionsGranted()
                else -> resetLocationSnooze()
            }
        }
        requestBackgroundLocationLauncher = registerForActivityResult(RequestPermission()) { granted ->
            if (granted) {
                onLocationPermissionsGranted()
            } else {
                resetLocationSnooze()
            }
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = preferencesDataSource

        setPreferencesFromResource(R.xml.alarms_and_snooze, rootKey)

        setupSnoozeDuration()
        setupLocationSnooze()
        setupHomeLocation()
        setupShowOnMap()
    }

    override fun onDisplayPreferenceDialog(preference: Preference) {
        if (preference is RingtonePreference) {
            RingtonePreferenceDialogFragment.newInstance(preference).show(
                parentFragmentManager,
                preference.key
            )
        } else {
            super.onDisplayPreferenceDialog(preference)
        }
    }

    private fun setupSnoozeDuration() {
        val preference = preferenceScreen.findPreference<ListPreference>(SNOOZE_DURATION) ?: return
        preference.summaryProvider = Preference.SummaryProvider<ListPreference> { pref ->
            snoozeDurationSummary(pref.value, pref.entries, pref.entryValues) { minutes -> Interval(minutes).toTranslatedString(requireContext()) }
        }
        preference.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, newValue ->
            if (newValue != SET_SNOOZE_DURATION_VALUE) {
                return@OnPreferenceChangeListener true
            }
            TextInputDialogBuilder(requireActivity())
                .title(com.futsch1.medtimer.core.ui.R.string.snooze_duration)
                .hint(com.futsch1.medtimer.core.ui.R.string.minutes_string)
                .initialText(preference.value?.takeIf { parseSnoozeMinutes(it) != null } ?: "")
                .inputType(InputType.TYPE_CLASS_NUMBER)
                .textSink { text -> parseSnoozeMinutes(text)?.let { preference.value = it.toString() } }
                .show()
            false
        }
    }

    private fun setupLocationSnooze() {
        val preference = preferenceScreen.findPreference<SwitchPreferenceCompat>(LOCATION_SNOOZE_ENABLED) ?: return
        if (!geofenceRegistrar.isSupported) {
            preference.isVisible = false
            updateLocationPrefsVisibility(false)
            return
        }
        updateLocationPrefsVisibility(preference.isChecked)
        preference.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, newValue ->
            if (newValue == true) {
                if (!geofenceRegistrar.isLocationServiceAvailable()) {
                    showInfoDialog(com.futsch1.medtimer.core.ui.R.string.location_snooze_no_play_services)
                    return@OnPreferenceChangeListener false
                }
                showLocationPermissionDisclosure()
            } else {
                geofenceRegistrar.unregisterHomeGeofence()
                updateLocationPrefsVisibility(false)
            }
            true
        }
    }

    private fun showLocationPermissionDisclosure() {
        MaterialAlertDialogBuilder(requireActivity())
            .setMessage(com.futsch1.medtimer.core.ui.R.string.location_snooze_permission_disclosure)
            .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ ->
                requestFineLocationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel, null)
            .show()
    }

    private fun setupHomeLocation() {
        val pref = preferenceScreen.findPreference<Preference>("home_location") ?: return
        pref.onPreferenceClickListener = Preference.OnPreferenceClickListener { _ ->
            fetchCurrentLocationAndConfirm()
            true
        }
    }

    private fun setupShowOnMap() {
        val pref = preferenceScreen.findPreference<Preference>("show_home_location_on_map") ?: return
        pref.onPreferenceClickListener = Preference.OnPreferenceClickListener { _ ->
            val loc = preferencesDataSource.preferences.value.homeLocation ?: return@OnPreferenceClickListener true
            val uri = "geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}".toUri()
            safeStartActivity(context, Intent(Intent.ACTION_VIEW, uri))
            true
        }
    }

    private fun fetchCurrentLocationAndConfirm() {
        var cancelLocation: (() -> Unit)? = null
        val progressDialog: AlertDialog = MaterialAlertDialogBuilder(requireActivity())
            .setMessage(com.futsch1.medtimer.core.ui.R.string.determining_location)
            .setCancelable(false)
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel) { _, _ -> cancelLocation?.invoke() }
            .show()

        cancelLocation = locationProvider.getCurrentLocation(
            onSuccess = { location ->
                if (isAdded) progressDialog.dismiss()
                if (location != null) showSetHomeLocationDialog(location)
                else showInfoDialog(com.futsch1.medtimer.core.ui.R.string.home_location_error)
            },
            onFailure = {
                if (isAdded) progressDialog.dismiss()
                showInfoDialog(com.futsch1.medtimer.core.ui.R.string.home_location_error)
            }
        )
    }

    private fun showSetHomeLocationDialog(location: Location) {
        val lat = String.format(Locale.US, "%.5f", location.latitude)
        val lon = String.format(Locale.US, "%.5f", location.longitude)
        MaterialAlertDialogBuilder(requireActivity())
            .setMessage(getString(com.futsch1.medtimer.core.ui.R.string.set_home_location_confirm, lat, lon))
            .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ ->
                preferencesDataSource.saveHomeLocation(HomeLocation(location.latitude, location.longitude))
                updateLocationPrefsVisibility(true)
                if (preferencesDataSource.preferences.value.homeLocation != null && !geofenceRegistrar.registerHomeGeofence(
                        null,
                        ::onGeofenceRegistrationFailed
                    )
                ) {
                    onGeofenceRegistrationFailed()
                }
            }
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel, null)
            .show()
    }

    private fun updateLocationPrefsVisibility(locationSnoozeEnabled: Boolean) {
        val homeLocPref = preferenceScreen.findPreference<Preference>("home_location") ?: return
        val mapPref = preferenceScreen.findPreference<Preference>("show_home_location_on_map") ?: return
        val hasHomeLocation = preferencesDataSource.preferences.value.homeLocation != null

        homeLocPref.isVisible = locationSnoozeEnabled
        homeLocPref.summary = if (hasHomeLocation) getString(com.futsch1.medtimer.core.ui.R.string.home_location_set)
        else getString(com.futsch1.medtimer.core.ui.R.string.home_location_not_set)

        mapPref.isVisible = locationSnoozeEnabled && hasHomeLocation
    }

    private fun showInfoDialog(@StringRes messageRes: Int) {
        if (!isAdded) return
        MaterialAlertDialogBuilder(requireActivity())
            .setMessage(messageRes)
            .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok, null)
            .show()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun showBackgroundLocationRationale() {
        MaterialAlertDialogBuilder(requireActivity())
            .setMessage(com.futsch1.medtimer.core.ui.R.string.location_snooze_background_permission)
            .setPositiveButton(com.futsch1.medtimer.core.ui.R.string.ok) { _, _ ->
                requestBackgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
            .setNegativeButton(com.futsch1.medtimer.core.ui.R.string.cancel) { _, _ ->
                resetLocationSnooze()
            }
            .show()
    }

    private fun onLocationPermissionsGranted() {
        updateLocationPrefsVisibility(true)
        // Try registering to check if it would work, unregister immediately
        if (preferencesDataSource.preferences.value.homeLocation != null && !geofenceRegistrar.registerHomeGeofence(
                { geofenceRegistrar.unregisterHomeGeofence() },
                ::onGeofenceRegistrationFailed
            )
        ) {
            onGeofenceRegistrationFailed()
        }
    }

    private fun onGeofenceRegistrationFailed() {
        showInfoDialog(com.futsch1.medtimer.core.ui.R.string.location_snooze_no_play_services)
        resetLocationSnooze()
    }

    override fun onResume() {
        super.onResume()
        if (!geofenceRegistrar.isSupported) return
        val pref = findPreference<SwitchPreferenceCompat>(LOCATION_SNOOZE_ENABLED) ?: return
        if (pref.isChecked && !geofenceRegistrar.hasRequiredPermissions()) {
            resetLocationSnooze()
            geofenceRegistrar.unregisterHomeGeofence()
        }
        updateLocationPrefsVisibility(pref.isChecked)
    }

    private fun resetLocationSnooze() {
        preferenceManager.preferenceDataStore?.putBoolean(LOCATION_SNOOZE_ENABLED, false)
        findPreference<SwitchPreferenceCompat>(LOCATION_SNOOZE_ENABLED)?.isChecked = false
        updateLocationPrefsVisibility(false)
    }
}