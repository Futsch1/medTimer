package com.futsch1.medtimer.core.ui.component

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.futsch1.medtimer.core.common.helpers.withPrimaryLocale
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import java.time.LocalTime

object PickerTestTags {
    const val TIME_PICKER = "time_picker_dialog"
    const val DATE_PICKER = "date_picker_dialog"
}

/**
 * [dismissLabel] labels the dismiss button. With [onDismissButtonClick] set, that button hands the time on the
 * dial to [onDismissButtonClick] instead of dismissing; back and outside tap still call [onDismissRequest].
 */
@Composable
fun MedTimerTimePickerDialog(
    initialTime: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    @StringRes dismissLabel: Int = R.string.cancel,
    onDismissButtonClick: ((LocalTime) -> Unit)? = null,
) {
    val picker = rememberTimePickerModeState(initialTime)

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

/** The time picker state and whether the picker shows the dial or the text input. */
private class TimePickerModeState(val state: TimePickerState, pickerMode: MutableState<Boolean>, val dialFits: Boolean) {
    var isPickerMode by pickerMode
    val displayMode get() = if (isPickerMode && dialFits) TimePickerDisplayMode.Picker else TimePickerDisplayMode.Input
}

@Composable
private fun rememberTimePickerModeState(initialTime: LocalTime): TimePickerModeState {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context.withPrimaryLocale()) }
    val state = rememberTimePickerState(initialHour = initialTime.hour, initialMinute = initialTime.minute, is24Hour = is24Hour)
    val pickerMode = rememberSaveable { mutableStateOf(true) }
    val dialFits = LocalWindowInfo.current.containerDpSize.height > TimePickerDialogDefaults.MinHeightForTimePicker
    return remember(state, pickerMode, dialFits) { TimePickerModeState(state, pickerMode, dialFits) }
}

@Composable
private fun TimePickerContent(picker: TimePickerModeState) {
    if (picker.displayMode == TimePickerDisplayMode.Picker) {
        TimePicker(state = picker.state)
    } else {
        // TimeInput sets its fields in displayMedium while the dial uses displayLarge;
        // match the dial so switching modes keeps the size.
        MaterialTheme(typography = MaterialTheme.typography.copy(displayMedium = MaterialTheme.typography.displayLarge)) {
            TimeInput(state = picker.state)
        }
    }
}

@Composable
private fun TimePickerModeToggle(picker: TimePickerModeState) {
    if (picker.dialFits) {
        TimePickerDialogDefaults.DisplayModeToggle(
            onDisplayModeChange = { picker.isPickerMode = !picker.isPickerMode },
            displayMode = picker.displayMode,
        )
    }
}

@Composable
private fun TimePickerConfirmButton(state: TimePickerState, onConfirm: (LocalTime) -> Unit) {
    TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
        Text(stringResource(R.string.ok))
    }
}

@MedTimerPreview
@Composable
private fun MedTimerTimePickerDialogPreview() {
    MedTimerTheme {
        MedTimerTimePickerDialog(initialTime = LocalTime.of(8, 30), onConfirm = {}, onDismissRequest = {})
    }
}
