package com.futsch1.medtimer.core.ui.component

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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

/** An [EditValueField] that edits [time] with a time picker. */
@Composable
fun TimePickerField(
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    PickerField(
        value = time,
        onValueChange = onTimeChange,
        text = rememberFormattedTime(time),
        label = label,
        modifier = modifier,
        leadingIcon = leadingIcon,
        windowAdaptiveInfo = windowAdaptiveInfo,
        parse = SystemDateTimeFormat::parseLocalTime,
        pasteFailedMessage = R.string.paste_no_time,
        dockedPicker = { open, onConfirm, close -> MedTimerDockedTimePicker(open, time, onConfirm, close) },
        pickerDialog = { onConfirm, close -> MedTimerTimePickerDialog(time, onConfirm, close) },
    )
}

/** An [EditValueField] that edits [date] with a date picker. */
@Composable
fun DatePickerField(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    PickerField(
        value = date,
        onValueChange = onDateChange,
        text = rememberFormattedDate(date),
        label = label,
        modifier = modifier,
        leadingIcon = leadingIcon,
        windowAdaptiveInfo = windowAdaptiveInfo,
        parse = SystemDateTimeFormat::parseLocalDate,
        pasteFailedMessage = R.string.paste_no_date,
        dockedPicker = { open, onConfirm, close -> MedTimerDockedDatePicker(open, date, onConfirm, close) },
        pickerDialog = { onConfirm, close -> MedTimerDatePickerDialog(date, onConfirm, close) },
    )
}

@Composable
private fun <T : Any> PickerField(
    value: T,
    onValueChange: (T) -> Unit,
    text: String,
    label: String,
    modifier: Modifier,
    @DrawableRes leadingIcon: Int?,
    windowAdaptiveInfo: WindowAdaptiveInfo,
    parse: (Context, String) -> T?,
    @StringRes pasteFailedMessage: Int,
    dockedPicker: @Composable (open: Boolean, onConfirm: (T) -> Unit, close: () -> Unit) -> Unit,
    pickerDialog: @Composable (onConfirm: (T) -> Unit, close: () -> Unit) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val docked = !windowAdaptiveInfo.prefersFullScreenDialog()
    val close = { open = false }
    val onConfirm: (T) -> Unit = {
        onValueChange(it)
        close()
    }
    val copyPasteMenu = rememberCopyPasteMenu(label, text, parse, onValueChange, pasteFailedMessage)
    EditValueField(
        value = text,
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
            if (docked) dockedPicker(open, onConfirm, close)
        },
    )
    if (!docked && open) {
        pickerDialog(onConfirm, close)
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
