package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.annotation.DrawableRes
import com.futsch1.medtimer.core.ui.R

enum class Intention(@DrawableRes val iconRes: Int) {
    CONFIRM(R.drawable.check2_circle),
    SET_TIME(R.drawable.calendar_check),
    SKIP(R.drawable.x_circle),
    RESCHEDULE(R.drawable.bell),
    RERAISE(R.drawable.repeat),
    DELETE(R.drawable.trash)
}