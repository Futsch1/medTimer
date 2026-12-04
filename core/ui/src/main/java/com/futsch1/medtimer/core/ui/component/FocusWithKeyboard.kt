package com.futsch1.medtimer.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.flow.first

/**
 * Focuses the field of [focusRequester] and opens the keyboard.
 * Call it inside the window of the field, such as in a slot of a dialog.
 * A dialog window gets focus only after its first composition,
 * and Android shows no keyboard for a field in a window without focus.
 * Thus, this function waits for the window focus.
 */
@Composable
fun FocusWithKeyboardOnceWindowFocused(focusRequester: FocusRequester) {
    val windowInfo = LocalWindowInfo.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        focusRequester.requestFocus()
        keyboard?.show()
    }
}
