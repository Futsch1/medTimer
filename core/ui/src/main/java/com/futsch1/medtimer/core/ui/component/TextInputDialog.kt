package com.futsch1.medtimer.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme

/**
 * An [AlertDialog] with one single-line text field, OK, and Cancel.
 * The field gets the focus and the keyboard when the dialog opens, with the cursor after [initialValue].
 * OK and the Done key call [onConfirm] only while [isValid] accepts the text.
 * [supportingContent] shows below the field and gets the current text.
 */
@Composable
fun TextInputDialog(
    title: String,
    label: String,
    onConfirm: (String) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    initialValue: String = "",
    isValid: (String) -> Boolean = { true },
    supportingContent: (@Composable (String) -> Unit)? = null,
) {
    var draft by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialValue, selection = TextRange(initialValue.length)))
    }
    val valid = isValid(draft.text)
    val confirm = { if (valid) onConfirm(draft.text) }
    val focusRequester = remember { FocusRequester() }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(label) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = fieldModifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
                supportingContent?.invoke(draft.text)
            }
            FocusWithKeyboardOnceWindowFocused(focusRequester)
        },
        confirmButton = { TextButton(onClick = confirm, enabled = valid) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismissRequest) { Text(stringResource(R.string.cancel)) } },
    )
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun TextInputDialogPreview() {
    MedTimerTheme {
        TextInputDialog(
            title = "Add medicine",
            label = "Medicine name",
            initialValue = "Vitamin X 500 mg",
            onConfirm = {},
            onDismissRequest = {},
        )
    }
}
