package com.futsch1.medtimer.core.ui.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// The title padding of a Material 3 date picker.
private val DATE_PICKER_TITLE_PADDING = PaddingValues(start = 24.dp, end = 12.dp, top = 16.dp)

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
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.cancel))
            }
        },
    ) {
        // A custom title slot replaces the padding that DatePicker gives its default title.
        val titleModifier = Modifier.padding(DATE_PICKER_TITLE_PADDING)
        DatePicker(
            state = state,
            title = title?.let {
                { Text(stringResource(it), modifier = titleModifier) }
            } ?: { DatePickerDefaults.DatePickerTitle(displayMode = state.displayMode, modifier = titleModifier) },
        )
    }
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Days up to and including [maxDate], in the UTC midnight millis that the date picker uses. */
internal class NotAfter(private val maxDate: LocalDate) : SelectableDates {
    private val maxDateMillis = maxDate.toUtcMillis()

    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= maxDateMillis

    override fun isSelectableYear(year: Int): Boolean = year <= maxDate.year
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

@MedTimerPreview
@Composable
private fun MedTimerDatePickerDialogPreview() {
    MedTimerTheme {
        MedTimerDatePickerDialog(initialDate = LocalDate.of(2026, 1, 8), onConfirm = {}, onDismissRequest = {})
    }
}
