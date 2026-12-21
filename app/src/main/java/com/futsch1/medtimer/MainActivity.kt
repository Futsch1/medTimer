package com.futsch1.medtimer

import android.Manifest.permission
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.app.ApplicationExitInfo
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.PowerManager
import android.util.Log
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.NavGraph
import androidx.navigation.NavOptions
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.fragment.NavHostFragment
import com.futsch1.medtimer.core.common.ActivityCodes
import com.futsch1.medtimer.core.common.LogTags
import com.futsch1.medtimer.core.common.di.ApplicationScope
import com.futsch1.medtimer.core.common.di.IsDebugBuild
import com.futsch1.medtimer.core.common.helpers.hasBiometrics
import com.futsch1.medtimer.core.datastore.PersistentDataDataSource
import com.futsch1.medtimer.core.datastore.PreferencesDataSource
import com.futsch1.medtimer.core.domain.model.ThemeSetting
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.databinding.ContentMainBinding
import com.futsch1.medtimer.feature.reminders.ReminderNotificationChannelManager.Companion.initialize
import com.futsch1.medtimer.feature.reminders.ReminderSchedulerService
import com.futsch1.medtimer.feature.reminders.api.command.ReminderCommandBus
import com.futsch1.medtimer.feature.ui.RequestPostNotificationPermission
import com.futsch1.medtimer.feature.ui.overview.OverviewFragment
import com.futsch1.medtimer.feature.ui.overview.ReminderNotificationTapHandler
import com.futsch1.medtimer.feature.ui.overview.VariableAmountHandler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private var navHostFragment: NavHostFragment? = null
    private var showOverviewWhenContentBound = false
    private var startPending = false
    private var contentStarted = false

    @Inject
    lateinit var autostartService: AutostartService
    private val requestNotificationPermission =
        RequestPostNotificationPermission(this) { persistentDataDataSource.setShowNotifications(false) }

    @Inject
    lateinit var preferencesDataSource: PreferencesDataSource

    @Inject
    lateinit var persistentDataDataSource: PersistentDataDataSource

    @Inject
    lateinit var variableAmountHandler: VariableAmountHandler

    @Inject
    lateinit var customSnoozeHandler: CustomSnoozeHandler

    @Inject
    lateinit var reminderNotificationTapHandler: ReminderNotificationTapHandler

    @Inject
    lateinit var biometricsFactory: Biometrics.Factory

    @Inject
    lateinit var notificationManager: NotificationManager

    @Inject
    lateinit var powerManager: PowerManager

    @Inject
    lateinit var activityManager: ActivityManager

    @Inject
    lateinit var commandBus: ReminderCommandBus

    @Inject
    @JvmField
    @IsDebugBuild
    var isDebugBuild: Boolean = false

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Select theme
        if (preferencesDataSource.preferences.value.theme == ThemeSetting.ALTERNATIVE) {
            setTheme(com.futsch1.medtimer.core.ui.R.style.Theme_MedTimer2)
        }

        // Screen capture
        if (preferencesDataSource.preferences.value.useSecureWindow) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }

        showIntro()

        this.enableEdgeToEdge()

        initialize(this, notificationManager)

        lifecycleScope.launch {
            authenticate(preferencesDataSource)
        }
    }

    private fun showIntro() {
        if (!persistentDataDataSource.data.value.introShown && !isDebugBuild) {
            Log.d(LogTags.MAIN, "Show MedTimer intro")
            startActivity(Intent(applicationContext, MedTimerAppIntro::class.java))
            persistentDataDataSource.setIntroShown(true)
        } else {
            checkPermissions()
        }
    }

    private suspend fun authenticate(preferencesDataSource: PreferencesDataSource) {
        val biometrics = biometricsFactory.create(
            this,
            {
                lifecycleScope.launch {
                    start()
                }
            }, {
                this.finish()
            })
        if (preferencesDataSource.preferences.value.appAuthentication && this.hasBiometrics()) {
            Log.d(LogTags.MAIN, "Start biometric authentication")
            biometrics.authenticate()
        } else {
            start()
        }

        handleBackPressed()
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(
                this,
                permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.requestPermission()
        }
    }

    private suspend fun start() {
        if (contentStarted) {
            return
        }
        if (supportFragmentManager.isStateSaved) {
            startPending = true
            return
        }

        startPending = false
        contentStarted = true
        // Inflate before Compose can defer the binding factory until after onSaveInstanceState.
        val contentBinding = ContentMainBinding.inflate(layoutInflater, FrameLayout(this), false)
        setContentView(
            ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    MedTimerTheme {
                        AppNavigationScaffold(
                            contentBinding = contentBinding,
                            onContentBound = ::onContentBound,
                            onNavItemClick = ::onNavItemClick,
                        )
                    }
                }
            }
        )

        dispatchIntent(this.intent)
        this.intent = Intent()

        checkForceStopped()
    }

    override fun onResumeFragments() {
        super.onResumeFragments()
        if (startPending) {
            lifecycleScope.launch {
                start()
            }
        }
    }

    private fun handleBackPressed() {
        val backPressedCallback: OnBackPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Handler(mainLooper).postDelayed({
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }, 20)
            }
        }
        this.onBackPressedDispatcher.addCallback(this, backPressedCallback)
    }

    private fun onContentBound(navHostFragment: NavHostFragment) {
        this.navHostFragment = navHostFragment
        updateCurrentTab(navHostFragment)
        if (showOverviewWhenContentBound) {
            showOverviewWhenContentBound = false
            navigateToTab(navHostFragment.navController, com.futsch1.medtimer.feature.ui.R.id.overviewTab)
        }
    }

    private var currentTabId = com.futsch1.medtimer.feature.ui.R.id.overviewTab

    private fun updateCurrentTab(navHostFragment: NavHostFragment) {
        navHostFragment.navController.addOnDestinationChangedListener { _, destination, _ ->
            topLevelDestinationId(destination).takeIf { it != 0 }?.let { currentTabId = it }
        }
    }

    private fun onNavItemClick(navController: NavController, destinationId: Int) {
        val reselected = navigateToTab(navController, destinationId)
        if (reselected && destinationId == com.futsch1.medtimer.feature.ui.R.id.overviewTab) {
            navHostFragment?.childFragmentManager?.fragments
                ?.filterIsInstance<OverviewFragment>()
                ?.lastOrNull()
                ?.jumpToToday()
        }
    }

    /** Shows the tab's root, keeping the other tabs' back stacks; returns whether the tab was already the current one. */
    private fun navigateToTab(navController: NavController, destinationId: Int): Boolean {
        if (currentTabId == destinationId) {
            val tabStartDestinationId =
                (navController.graph.findNode(destinationId) as? NavGraph)?.findStartDestination()?.id ?: destinationId
            if (navController.currentDestination?.id != tabStartDestinationId) {
                navController.popBackStack(tabStartDestinationId, false)
            }
            return true
        }

        navController.popBackStack(com.futsch1.medtimer.feature.ui.R.id.preferencesFragment, true)
        val options = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setPopUpTo(navController.graph.findStartDestination().id, inclusive = false, saveState = true)
            .build()
        navController.navigate(destinationId, null, options)
        return false
    }

    private fun showOverviewTab() {
        val navController = navHostFragment?.navController
        if (navController == null) {
            showOverviewWhenContentBound = true
        } else {
            navigateToTab(navController, com.futsch1.medtimer.feature.ui.R.id.overviewTab)
        }
    }

    private suspend fun checkForceStopped() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val exitInfos: List<ApplicationExitInfo> = activityManager.getHistoricalProcessExitReasons(null, 0, 1)

            if (exitInfos.isNotEmpty() && exitInfos[0].reason == ApplicationExitInfo.REASON_USER_REQUESTED) {
                Log.w(LogTags.MAIN, "MedTimer was force stopped")

                autostartService.restoreNotifications()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // hack for https://issuetracker.google.com/issues/113122354
        // taken from https://stackoverflow.com/questions/52013545/android-9-0-not-allowed-to-start-service-app-is-in-background-after-onresume
        val runningAppProcesses = activityManager.runningAppProcesses
        if (runningAppProcesses != null) {
            val importance = runningAppProcesses[0].importance
            if (importance <= RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                startService(Intent(applicationContext, ReminderSchedulerService::class.java))
            }
        }
    }

    private suspend fun dispatchIntent(intent: Intent) {
        Log.d(LogTags.MAIN, "Dispatch intent: ${intent.action}")
        when (intent.action) {
            ActivityCodes.VARIABLE_AMOUNT_ACTIVITY -> {
                variableAmountHandler.show(this, intent)
            }

            ActivityCodes.CUSTOM_SNOOZE_ACTIVITY -> {
                customSnoozeHandler.show(this, intent)
            }

            ActivityCodes.SHOW_REMINDER_DAY_ACTIVITY -> {
                reminderNotificationTapHandler.handle(intent)
                showOverviewTab()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lifecycleScope.launch {
            dispatchIntent(intent)
        }
    }
}
