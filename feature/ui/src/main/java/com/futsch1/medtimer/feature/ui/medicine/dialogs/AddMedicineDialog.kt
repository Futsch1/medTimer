package com.futsch1.medtimer.feature.ui.medicine.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import kotlinx.coroutines.flow.first
import com.futsch1.medtimer.core.ui.R as CoreUiR

object AddMedicineTestTags {
    const val DIALOG = "add_medicine_dialog"
    const val NAME_FIELD = "add_medicine_name"
}

/**
 * Asks for the name of a new medicine.
 * [onConfirm] gets the trimmed name, which is never blank.
 */
@Composable
fun AddMedicineDialog(onConfirm: (String) -> Unit, onDismissRequest: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val trimmedName = name.trim()
    val confirm = { if (trimmedName.isNotEmpty()) onConfirm(trimmedName) }
    val focusRequester = remember { FocusRequester() }

    AlertDialog(
        modifier = Modifier.testTag(AddMedicineTestTags.DIALOG),
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(CoreUiR.string.add_medicine)) },
        text = {
            NameField(
                name = name,
                onNameChange = { name = it },
                onDone = confirm,
                modifier = Modifier.focusRequester(focusRequester)
            )
            FocusWithKeyboardOnceWindowFocused(focusRequester)
        },
        confirmButton = {
            TextButton(onClick = confirm, enabled = trimmedName.isNotEmpty()) {
                Text(
                    stringResource(
                        CoreUiR.string.ok
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(CoreUiR.string.cancel)) }
        },
    )
}

@Composable
private fun NameField(
    name: String,
    onNameChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(CoreUiR.string.medicine_name)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .testTag(AddMedicineTestTags.NAME_FIELD),
    )
}

/**
 * Focuses the field of [focusRequester] and opens the keyboard.
 * A dialog window gets focus only after its first composition,
 * and Android shows no keyboard for a field in a window without focus.
 * Thus, this function waits for the window focus.
 */
@Composable
private fun FocusWithKeyboardOnceWindowFocused(focusRequester: FocusRequester) {
    val windowInfo = LocalWindowInfo.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        focusRequester.requestFocus()
        keyboard?.show()
    }
}

/**
 * The dialog opens its own window, and a preview cannot show that window.
 * This preview shows the dialog body.
 */
@MedTimerPreview
@Composable
private fun NameFieldPreview() {
    MedTimerTheme {
        Surface {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NameField(name = "", onNameChange = {}, onDone = {})
                NameField(name = "Vitamin X 500 mg", onNameChange = {}, onDone = {})
            }
        }
    }
}
