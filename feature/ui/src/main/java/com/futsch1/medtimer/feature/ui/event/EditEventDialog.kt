package com.futsch1.medtimer.feature.ui.event

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.core.domain.model.ReminderEvent.ReminderStatus
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.DatePickerField
import com.futsch1.medtimer.core.ui.component.FullScreenDialog
import com.futsch1.medtimer.core.ui.component.SaveChangesDialog
import com.futsch1.medtimer.core.ui.component.ScrollableAlertDialog
import com.futsch1.medtimer.core.ui.component.SeededTextField
import com.futsch1.medtimer.core.ui.component.TimePickerField
import com.futsch1.medtimer.core.ui.component.prefersFullScreenDialog
import com.futsch1.medtimer.core.ui.component.rememberDialogViewModelStoreOwner
import com.futsch1.medtimer.core.ui.component.rememberSaveChangesPromptState
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import java.time.LocalDate
import java.time.LocalTime

object EditEventTestTags {
    const val DIALOG = "edit_event_dialog"
    const val STATUS = "edit_event_status"
    const val REMINDED = "edit_event_reminded"
    const val TAKEN = "edit_event_taken"
    const val SAVE_CHANGES = "edit_event_save_changes"
    const val SAVE = "edit_event_save"
    const val CANCEL = "edit_event_cancel"
    const val NAME = "edit_event_name"
    const val AMOUNT = "edit_event_amount"
    const val NOTES = "edit_event_notes"
    const val STATUS_TAKEN = "edit_event_status_taken"
    const val STATUS_SKIPPED = "edit_event_status_skipped"

    /** A time field in the [REMINDED] or [TAKEN] section. */
    const val TIME = "edit_event_time"

    /** A date field in the [REMINDED] or [TAKEN] section. */
    const val DATE = "edit_event_date"
}

/**
 * Save stores the edits and shows a toast after the save.
 * Cancel discards the edits.
 * The back action, a tap outside the dialog, and the close icon ask whether to save the edits.
 * Without edits, they close the dialog.
 *
 * In a compact window, the editor is a Material 3 full-screen dialog with a close icon and Save.
 * A picker and the save prompt show above it, as Material 3 allows for full-screen dialogs.
 * In a larger window, the editor is a basic dialog with Cancel and Save.
 * There, the pickers dock to their fields, as the Material 3 docked date picker.
 * Only one dialog shows at a time: the save prompt replaces the editor until the prompt closes.
 */
@Composable
fun EditEventDialog(
    reminderEventId: Int,
    onDismissRequest: () -> Unit,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
    viewModel: EditEventDialogViewModel = hiltViewModel(
        viewModelStoreOwner = rememberDialogViewModelStoreOwner(EventDialog.EditEvent(reminderEventId)),
    ) { factory: EditEventDialogViewModel.Factory -> factory.create(reminderEventId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val loaded = state ?: return
    val save = rememberSaveAndClose(viewModel, onDismissRequest)
    val savePrompt = rememberSaveChangesPromptState(hasChanges = { viewModel.hasChanges }, onClose = onDismissRequest)
    // The basic editor leaves the composition while the save prompt shows, so this state keeps the editor scroll position.
    val editorScrollState = rememberScrollState()
    val fullScreen = windowAdaptiveInfo.prefersFullScreenDialog()
    val editorContent: @Composable ColumnScope.() -> Unit = {
        EditEventContent(
            state = loaded,
            onStatusChange = viewModel::setStatus,
            onMedicineNameChange = viewModel::setMedicineName,
            onAmountChange = viewModel::setAmount,
            onNotesChange = viewModel::setNotes,
            onRemindedTimeChange = viewModel::setRemindedTime,
            onRemindedDateChange = viewModel::setRemindedDate,
            onProcessedTimeChange = viewModel::setProcessedTime,
            onProcessedDateChange = viewModel::setProcessedDate,
            windowAdaptiveInfo = windowAdaptiveInfo,
        )
    }

    // The editor composes before the prompt, so the prompt window shows above the editor.
    if (fullScreen) {
        FullScreenDialog(
            onDismissRequest = savePrompt::onDismissRequest,
            title = { Text(stringResource(R.string.edit_event)) },
            confirmButton = { SaveButton(save) },
            modifier = Modifier.testTag(EditEventTestTags.DIALOG),
            scrollState = editorScrollState,
            content = editorContent,
        )
    }

    when {
        savePrompt.isShown -> SaveChangesDialog(
            onSave = save,
            onDiscard = onDismissRequest,
            onDismissRequest = savePrompt::hide,
            modifier = Modifier.testTag(EditEventTestTags.SAVE_CHANGES),
        )

        !fullScreen -> ScrollableAlertDialog(
            onDismissRequest = savePrompt::onDismissRequest,
            confirmButton = { SaveButton(save) },
            dismissButton = {
                TextButton(onClick = onDismissRequest, modifier = Modifier.testTag(EditEventTestTags.CANCEL)) {
                    Text(
                        stringResource(R.string.cancel)
                    )
                }
            },
            modifier = Modifier.testTag(EditEventTestTags.DIALOG),
            title = { Text(stringResource(R.string.edit_event)) },
            scrollState = editorScrollState,
            content = editorContent,
        )
    }
}

/**
 * Saves the edits of [viewModel], closes the dialog, and shows a toast after the save.
 * The toast uses the application context, because the save ends after the dialog leaves the composition.
 */
@Composable
private fun rememberSaveAndClose(viewModel: EditEventDialogViewModel, onClose: () -> Unit): () -> Unit {
    val appContext = LocalContext.current.applicationContext
    val currentOnClose by rememberUpdatedState(onClose)
    return remember(viewModel, appContext) {
        {
            viewModel.saveEvent { Toast.makeText(appContext, R.string.event_saved, Toast.LENGTH_SHORT).show() }
            currentOnClose()
        }
    }
}

@Composable
private fun SaveButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.testTag(EditEventTestTags.SAVE)
    ) { Text(stringResource(R.string.save)) }
}

@Composable
private fun EditEventContent(
    state: EditEventUiState,
    onStatusChange: (ReminderStatus) -> Unit,
    onMedicineNameChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onRemindedTimeChange: (LocalTime) -> Unit,
    onRemindedDateChange: (LocalDate) -> Unit,
    onProcessedTimeChange: (LocalTime) -> Unit,
    onProcessedDateChange: (LocalDate) -> Unit,
    windowAdaptiveInfo: WindowAdaptiveInfo,
) {
    if (state.canToggleStatus) {
        StatusToggle(state.status, onStatusChange)
    }
    SeededTextField(
        state.medicineName,
        onMedicineNameChange,
        Modifier.testTag(EditEventTestTags.NAME),
        label = stringResource(R.string.medicine_name)
    )
    // An acknowledged event has no dose, so the amount field has no label.
    SeededTextField(
        state.amount,
        onAmountChange,
        Modifier.testTag(EditEventTestTags.AMOUNT),
        label = stringResource(R.string.dosage).takeIf { state.originalStatus != ReminderStatus.ACKNOWLEDGED },
    )

    TimestampSection(
        label = R.string.reminded,
        time = state.remindedTime,
        date = state.remindedDate,
        onTimeChange = onRemindedTimeChange,
        onDateChange = onRemindedDateChange,
        windowAdaptiveInfo = windowAdaptiveInfo,
        modifier = Modifier.testTag(EditEventTestTags.REMINDED),
    )
    if (state.originalStatus != ReminderStatus.RAISED) {
        TimestampSection(
            label = processedLabel(state.originalStatus),
            time = state.processedTime,
            date = state.processedDate,
            onTimeChange = onProcessedTimeChange,
            onDateChange = onProcessedDateChange,
            windowAdaptiveInfo = windowAdaptiveInfo,
            modifier = Modifier.testTag(EditEventTestTags.TAKEN),
        )
    }

    SeededTextField(
        state.notes,
        onNotesChange,
        Modifier.testTag(EditEventTestTags.NOTES),
        label = stringResource(R.string.notes),
        singleLine = false,
        minLines = 2,
        maxLines = 4,
    )
}

@StringRes
private fun processedLabel(status: ReminderStatus): Int? = when (status) {
    ReminderStatus.TAKEN -> R.string.taken
    ReminderStatus.SKIPPED -> R.string.skipped
    ReminderStatus.ACKNOWLEDGED -> R.string.acknowledged
    else -> null
}

private data class StatusOption(
    val status: ReminderStatus,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val testTag: String
)

private val STATUS_OPTIONS = listOf(
    StatusOption(ReminderStatus.TAKEN, R.string.taken, R.drawable.check2_circle, EditEventTestTags.STATUS_TAKEN),
    StatusOption(ReminderStatus.SKIPPED, R.string.skipped, R.drawable.x_circle, EditEventTestTags.STATUS_SKIPPED),
)

/** A single-select connected button group. */
@Composable
private fun StatusToggle(status: ReminderStatus?, onStatusChange: (ReminderStatus) -> Unit) {
    Row(
        modifier = Modifier.testTag(EditEventTestTags.STATUS),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        STATUS_OPTIONS.forEachIndexed { index, option ->
            ToggleButton(
                checked = status == option.status,
                onCheckedChange = { onStatusChange(option.status) },
                modifier = Modifier
                    .testTag(option.testTag)
                    .semantics { role = Role.RadioButton },
                icon = { Icon(painterResource(option.icon), contentDescription = null) },
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
            ) {
                Text(stringResource(option.label))
            }
        }
    }
}

@Composable
private fun TimestampSection(
    @StringRes label: Int?,
    time: LocalTime,
    date: LocalDate,
    onTimeChange: (LocalTime) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    windowAdaptiveInfo: WindowAdaptiveInfo,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        val dateField: @Composable (Modifier) -> Unit = { fieldModifier ->
            DatePickerField(
                date = date,
                onDateChange = onDateChange,
                label = stringResource(R.string.date),
                modifier = fieldModifier.testTag(EditEventTestTags.DATE),
                leadingIcon = R.drawable.calendar3,
                windowAdaptiveInfo = windowAdaptiveInfo,
            )
        }
        val timeField: @Composable (Modifier) -> Unit = { fieldModifier ->
            TimePickerField(
                time = time,
                onTimeChange = onTimeChange,
                label = stringResource(R.string.time),
                modifier = fieldModifier.testTag(EditEventTestTags.TIME),
                leadingIcon = R.drawable.clock,
                windowAdaptiveInfo = windowAdaptiveInfo,
            )
        }
        // In a phone-wide editor, a field beside another field cuts off a date between its two icons.
        if (windowAdaptiveInfo.prefersFullScreenDialog()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dateField(Modifier.fillMaxWidth())
                timeField(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dateField(Modifier.weight(1f))
                timeField(Modifier.weight(1f))
            }
        }
    }
}

/** A preview cannot show the dialog window, so it shows the dialog body. */
@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun EditEventContentPreview() {
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditEventContent(
                    state = EditEventUiState(
                        medicineName = "Vitamin X 500 mg",
                        amount = "1 tablet",
                        notes = "",
                        originalStatus = ReminderStatus.TAKEN,
                        status = ReminderStatus.TAKEN,
                        canToggleStatus = true,
                        remindedTime = LocalTime.of(8, 0),
                        remindedDate = LocalDate.of(2026, 1, 8),
                        processedTime = LocalTime.of(8, 5),
                        processedDate = LocalDate.of(2026, 1, 8),
                    ),
                    onStatusChange = {},
                    onMedicineNameChange = {},
                    onAmountChange = {},
                    onNotesChange = {},
                    onRemindedTimeChange = {},
                    onRemindedDateChange = {},
                    onProcessedTimeChange = {},
                    onProcessedDateChange = {},
                    windowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
                )
            }
        }
    }
}
