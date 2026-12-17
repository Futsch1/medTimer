package com.futsch1.medtimer.feature.ui.event

import android.content.Context
import com.futsch1.medtimer.core.ui.R

enum class ReminderEventState {
    PENDING,
    RAISED,
    TAKEN,
    SKIPPED,
    LOCATION
}

fun ReminderEventState.toString(context: Context): String {
    return context.getString(getStringResource())
}

fun ReminderEventState.getStringResource(): Int {
    return when (this) {
        ReminderEventState.PENDING -> R.string.please_wait
        ReminderEventState.TAKEN -> R.string.taken
        ReminderEventState.SKIPPED -> R.string.skipped
        ReminderEventState.RAISED -> R.string.reminded
        ReminderEventState.LOCATION -> R.string.snooze_until_home
    }
}

fun ReminderEventState.getDrawableResource(): Int {
    return when (this) {
        ReminderEventState.PENDING -> R.drawable.alarm
        ReminderEventState.TAKEN -> R.drawable.check2_circle
        ReminderEventState.SKIPPED -> R.drawable.x_circle
        ReminderEventState.RAISED -> R.drawable.bell
        ReminderEventState.LOCATION -> R.drawable.geo_alt_fill
    }
}