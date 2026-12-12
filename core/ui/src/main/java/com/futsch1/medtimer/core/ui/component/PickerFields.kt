package com.futsch1.medtimer.core.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.SystemDateTimeFormat
import com.futsch1.medtimer.core.ui.time.rememberFormattedDate
import com.futsch1.medtimer.core.ui.time.rememberFormattedTime
import java.time.LocalDate
import java.time.LocalTime

/*
 * Fields that edit a value with a picker, as in the Material 3 date picker guidelines:
 * a window that prefers full-screen dialogs (see prefersFullScreenDialog) shows a picker dialog,
 * a larger window a picker docked to the field.
 * The open picker survives a configuration change. A picked value closes the picker.
 * A long press offers to copy the value or to paste a value of the same kind.
 */

/**
 * An [EditValueField] that edits [time] with a time picker.
 * [value] is the text of the field.
 */
@Composable
fun TimePickerField(
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    value: String = rememberFormattedTime(time),
    @DrawableRes leadingIcon: Int? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val docked = !windowAdaptiveInfo.prefersFullScreenDialog()
    val close = { open = false }
    val onConfirm: (LocalTime) -> Unit = {
        onTimeChange(it)
        close()
    }
    val copyPasteMenu = rememberCopyPasteMenu(label, value, SystemDateTimeFormat::parseLocalTime, onTimeChange, R.string.paste_no_time)
    EditValueField(
        value = value,
        label = label,
        onClick = {
            copyPasteMenu.dismiss()
            open = true
        },
        modifier = modifier.then(copyPasteMenu.modifier),
        leadingIcon = leadingIcon,
        onLongClick = copyPasteMenu::show,
        onLongClickLabel = stringResource(R.string.copy_or_paste),
        anchoredContent = {
            if (docked) MedTimerDockedTimePicker(open, time, onConfirm, close)
        },
    )
    if (!docked && open) {
        MedTimerTimePickerDialog(time, onConfirm, close)
    }
}

/**
 * An [EditValueField] that edits [date] with a date picker.
 * [value] is the text of the field.
 */
@Composable
fun DatePickerField(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    value: String = rememberFormattedDate(date),
    @DrawableRes leadingIcon: Int? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val docked = !windowAdaptiveInfo.prefersFullScreenDialog()
    val close = { open = false }
    val onConfirm: (LocalDate) -> Unit = {
        onDateChange(it)
        close()
    }
    val copyPasteMenu = rememberCopyPasteMenu(label, value, SystemDateTimeFormat::parseLocalDate, onDateChange, R.string.paste_no_date)
    EditValueField(
        value = value,
        label = label,
        onClick = {
            copyPasteMenu.dismiss()
            open = true
        },
        modifier = modifier.then(copyPasteMenu.modifier),
        leadingIcon = leadingIcon,
        onLongClick = copyPasteMenu::show,
        onLongClickLabel = stringResource(R.string.copy_or_paste),
        anchoredContent = {
            if (docked) MedTimerDockedDatePicker(open, date, onConfirm, close)
        },
    )
    if (!docked && open) {
        MedTimerDatePickerDialog(date, onConfirm, close)
    }
}

@MedTimerPreview
@Composable
private fun PickerFieldsPreview() {
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimePickerField(time = LocalTime.of(8, 5), onTimeChange = {}, label = "Time", leadingIcon = R.drawable.clock)
                DatePickerField(date = LocalDate.of(2026, 1, 8), onDateChange = {}, label = "Date", leadingIcon = R.drawable.calendar3)
            }
        }
    }
}
