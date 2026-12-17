package com.futsch1.medtimer.core.ui.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// The title padding of a Material 3 date picker.
private val DATE_PICKER_TITLE_PADDING = PaddingValues(start = 24.dp, end = 12.dp, top = 16.dp)

// The container width of a Material 3 docked date picker.
private val DOCKED_DATE_PICKER_WIDTH = 360.dp

/** With [maxDate] set, later days cannot be picked. */
@Composable
fun MedTimerDatePickerDialog(
    initialDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes title: Int? = null,
    maxDate: LocalDate? = null,
) {
    val state = rememberUtcDatePickerState(initialDate, maxDate)

    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier.testTag(PickerTestTags.DATE_PICKER),
        confirmButton = { DatePickerConfirmButton(state, onConfirm) },
        dismissButton = { PickerCancelButton(onDismissRequest) },
    ) {
        // A custom title slot replaces the padding that DatePicker gives its default title.
        val titleModifier = Modifier.padding(DATE_PICKER_TITLE_PADDING)
        // A new DatePicker per mode skips the mode-switch animation, whose size change jitters the dialog.
        key(state.displayMode) {
            DatePicker(
                state = state,
                title = title?.let {
                    { Text(stringResource(it), modifier = titleModifier) }
                } ?: { DatePickerDefaults.DatePickerTitle(displayMode = state.displayMode, modifier = titleModifier) },
            )
        }
    }
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Days up to and including [maxDate], in the UTC midnight millis that the date picker uses. */
internal class NotAfter(private val maxDate: LocalDate) : SelectableDates {
    private val maxDateMillis = maxDate.toUtcMillis()

    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxDateMillis

    override fun isSelectableYear(year: Int): Boolean = year <= maxDate.year
}

/**
 * A date picker in a popup anchored to its field, as the Material 3 docked date picker.
 * Call it inside the layout of the field. See [DockedPickerPopup].
 * The calendar has no title and no headline, because the field names the date.
 * The mode toggle sits in the button row, as in the docked time picker.
 */
@Composable
fun MedTimerDockedDatePicker(
    expanded: Boolean,
    initialDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DockedPickerPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier
            .testTag(PickerTestTags.DATE_PICKER)
            .requiredWidth(DOCKED_DATE_PICKER_WIDTH),
    ) {
        val state = rememberUtcDatePickerState(initialDate)
        Column {
            // The calendar shrinks before the buttons do.
            Box(Modifier.weight(1f, fill = false)) {
                // A new DatePicker per mode skips the mode-switch animation, which moves the popup while the size animates.
                key(state.displayMode) {
                    DatePicker(
                        state = state,
                        title = null,
                        headline = null,
                        showModeToggle = false,
                        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                }
            }
            DockedPickerActions(
                modeToggle = { DatePickerModeToggle(state) },
                onCancel = onDismissRequest,
                confirmButton = { DatePickerConfirmButton(state, onConfirm) },
                modifier = Modifier.padding(start = 12.dp, end = 6.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun DatePickerModeToggle(state: DatePickerState) {
    val pickerMode = state.displayMode == DisplayMode.Picker
    IconButton(onClick = { state.displayMode = if (pickerMode) DisplayMode.Input else DisplayMode.Picker }) {
        Icon(
            painter = painterResource(if (pickerMode) R.drawable.keyboard else R.drawable.calendar3),
            contentDescription = stringResource(if (pickerMode) R.string.switch_to_text_input else R.string.switch_to_calendar),
        )
    }
}

// DatePickerState works in UTC midnight millis, independent of the device time zone.
@Composable
private fun rememberUtcDatePickerState(initialDate: LocalDate, maxDate: LocalDate? = null): DatePickerState =
    rememberDatePickerState(
        initialSelectedDateMillis = initialDate.toUtcMillis(),
        selectableDates = remember(maxDate) { maxDate?.let(::NotAfter) ?: DatePickerDefaults.AllDates },
    )

@Composable
private fun DatePickerConfirmButton(state: DatePickerState, onConfirm: (LocalDate) -> Unit) {
    TextButton(
        modifier = Modifier.testTag(PickerTestTags.CONFIRM),
        enabled = state.selectedDateMillis != null,
        onClick = {
            state.selectedDateMillis?.let { millis ->
                onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
            }
        },
    ) {
        Text(stringResource(R.string.ok))
    }
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
private fun MedTimerDatePickerDialogPreview() {
    MedTimerTheme {
        MedTimerDatePickerDialog(initialDate = LocalDate.of(2026, 1, 8), onConfirm = {}, onDismissRequest = {})
    }
}
