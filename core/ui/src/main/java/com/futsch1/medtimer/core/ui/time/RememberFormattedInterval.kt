package com.futsch1.medtimer.core.ui.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.futsch1.medtimer.core.ui.Interval

/** An interval in its largest whole unit, such as "4 hours" or "90 minutes". */
@Composable
fun rememberFormattedInterval(minutes: Int): String {
    val context = LocalContext.current
    // This function reads the configuration, so a locale change recomposes the caller.
    val configuration = LocalConfiguration.current
    return remember(minutes, configuration) { Interval(minutes).toTranslatedString(context) }
}
