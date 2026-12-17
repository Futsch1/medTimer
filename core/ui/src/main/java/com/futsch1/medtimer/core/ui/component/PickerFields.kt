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
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.SystemDateTimeFormat
import com.futsch1.medtimer.core.ui.time.rememberFormattedDate
import com.futsch1.medtimer.core.ui.time.rememberFormattedTime
import java.time.LocalDate
import java.time.LocalDateTime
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
 * [value] is the text of the field. [pickerTitle] titles the picker dialog only, because the field names the time of a docked picker.
 * [is24Hour] overrides the system 12- or 24-hour setting when set.
 */
@Composable
fun TimePickerField(
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    value: String = rememberFormattedTime(time),
    @DrawableRes leadingIcon: Int? = null,
    pickerTitle: String? = null,
    is24Hour: Boolean? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    PickerField(
        value = time,
        onValueChange = onTimeChange,
        text = value,
        label = label,
        modifier = modifier,
        leadingIcon = leadingIcon,
        windowAdaptiveInfo = windowAdaptiveInfo,
        parse = SystemDateTimeFormat::parseLocalTime,
        pasteFailedMessage = R.string.paste_no_time,
        dockedPicker = { open, onConfirm, close -> MedTimerDockedTimePicker(open, time, onConfirm, close, is24Hour = is24Hour) },
        pickerDialog = { onConfirm, close -> MedTimerTimePickerDialog(time, onConfirm, close, title = pickerTitle, is24Hour = is24Hour) },
    )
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
    PickerField(
        value = date,
        onValueChange = onDateChange,
        text = value,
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

/**
 * An [EditValueField] that edits [dateTime] with a date picker and then a time picker.
 * Dismissing either picker keeps [dateTime].
 * [value] is the text of the field.
 */
@Composable
fun DateTimePickerField(
    dateTime: LocalDateTime,
    onDateTimeChange: (LocalDateTime) -> Unit,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    var datePickerOpen by rememberSaveable { mutableStateOf(false) }
    // The time picker shows while the date picked in the first step waits here.
    var pickedDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val docked = !windowAdaptiveInfo.prefersFullScreenDialog()
    val closeDatePicker = { datePickerOpen = false }
    val closeTimePicker = { pickedDate = null }
    val onDateConfirm: (LocalDate) -> Unit = {
        datePickerOpen = false
        pickedDate = it
    }
    val onTimeConfirm: (LocalTime) -> Unit = { time ->
        pickedDate?.let { onDateTimeChange(LocalDateTime.of(it, time)) }
        closeTimePicker()
    }
    EditValueField(
        value = value,
        label = label,
        onClick = { datePickerOpen = true },
        modifier = modifier,
        leadingIcon = leadingIcon,
        anchoredContent = {
            if (docked) {
                MedTimerDockedDatePicker(datePickerOpen, dateTime.toLocalDate(), onDateConfirm, closeDatePicker)
                MedTimerDockedTimePicker(pickedDate != null, dateTime.toLocalTime(), onTimeConfirm, closeTimePicker)
            }
        },
    )
    if (!docked) {
        if (datePickerOpen) MedTimerDatePickerDialog(dateTime.toLocalDate(), onDateConfirm, closeDatePicker)
        if (pickedDate != null) MedTimerTimePickerDialog(dateTime.toLocalTime(), onTimeConfirm, closeTimePicker)
    }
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

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun PickerFieldsPreview() {
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimePickerField(time = LocalTime.of(8, 5), onTimeChange = {}, label = "Time", leadingIcon = R.drawable.clock)
                DatePickerField(date = LocalDate.of(2026, 1, 8), onDateChange = {}, label = "Date", leadingIcon = R.drawable.calendar3)
                DateTimePickerField(
                    dateTime = LocalDateTime.of(2026, 1, 8, 8, 5),
                    onDateTimeChange = {},
                    label = "Interval start",
                    value = "1/8/2026 8:05 AM",
                )
            }
        }
    }
}
