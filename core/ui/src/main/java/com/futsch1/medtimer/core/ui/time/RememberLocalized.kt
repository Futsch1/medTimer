package com.futsch1.medtimer.core.ui.time

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/**
 * Remembers the text of [calculation] for [keys].
 * The text follows the configuration, so a locale or clock-format change recomputes it.
 */
@Composable
internal fun rememberLocalized(vararg keys: Any?, calculation: (Context) -> String): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(*keys, configuration) { calculation(context) }
}
