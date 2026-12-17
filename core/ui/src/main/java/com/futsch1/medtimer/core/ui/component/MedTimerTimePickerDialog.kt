package com.futsch1.medtimer.core.ui.component

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.common.helpers.withPrimaryLocale
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import java.time.LocalTime

object PickerTestTags {
    const val TIME_PICKER = "time_picker_dialog"
    const val DATE_PICKER = "date_picker_dialog"
    const val CONFIRM = "picker_confirm"
}

// The padding of a Material 3 time picker dialog around its content.
private val TIME_PICKER_PADDING = 24.dp

// The width of a Material 3 time picker dialog in portrait layout: the dial or the 12-hour input, plus the padding.
private val TIME_PICKER_WIDTH = 328.dp

/**
 * [dismissLabel] labels the dismiss button. With [onDismissButtonClick] set, that button hands the time on the
 * dial to [onDismissButtonClick] instead of dismissing; back and outside tap still call [onDismissRequest].
 * [is24Hour] overrides the system 12- or 24-hour setting when set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedTimerTimePickerDialog(
    initialTime: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    @StringRes dismissLabel: Int = R.string.cancel,
    onDismissButtonClick: ((LocalTime) -> Unit)? = null,
    is24Hour: Boolean? = null,
) {
    val picker = rememberTimePickerModeState(initialTime, is24Hour)

    TimePickerDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier.testTag(PickerTestTags.TIME_PICKER),
        title = {
            if (title != null) {
                Text(title)
            } else {
                TimePickerDialogDefaults.Title(displayMode = picker.displayMode)
            }
        },
        confirmButton = { TimePickerConfirmButton(picker.state, onConfirm) },
        dismissButton = {
            TextButton(
                onClick = {
                    if (onDismissButtonClick != null) onDismissButtonClick(LocalTime.of(picker.state.hour, picker.state.minute)) else onDismissRequest()
                },
            ) {
                Text(stringResource(dismissLabel))
            }
        },
        modeToggleButton = { TimePickerModeToggle(picker) },
    ) {
        TimePickerContent(picker)
    }
}

/**
 * A time picker in a popup anchored to its field, in the style of the Material 3 docked date picker.
 * Material 3 has no docked time picker, so this one uses the content and the actions of the time picker dialog.
 * Call it inside the layout of the field. See [DockedPickerPopup].
 * The picker has no title, because the field names the time.
 * [is24Hour] overrides the system 12- or 24-hour setting when set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedTimerDockedTimePicker(
    expanded: Boolean,
    initialTime: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    is24Hour: Boolean? = null,
) {
    DockedPickerPopup(expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier.testTag(PickerTestTags.TIME_PICKER)) {
        val picker = rememberTimePickerModeState(initialTime, is24Hour)
        Column(
            modifier = Modifier
                .width(TIME_PICKER_WIDTH)
                .padding(start = TIME_PICKER_PADDING, end = TIME_PICKER_PADDING, top = TIME_PICKER_PADDING, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimePickerContent(picker, layoutType = TimePickerLayoutType.Vertical)
            DockedPickerActions(
                modeToggle = { TimePickerModeToggle(picker) },
                onCancel = onDismissRequest,
                confirmButton = { TimePickerConfirmButton(picker.state, onConfirm) },
            )
        }
    }
}

/** The time picker state and whether the picker shows the dial or the text input. */
@OptIn(ExperimentalMaterial3Api::class)
private class TimePickerModeState(val state: TimePickerState, pickerMode: MutableState<Boolean>, val dialFits: Boolean) {
    var isPickerMode by pickerMode
    val displayMode get() = if (isPickerMode && dialFits) TimePickerDisplayMode.Picker else TimePickerDisplayMode.Input
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberTimePickerModeState(initialTime: LocalTime, is24HourOverride: Boolean?): TimePickerModeState {
    val context = LocalContext.current
    val systemIs24Hour = remember(context) { DateFormat.is24HourFormat(context.withPrimaryLocale()) }
    val is24Hour = is24HourOverride ?: systemIs24Hour
    val state = rememberTimePickerState(initialHour = initialTime.hour, initialMinute = initialTime.minute, is24Hour = is24Hour)
    val pickerMode = rememberSaveable { mutableStateOf(true) }
    val dialFits = LocalWindowInfo.current.containerDpSize.height > TimePickerDialogDefaults.MinHeightForTimePicker
    return remember(state, pickerMode, dialFits) { TimePickerModeState(state, pickerMode, dialFits) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerContent(picker: TimePickerModeState, layoutType: TimePickerLayoutType = TimePickerDefaults.layoutType()) {
    if (picker.displayMode == TimePickerDisplayMode.Picker) {
        TimePicker(state = picker.state, layoutType = layoutType)
    } else {
        // TimeInput sets its fields in displayMedium while the dial uses displayLarge;
        // match the dial so switching modes keeps the size.
        MaterialTheme(typography = MaterialTheme.typography.copy(displayMedium = MaterialTheme.typography.displayLarge)) {
            TimeInput(state = picker.state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModeToggle(picker: TimePickerModeState) {
    if (picker.dialFits) {
        TimePickerDialogDefaults.DisplayModeToggle(
            onDisplayModeChange = { picker.isPickerMode = !picker.isPickerMode },
            displayMode = picker.displayMode,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerConfirmButton(state: TimePickerState, onConfirm: (LocalTime) -> Unit) {
    TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }, modifier = Modifier.testTag(PickerTestTags.CONFIRM)) {
        Text(stringResource(R.string.ok))
    }
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun MedTimerTimePickerDialogPreview() {
    MedTimerTheme {
        MedTimerTimePickerDialog(initialTime = LocalTime.of(8, 30), onConfirm = {}, onDismissRequest = {})
    }
}
