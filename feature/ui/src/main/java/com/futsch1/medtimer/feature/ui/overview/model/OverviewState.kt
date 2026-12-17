package com.futsch1.medtimer.feature.ui.overview.model

import android.content.Context
import com.futsch1.medtimer.core.ui.R

enum class OverviewState {
    PENDING,
    RAISED,
    TAKEN,
    SKIPPED,
    LOCATION
}

fun OverviewState.toString(context: Context): String {
    return context.getString(getStringResource())
}

fun OverviewState.getStringResource(): Int {
    return when (this) {
        OverviewState.PENDING -> R.string.please_wait
        OverviewState.TAKEN -> R.string.taken
        OverviewState.SKIPPED -> R.string.skipped
        OverviewState.RAISED -> R.string.reminded
        OverviewState.LOCATION -> R.string.snooze_until_home
    }
}

fun OverviewState.getDrawableResource(): Int {
    return when (this) {
        OverviewState.PENDING -> R.drawable.alarm
        OverviewState.TAKEN -> R.drawable.check2_circle
        OverviewState.SKIPPED -> R.drawable.x_circle
        OverviewState.RAISED -> R.drawable.bell
        OverviewState.LOCATION -> R.drawable.geo_alt_fill
    }
}