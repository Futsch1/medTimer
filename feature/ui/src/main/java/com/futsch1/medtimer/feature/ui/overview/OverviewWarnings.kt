package com.futsch1.medtimer.feature.ui.overview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.futsch1.medtimer.core.domain.model.ReminderSchedulingMode

interface OverviewWarnings {
    val showBatteryOptimizationWarning: Boolean
    val showExactRemindersWarning: Boolean
}

class MutableOverviewWarnings : OverviewWarnings {
    override var showBatteryOptimizationWarning by mutableStateOf(false)
    override var showExactRemindersWarning by mutableStateOf(false)
}

internal fun showBatteryOptimizationWarning(
    warningsSuppressed: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    batteryWarningShown: Boolean,
): Boolean = !warningsSuppressed && !batteryWarningShown && !isIgnoringBatteryOptimizations

internal fun showExactRemindersWarning(
    warningsSuppressed: Boolean,
    reminderSchedulingMode: ReminderSchedulingMode,
    exactRemindersWarningShown: Boolean,
): Boolean = !warningsSuppressed && !exactRemindersWarningShown &&
    reminderSchedulingMode == ReminderSchedulingMode.BEST_EFFORT
