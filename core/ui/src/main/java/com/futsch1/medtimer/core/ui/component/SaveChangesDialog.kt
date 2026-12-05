package com.futsch1.medtimer.core.ui.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.futsch1.medtimer.core.ui.R

object SaveChangesTestTags {
    const val SAVE = "save_changes_save"
    const val DISCARD = "save_changes_discard"
}

/**
 * Asks whether to save the edits of a closing editor.
 * The back action and a tap outside the dialog call [onDismissRequest].
 */
@Composable
fun SaveChangesDialog(
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = { Text(stringResource(R.string.save_changes_question)) },
        confirmButton = { TextButton(onClick = onSave, modifier = Modifier.testTag(SaveChangesTestTags.SAVE)) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDiscard, modifier = Modifier.testTag(SaveChangesTestTags.DISCARD)) { Text(stringResource(R.string.discard)) } },
    )
}

/**
 * Whether a closing editor shows [SaveChangesDialog].
 * [onDismissRequest] shows the prompt when the editor has edits, and closes the editor otherwise.
 */
@Stable
class SaveChangesPromptState internal constructor(
    private val shown: MutableState<Boolean>,
    private val hasChanges: State<() -> Boolean>,
    private val onClose: State<() -> Unit>,
) {
    val isShown: Boolean get() = shown.value

    fun onDismissRequest() {
        if (hasChanges.value()) shown.value = true else onClose.value()
    }

    fun hide() {
        shown.value = false
    }
}

/** A configuration change keeps the prompt open. */
@Composable
fun rememberSaveChangesPromptState(hasChanges: () -> Boolean, onClose: () -> Unit): SaveChangesPromptState {
    val shown = rememberSaveable { mutableStateOf(false) }
    val currentHasChanges = rememberUpdatedState(hasChanges)
    val currentOnClose = rememberUpdatedState(onClose)
    return remember(shown) { SaveChangesPromptState(shown, currentHasChanges, currentOnClose) }
}
