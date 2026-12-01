package com.futsch1.medtimer.feature.ui.overview

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.Reminder
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.MedicineSwatch
import com.futsch1.medtimer.core.ui.component.ScrollableAlertDialog
import com.futsch1.medtimer.core.ui.getIcon
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.rememberMedicineIcon
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.formatDuration
import com.futsch1.medtimer.core.ui.time.rememberFormattedDate
import com.futsch1.medtimer.core.ui.time.rememberFormattedDateTime
import com.futsch1.medtimer.core.ui.time.rememberFormattedInterval
import com.futsch1.medtimer.core.ui.time.rememberFormattedTime
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

object MedicineDetailsTestTags {
    const val DIALOG = "medicine_details_dialog"
}

private val GROUP_GAP = 12.dp

// Below this width, a column is too narrow for a date or a reminder line.
// A dialog at its 560dp maximum width has 512dp of content width.
private val TWO_COLUMN_MIN_WIDTH = 480.dp

// The default vertical padding of 10dp looks tight next to the 16dp outer corners of a segmented group.
private val ROW_PADDING = PaddingValues(16.dp)
private val ROW_ICON_SIZE = 20.dp

// The time text for a linked chain with a missing reminder.
private const val BROKEN_CHAIN_TIME = "?"

@Composable
fun MedicineDetailsDialog(
    reminderId: Int,
    onDismissRequest: () -> Unit,
    viewModel: MedicineDetailsDialogViewModel = hiltViewModel(
        viewModelStoreOwner = rememberEventDialogViewModelStoreOwner(
            EventDialog.MedicineDetails(
                reminderId
            )
        ),
    ) { factory: MedicineDetailsDialogViewModel.Factory -> factory.create(reminderId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (val current = state) {
        MedicineDetailsDialogUiState.Loading -> Unit
        MedicineDetailsDialogUiState.NotFound -> LaunchedEffect(Unit) { onDismissRequest() }
        is MedicineDetailsDialogUiState.Loaded -> {
            // The swatch shows only for a medicine with an icon.
            // A color alone does not get the header slot.
            val icon = current.iconId?.let { rememberMedicineIcon(it) }
            ScrollableAlertDialog(
                onDismissRequest = onDismissRequest,
                closeLabel = R.string.close,
                modifier = Modifier.testTag(MedicineDetailsTestTags.DIALOG),
                icon = icon?.let { { MedicineSwatch(icon = it, color = current.color) } },
                title = { Text(current.medicineName) },
            ) {
                MedicineDetailsContent(current)
            }
        }
    }
}

private data class DetailRow(
    @param:DrawableRes val icon: Int,
    val label: String,
    val value: String,
    val alert: Alert? = null,
)

private data class Alert(@param:StringRes val text: Int, @param:DrawableRes val icon: Int)

/**
 * The detail groups in the order reminder, stock, dates, notes.
 * The list contains no group without data.
 */
@Composable
private fun detailGroups(state: MedicineDetailsDialogUiState.Loaded): List<List<DetailRow>> {
    val reminder = listOf(
        DetailRow(
            state.reminder.type.getIcon(),
            stringResource(R.string.reminder),
            reminderText(state.reminder)
        ),
    )
    val stock = state.stock?.let {
        listOf(
            DetailRow(
                icon = R.drawable.medication_pill_bottle,
                label = stringResource(R.string.medicine_stock),
                value = stringResource(
                    R.string.medicine_stock_string,
                    MedicineHelper.formatAmount(it.amount, it.unit)
                ),
                alert = Alert(
                    R.string.out_of_stock,
                    R.drawable.exclamation_triangle_fill
                ).takeIf { state.isOutOfStock },
            )
        )
    }
    val dates = listOfNotNull(
        state.productionDate?.let {
            DetailRow(
                R.drawable.calendar_check,
                stringResource(R.string.production_date),
                rememberFormattedDate(it)
            )
        },
        state.expirationDate?.let {
            DetailRow(
                icon = R.drawable.hourglass_split,
                label = stringResource(R.string.expiration_date),
                value = rememberFormattedDate(it),
                alert = Alert(R.string.expired, R.drawable.ban).takeIf { state.isExpired },
            )
        },
    ).takeIf { it.isNotEmpty() }
    val notes = state.notes.takeIf { it.isNotEmpty() }?.let {
        listOf(DetailRow(R.drawable.journal_text, stringResource(R.string.notes), it))
    }
    return listOfNotNull(reminder, stock, dates, notes)
}

/** The reminder text with one line per fact. */
@Composable
private fun reminderText(reminder: ReminderDetails): String {
    val inactive = stringResource(R.string.inactive).takeUnless { reminder.isActive }
    val schedule = scheduleLines(reminder.schedule)
    return (listOfNotNull(inactive) + schedule + listOfNotNull(reminder.instructions)).joinToString(
        "\n"
    )
}

@Composable
private fun scheduleLines(schedule: ReminderSchedule): List<String> = when (schedule) {
    is ReminderSchedule.Interval -> listOf(
        stringResource(R.string.every_interval, rememberFormattedInterval(schedule.everyMinutes)),
        intervalWindowText(schedule.window),
    )

    is ReminderSchedule.TimeBased -> timeBasedLines(schedule)
    is ReminderSchedule.Linked -> linkedLines(schedule)
    // The type is OUT_OF_STOCK or EXPIRATION_DATE only while the frequency is not OFF.
    // OFF is the only value that the arrays do not contain.
    is ReminderSchedule.OutOfStock -> listOf(
        stringArrayResource(R.array.stock_reminder)[schedule.frequency.ordinal],
        MedicineHelper.formatAmount(schedule.threshold, schedule.unit),
    )

    is ReminderSchedule.Expiration -> listOf(
        stringResource(R.string.expiration_date),
        stringArrayResource(R.array.expiration_reminder)[schedule.frequency.ordinal],
    )

    ReminderSchedule.Refill -> listOf(stringResource(R.string.refill))
}

@Composable
private fun intervalWindowText(window: IntervalWindow): String = when (window) {
    is IntervalWindow.Continuous -> stringResource(
        R.string.continuous_from,
        rememberFormattedDateTime(window.start)
    )

    is IntervalWindow.Daily -> stringResource(
        R.string.daily_from_to,
        rememberFormattedTime(window.start),
        rememberFormattedTime(window.end),
    )
}

@Composable
private fun timeBasedLines(schedule: ReminderSchedule.TimeBased): List<String> {
    val everyDay = stringResource(R.string.every_day)
        .takeIf { schedule.weekdays.isEmpty() && !schedule.daysOfMonthLimited && schedule.cycle == null }
    val weekdays = rememberWeekdayNames(schedule.weekdays).takeIf { it.isNotEmpty() }
    val daysOfMonth =
        stringResource(R.string.day_of_month_limited).takeIf { schedule.daysOfMonthLimited }
    val cycle = schedule.cycle?.let {
        listOf(
            stringResource(R.string.cycle_reminder_summary, it.consecutiveDays, it.pauseDays),
            stringResource(R.string.cycle_start_date_summary, rememberFormattedDate(it.start)),
        )
    }.orEmpty()
    return listOfNotNull(everyDay, weekdays, daysOfMonth) + cycle
}

@Composable
private fun linkedLines(schedule: ReminderSchedule.Linked): List<String> {
    val baseTime = schedule.baseTime?.let { rememberFormattedTime(it) } ?: BROKEN_CHAIN_TIME
    val configuration = LocalConfiguration.current
    val delays = remember(
        schedule.delays,
        configuration
    ) { schedule.delays.joinToString(" ") { "+ ${formatDuration(it)}" } }
    return listOfNotNull(
        stringResource(R.string.linked_reminder_summary, baseTime),
        delays.takeIf { it.isNotEmpty() })
}

@Composable
private fun rememberWeekdayNames(weekdays: List<DayOfWeek>): String {
    val configuration = LocalConfiguration.current
    return remember(weekdays, configuration) {
        val locale = configuration.locales[0]
        weekdays.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    }
}

@Composable
private fun MedicineDetailsContent(state: MedicineDetailsDialogUiState.Loaded) {
    val groups = detailGroups(state)
    BoxWithConstraints {
        if (maxWidth >= TWO_COLUMN_MIN_WIDTH && groups.size > 1) {
            // The groups flow from left to right, two groups per row.
            // An odd last group keeps the width of one column.
            Column(verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
                groups.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(GROUP_GAP),
                        verticalAlignment = Alignment.Top
                    ) {
                        DetailGroups(pair.take(1), Modifier.weight(1f))
                        if (pair.size == 2) DetailGroups(
                            pair.drop(1),
                            Modifier.weight(1f)
                        ) else Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            DetailGroups(groups)
        }
    }
}

@Composable
private fun DetailGroups(groups: List<List<DetailRow>>, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
        groups.forEach { rows ->
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                rows.forEachIndexed { index, row -> DetailListItem(row, index, rows.size) }
            }
        }
    }
}

@Composable
private fun DetailListItem(row: DetailRow, index: Int, count: Int) {
    val colors = if (row.alert != null) {
        val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer
        ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = onErrorContainer,
            leadingContentColor = onErrorContainer,
            trailingContentColor = onErrorContainer,
            overlineContentColor = onErrorContainer,
            supportingContentColor = onErrorContainer,
        )
    } else {
        ListItemDefaults.segmentedColors()
    }
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = colors,
        // The default alignment changes to top for taller rows.
        // Then the icons of different rows do not align.
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = ROW_PADDING,
        leadingContent = { RowIcon(row.icon) },
        overlineContent = { Text(row.label) },
        supportingContent = row.alert?.let { { Text(stringResource(it.text)) } },
        trailingContent = row.alert?.let { { RowIcon(it.icon) } },
    ) {
        Text(row.value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RowIcon(@DrawableRes icon: Int) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ROW_ICON_SIZE))
}

@MedTimerPreview
@Preview(name = "Two columns", widthDp = 560, showBackground = true)
@Composable
private fun MedicineDetailsContentPreview() {
    val state = MedicineDetailsDialogUiState.Loaded(
        medicineName = "Vitamin X 500 mg",
        iconId = null,
        color = null,
        stock = MedicineStock(amount = 2.0, unit = "pills"),
        isOutOfStock = true,
        productionDate = LocalDate.of(2025, 1, 31),
        expirationDate = LocalDate.of(2026, 1, 31),
        isExpired = true,
        notes = "Take with food. Do not combine with Medicine A.",
        reminder = ReminderDetails(
            type = ReminderType.CONTINUOUS_INTERVAL,
            isActive = true,
            instructions = "Take with water",
            schedule = ReminderSchedule.Interval(
                everyMinutes = 240,
                window = IntervalWindow.Continuous(Instant.parse("2026-12-01T07:00:00Z"))
            ),
        ),
    )
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp)) {
                MedicineDetailsContent(state)
            }
        }
    }
}

private val previewReminders = listOf(
    ReminderDetails(
        ReminderType.TIME_BASED,
        isActive = true,
        instructions = null,
        ReminderSchedule.TimeBased(emptyList(), false, null)
    ),
    ReminderDetails(
        ReminderType.TIME_BASED,
        isActive = false,
        instructions = "Take with food",
        ReminderSchedule.TimeBased(
            listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            true,
            Cycle(21, 7, LocalDate.of(2026, 11, 1))
        ),
    ),
    ReminderDetails(
        ReminderType.WINDOWED_INTERVAL,
        isActive = true,
        instructions = null,
        ReminderSchedule.Interval(
            everyMinutes = 120,
            window = IntervalWindow.Daily(LocalTime.of(8, 0), LocalTime.of(22, 0))
        ),
    ),
    ReminderDetails(
        ReminderType.LINKED,
        isActive = true,
        instructions = null,
        ReminderSchedule.Linked(
            LocalTime.of(8, 0),
            listOf(Duration.ofMinutes(30), Duration.ofMinutes(90))
        ),
    ),
    ReminderDetails(
        ReminderType.OUT_OF_STOCK,
        isActive = true,
        instructions = null,
        ReminderSchedule.OutOfStock(Reminder.OutOfStockReminderType.ONCE, 2.0, "pills")
    ),
    ReminderDetails(
        ReminderType.EXPIRATION_DATE,
        isActive = true,
        instructions = null,
        ReminderSchedule.Expiration(Reminder.ExpirationReminderType.DAILY)
    ),
    ReminderDetails(
        ReminderType.REFILL,
        isActive = true,
        instructions = null,
        ReminderSchedule.Refill
    ),
)

@MedTimerPreview
@Composable
private fun ReminderRowsPreview() {
    MedTimerTheme {
        Surface {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(GROUP_GAP)
            ) {
                previewReminders.forEach { reminder ->
                    DetailListItem(
                        DetailRow(
                            reminder.type.getIcon(),
                            stringResource(R.string.reminder),
                            reminderText(reminder)
                        ), index = 0, count = 1
                    )
                }
            }
        }
    }
}
