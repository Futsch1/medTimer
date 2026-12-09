package com.futsch1.medtimer.feature.reminders.alarm

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.feature.reminders.R
import com.futsch1.medtimer.feature.reminders.api.notificationData.ReminderNotificationData
import com.futsch1.medtimer.feature.reminders.api.notificationData.writeTo
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds


@AndroidEntryPoint
class ReminderAlarmActivity : AppCompatActivity() {

    // Single-threaded executor ensures buildMediaPlayer, startAlarm, and pauseAlarm
    // run sequentially, preventing concurrent MediaPlayer state transitions.
    private val alarmExecutor = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var vibrator: Vibrator

    @Inject
    lateinit var audioManager: AudioManager

    private var mediaPlayer: MediaPlayer? = null
    private var alarmStartedAtElapsedRealtime: Long? = null

    @Volatile
    private var rampJob: Job? = null

    /**
     * A reminder that arrives while this screen is in front. Applying it immediately would
     * retarget the button the user is about to press. API 28 delivers that intent while the
     * screen is resumed; API 36 does not. It is shown once the screen moves to the background.
     */
    private var alarmIntentWhileResumed: Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)

        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())

        setContentView(R.layout.activity_alarm)

        addAlarmFragment(intent)

        lifecycleScope.launch(alarmExecutor) {
            buildMediaPlayer()
        }
    }

    /**
     * The alarm activity is single instance, so the full screen intent of a following alarm is
     * delivered here instead of [onCreate]. Show that alarm when this screen is not in front.
     * While it is in front, keep the alarm the user is confirming and show the new one once
     * the screen is no longer resumed.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            alarmIntentWhileResumed = intent
            return
        }
        showArrivingAlarm(intent)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(alarmExecutor) {
            startAlarm()
        }
    }

    override fun onPause() {
        val arrivingAlarm = alarmIntentWhileResumed
        alarmIntentWhileResumed = null
        // Dismissing the screen finishes the activity. Leave the button the user pressed
        // pointed at the alarm that was on screen.
        if (arrivingAlarm != null && !isFinishing) {
            showArrivingAlarm(arrivingAlarm)
        }
        super.onPause()
        lifecycleScope.launch(alarmExecutor) {
            pauseAlarm()
        }
    }

    private fun showArrivingAlarm(intent: Intent) {
        setIntent(intent)
        val extras = intent.extras ?: return
        val alarmFragment =
            supportFragmentManager.findFragmentById(R.id.alarmFragmentContainer) as? AlarmFragment
        if (alarmFragment == null) {
            addAlarmFragment(intent)
        } else {
            // Updating the running fragment keeps the alarm open. Removing it would close
            // the screen through its onDestroyView.
            alarmFragment.showReminderNotificationData(extras)
        }
    }

    override fun onDestroy() {
        rampJob?.cancel()
        super.onDestroy()
        val executor = alarmExecutor.executor as ExecutorService
        executor.execute {
            vibrator.cancel()
            releaseMediaPlayer()
        }
        executor.shutdown()
        executor.awaitTermination(1, TimeUnit.SECONDS)
        Log.d(LogTags.ALARM, "Destroyed alarm activity")
    }

    private fun buildMediaPlayer() {
        val audioContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            createAttributionContext("audioPlayback")
        } else {
            this@ReminderAlarmActivity
        }
        val tmpMediaPlayer = MediaPlayer.create(
            audioContext,
            preferencesDataSource.preferences.value.alarmRingtone ?: Settings.System.DEFAULT_ALARM_ALERT_URI,
            null,
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            0
        ) ?: MediaPlayer.create(
            audioContext,
            Settings.System.DEFAULT_ALARM_ALERT_URI,
            null,
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            0
        )
        if (tmpMediaPlayer != null) {
            tmpMediaPlayer.isLooping = true
            mediaPlayer = tmpMediaPlayer
        } else {
            Log.w(LogTags.ALARM, "Failed to create media player")
        }
    }

    private fun startAlarm() {
        Log.d(LogTags.ALARM, "Executing startAlarm job")

        if (shallPlayAlarm()) {
            playAlarmTone()
        }

        if (shallVibrate()) {
            vibrate()
        }
    }

    private fun pauseAlarm() {
        Log.d(LogTags.ALARM, "Executing pauseAlarm job")

        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: IllegalStateException) {
            // Ignore
        }

        vibrator.cancel()
    }

    private fun releaseMediaPlayer() {
        mediaPlayer?.release()
        mediaPlayer = null
        Log.d(LogTags.ALARM, "Released media player")
    }

    @SuppressWarnings("kotlin:S1874")
    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(longArrayOf(500, 500), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attributes = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vibrator.vibrate(effect, attributes)
        } else {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            vibrator.vibrate(effect, attributes)
        }
    }

    private fun playAlarmTone() {
        val player = mediaPlayer ?: return
        val durationMs = preferencesDataSource.preferences.value.alarmVolumeRampSeconds * 1000L
        if (durationMs <= 0L) {
            player.setVolume(1f, 1f)
            player.start()
            return
        }

        val startedAt = alarmStartedAtElapsedRealtime ?: SystemClock.elapsedRealtime().also {
            alarmStartedAtElapsedRealtime = it
        }
        val gain = alarmVolumeGain(SystemClock.elapsedRealtime() - startedAt, durationMs)
        player.setVolume(gain, gain)
        player.start()

        if (gain < 1f && rampJob?.isActive != true) {
            rampJob = lifecycleScope.launch(alarmExecutor) {
                while (true) {
                    delay(RAMP_UPDATE_INTERVAL_MS.milliseconds)
                    val nextGain = alarmVolumeGain(
                        SystemClock.elapsedRealtime() - startedAt,
                        durationMs
                    )
                    player.setVolume(nextGain, nextGain)
                    if (nextGain >= 1f) break
                }
            }
        }
    }

    private fun shallPlayAlarm(): Boolean {
        val isSilentOrVibrate =
            audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT || audioManager.ringerMode == AudioManager.RINGER_MODE_VIBRATE
        return !isSilentOrVibrate || !preferencesDataSource.preferences.value.noAlarmSoundWhenSilent
    }

    private fun shallVibrate(): Boolean {
        val isVibrate = audioManager.ringerMode != AudioManager.RINGER_MODE_SILENT
        return !preferencesDataSource.preferences.value.noVibrationWhenSilent || isVibrate
    }

    private fun addAlarmFragment(intent: Intent?) {
        if (intent != null) {
            Log.d(LogTags.ALARM, "Adding alarm fragment")
            supportFragmentManager.beginTransaction()
                .add(R.id.alarmFragmentContainer, AlarmFragment::class.java, intent.extras).commit()
        }
    }

    companion object {
        private const val RAMP_UPDATE_INTERVAL_MS = 100L

        internal fun alarmVolumeGain(elapsedMs: Long, durationMs: Long): Float =
            if (durationMs <= 0) 1f else (elapsedMs.toDouble() / durationMs).coerceIn(0.0, 1.0).toFloat()

        fun getIntent(
            context: Context,
            reminderNotificationData: ReminderNotificationData
        ): Intent {
            val intent = Intent(context, ReminderAlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

            reminderNotificationData.writeTo(intent)
            return intent
        }
    }
}
