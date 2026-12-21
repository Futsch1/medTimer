package com.futsch1.medtimer

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.biometric.BiometricManager
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.PersistentData
import com.futsch1.medtimer.core.domain.model.UserPreferences
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.reminders.command.CommandBusModule
import com.futsch1.medtimer.feature.ui.overview.OverviewFragment
import com.futsch1.medtimer.feature.ui.overview.ReminderNotificationTapHandler
import com.futsch1.medtimer.feature.ui.overview.VariableAmountHandler
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@HiltAndroidTest
@UninstallModules(CommandBusModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = HiltTestApplication::class)
class MainActivityTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @BindValue
    val autostartService: AutostartService = mock()

    @BindValue
    val preferencesDataSource: PreferencesDataSource = mock()

    @BindValue
    val persistentDataDataSource: PersistentDataDataSource = mock()

    @BindValue
    val variableAmountHandler: VariableAmountHandler = mock()

    @BindValue
    val customSnoozeHandler: CustomSnoozeHandler = mock()

    @BindValue
    val reminderNotificationTapHandler: ReminderNotificationTapHandler = mock()

    @BindValue
    val notificationManager: NotificationManager = mock()

    @BindValue
    val alarmManager: AlarmManager = mock()

    @BindValue
    val commandBus: ReminderCommandBus = mock()

    @Before
    fun setUp() {
        hiltRule.inject()
        whenever(preferencesDataSource.preferences).thenReturn(
            MutableStateFlow(UserPreferences.default().copy(appAuthentication = true))
        )
        whenever(persistentDataDataSource.data).thenReturn(
            MutableStateFlow(PersistentData.default().copy(introShown = true))
        )
    }

    @Test
    fun `authentication after state save defers navigation inflation until resume`() {
        val biometricManager = mock<BiometricManager>()
        var authenticationSucceeded: (() -> Unit)? = null
        mockConstruction(Biometrics::class.java) { _, context ->
            @Suppress("UNCHECKED_CAST")
            authenticationSucceeded = context.arguments()[2] as (() -> Unit)
        }.use {
            mockStatic(BiometricManager::class.java).use { mockedStatic ->
                mockedStatic.`when`<BiometricManager> {
                    BiometricManager.from(ArgumentMatchers.any(Context::class.java))
                }.thenReturn(biometricManager)
                whenever(biometricManager.canAuthenticate(ArgumentMatchers.anyInt()))
                    .thenReturn(BiometricManager.BIOMETRIC_SUCCESS)

                val controller = Robolectric.buildActivity(MainActivity::class.java).create()
                val activity = controller.get()
                whenever(activity.activityManager.runningAppProcesses).thenReturn(null)
                controller.start().resume().visible()
                shadowOf(Looper.getMainLooper()).idle()
                val onSuccess = assertNotNull(authenticationSucceeded)
                activity.supportFragmentManager.fragmentFactory = object : FragmentFactory() {
                    override fun instantiate(classLoader: ClassLoader, className: String): Fragment {
                        return if (className == OverviewFragment::class.java.name) {
                            Fragment()
                        } else {
                            super.instantiate(classLoader, className)
                        }
                    }
                }

                controller.pause()
                controller.saveInstanceState(Bundle())
                onSuccess()
                shadowOf(Looper.getMainLooper()).idle()

                assertNull(activity.findViewById(R.id.navHost))

                controller.resume().visible()
                shadowOf(Looper.getMainLooper()).idle()

                assertNotNull(activity.findViewById(R.id.navHost))
                controller.destroy()
            }
        }
    }
}
