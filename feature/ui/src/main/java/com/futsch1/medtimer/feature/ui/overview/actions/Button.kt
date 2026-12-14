package com.futsch1.medtimer.feature.ui.overview.actions

import androidx.annotation.StringRes
import com.futsch1.medtimer.core.ui.R

@Suppress("ANNOTATION_WILL_BE_APPLIED_ALSO_TO_PROPERTY_OR_FIELD")
enum class Button(val intention: Intention, @StringRes val labelRes: Int) {
    TAKEN(Intention.CONFIRM, R.string.taken),
    TAKEN_AT(Intention.SET_TIME, R.string.taken_at),
    ACKNOWLEDGED(Intention.CONFIRM, R.string.acknowledged),
    SKIPPED(Intention.SKIP, R.string.skipped),
    RERAISE(Intention.RERAISE, R.string.re_raise_event),
    RESCHEDULE(Intention.RESCHEDULE, R.string.reschedule_reminder),
    DELETE(Intention.DELETE, R.string.delete),
}
