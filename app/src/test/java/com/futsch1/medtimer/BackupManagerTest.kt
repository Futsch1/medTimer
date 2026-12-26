package com.futsch1.medtimer

import android.app.AlarmManager
import android.app.NotificationManager
import android.net.Uri
import android.view.ContextThemeWrapper
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.backup.ReminderEventBackup
import com.futsch1.medtimer.core.domain.repository.BackupRepository
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.database.backup.BackupManager
import com.futsch1.medtimer.database.backup.JSONReminderEventBackup
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verifyBlocking
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@HiltAndroidTest
class BackupManagerTest {
    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @BindValue
    val mockPreferenceDataSource: PreferencesDataSource = mock()

    @BindValue
    val boundAlarmManager: AlarmManager = mock()

    @BindValue
    val boundNotificationManager: NotificationManager = mock()

    private val backupRepository: BackupRepository = mock()
    private val context = ContextThemeWrapper(
        RuntimeEnvironment.getApplication(),
        com.google.android.material.R.style.Theme_Material3_DayNight
    )

    @Test
    fun `should restore events when backup contains no medicines`() {
        restore("""{"events": ${eventsBackup("Medicine A")}}""")

        verifyBlocking(backupRepository) { insertReminderEvents(argThat { single().medicineName == "Medicine A" }) }
        assertEquals(context.getString(R.string.restore_successful), dialogMessage())
    }

    @Test
    fun `should not restore events when medicines in the backup are invalid`() {
        restore("""{"medicines": {"version": 1}, "events": ${eventsBackup("Medicine A")}}""")

        verifyBlocking(backupRepository, never()) { insertReminderEvents(any()) }
        assertEquals(context.getString(R.string.restore_failed), dialogMessage())
    }

    private fun eventsBackup(name: String) = JSONReminderEventBackup(backupRepository)
        .createBackupAsString(1, listOf(ReminderEventBackup().apply { medicineName = name }))

    private fun restore(json: String) {
        val uri = Uri.parse("content://backup/backup.json")
        shadowOf(context.contentResolver).registerInputStream(uri, json.byteInputStream())
        val lifecycleOwner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
        }

        BackupManager(
            context, lifecycleOwner, null, null, null, mockPreferenceDataSource, mock(), backupRepository,
            Dispatchers.Unconfined, Dispatchers.Unconfined
        ).fileSelected(uri)
    }

    private fun dialogMessage() =
        ShadowDialog.getLatestDialog().findViewById<TextView>(android.R.id.message).text.toString()
}
