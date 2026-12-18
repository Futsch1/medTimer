package com.futsch1.medtimer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.adevinta.android.barista.rule.flaky.AllowFlaky
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.CANNOT_SKIP_REMINDERS
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.DISMISS_NOTIFICATION_ACTION
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.LOCATION_SNOOZE_ENABLED
import com.futsch1.medtimer.core.datastore.PreferencesDataSource.Companion.SECURE_WINDOW
import com.futsch1.medtimer.core.location.GeofenceRegistrar
import com.futsch1.medtimer.core.ui.R
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import javax.inject.Inject

/** Focused coverage for settings navigation and preference-specific behavior. */
@HiltAndroidTest
class SettingsTest : MedTimerTestBase() {
    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var geofenceRegistrar: GeofenceRegistrar

    @Test
    @AllowFlaky(attempts = 3)
    fun settingsShowEveryCategory() {
        menus.clickAppOption(R.string.tab_settings)

        // The troubleshooting help link sits directly in the settings root.
        preferences.assertRow(R.string.notifications_missing_or_late)
        preferences.leave(1)

        settings.inSection(R.string.reminder_behavior) {
            preferences.assertRow(R.string.weekend_mode)
        }
        settings.inSection(R.string.notifications) {
            preferences.assertRow(R.string.big_notifications)
        }
        settings.inSection(R.string.alarms_and_snooze) {
            preferences.assertRow(R.string.snooze_duration)
        }
        settings.inSection(R.string.tab_overview) {
            preferences.assertRow(R.string.group_overview_events)
        }
        settings.inSection(R.string.privacy_and_security) {
            preferences.assertRow(R.string.hide_med_name)
        }
        settings.inSection(R.string.general_and_system) {
            preferences.assertRow(R.string.theme)
        }
    }

    @Test
    fun cancelingDndAccessRequestLeavesOverrideDisabled() {
        settings.inSection(R.string.notifications) {
            preferences.click(R.string.override_dnd)
            dialogs.assertContains(getString(R.string.enable_dnd_dialog))
            dialogs.cancel()
            preferences.assertSwitchNotChecked(R.string.override_dnd)
        }
    }

    @Test
    fun cannotSkipRemindersChangesSkipDismissalActionToSnooze() {
        preferencesDataSource.putBoolean(CANNOT_SKIP_REMINDERS, false)
        preferencesDataSource.putString(DISMISS_NOTIFICATION_ACTION, "0")

        try {
            settings.inSection(R.string.reminder_behavior) {
                preferences.click(R.string.reminders_cannot_be_skipped)
                preferences.assertSummary(R.string.dismiss_notification_action, getString(R.string.snooze))
            }
        } finally {
            preferencesDataSource.putBoolean(CANNOT_SKIP_REMINDERS, false)
            preferencesDataSource.putString(DISMISS_NOTIFICATION_ACTION, "0")
        }
    }

    @Test
    @AllowFlaky(attempts = 3)
    fun cancelingInitialLocationPermissionRequestResetsSnooze() {
        val activity = baristaRule.activityTestRule.activity
        assumeTrue(geofenceRegistrar.isSupported && geofenceRegistrar.isLocationServiceAvailable())
        assumeTrue(
            ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) !=
                PackageManager.PERMISSION_GRANTED
        )
        preferencesDataSource.putBoolean(LOCATION_SNOOZE_ENABLED, false)
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

        settings.inSection(R.string.alarms_and_snooze) {
            preferences.click(R.string.location_snooze)
            dialogs.assertContains(getString(R.string.location_snooze_permission_disclosure))
            dialogs.confirm(retryIfStillVisible = false)
            val permissionDialogPackage =
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.P) {
                    "com.android.packageinstaller"
                } else {
                    "com.android.permissioncontroller"
                }
            val denyButton = By.res(permissionDialogPackage, "permission_deny_button")
            assertTrue(
                "Location permission prompt should be visible",
                device.wait(Until.hasObject(denyButton), 5_000)
            )
            device.findObject(denyButton).click()
            preferences.assertSwitchNotChecked(R.string.location_snooze)
        }
    }

    @Test
    fun blockScreenCaptureSettingUpdatesWindowFlag() {
        val activity = baristaRule.activityTestRule.activity
        preferencesDataSource.putBoolean(SECURE_WINDOW, false)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        try {
            var enabledWithSecureFlag = false
            var disabledWithSecureFlagCleared = false
            settings.inSection(R.string.privacy_and_security) {
                preferences.click(R.string.block_screen_capture)
                enabledWithSecureFlag =
                    activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
                preferences.click(R.string.block_screen_capture)
                disabledWithSecureFlagCleared =
                    activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE == 0
            }
            assertTrue("Enabling block screen capture must set FLAG_SECURE", enabledWithSecureFlag)
            assertTrue("Disabling block screen capture must clear FLAG_SECURE", disabledWithSecureFlagCleared)
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            preferencesDataSource.putBoolean(SECURE_WINDOW, false)
        }
    }

    @Test
    fun settingsHelpLinkOpensNotificationsArticle() {
        menus.clickAppOption(R.string.tab_settings)
        preferences.click(R.string.notifications_missing_or_late)

        help.assertArticleDisplayed("Notifications missing or late")
    }
}