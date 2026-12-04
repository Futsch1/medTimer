package com.futsch1.medtimer.core.ui.time

import androidx.compose.runtime.Composable
import com.futsch1.medtimer.core.ui.Interval

/** An interval in its largest whole unit, such as "4 hours" or "90 minutes". */
@Composable
fun rememberFormattedInterval(minutes: Int): String =
    rememberLocalized(minutes) { context -> Interval(minutes).toTranslatedString(context) }
