package com.futsch1.medtimer.feature.ui.overview

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.core.domain.model.ReminderType
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.MedicineSwatch
import com.futsch1.medtimer.core.ui.component.rememberDialogViewModelStoreOwner
import com.futsch1.medtimer.core.ui.component.ScrollableAlertDialog
import com.futsch1.medtimer.core.ui.getIcon
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.rememberMedicineIcon
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import com.futsch1.medtimer.core.ui.time.rememberFormattedDate
import com.futsch1.medtimer.feature.ui.event.EventDialog
import java.time.LocalDate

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

@Composable
fun MedicineDetailsDialog(
    reminderId: Int,
    onDismissRequest: () -> Unit,
    viewModel: MedicineDetailsDialogViewModel = hiltViewModel(
        viewModelStoreOwner = rememberDialogViewModelStoreOwner(EventDialog.MedicineDetails(reminderId)),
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
                confirmButton = { TextButton(onClick = onDismissRequest) { Text(stringResource(R.string.close)) } },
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
            state.reminderType.getIcon(),
            stringResource(R.string.reminder),
            state.reminderSummary.joinToString("\n")
        ),
    )
    val stock = state.stockText?.let {
        listOf(
            DetailRow(
                icon = R.drawable.medication_pill_bottle,
                label = stringResource(R.string.medicine_stock),
                value = it,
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

@Composable
private fun MedicineDetailsContent(state: MedicineDetailsDialogUiState.Loaded) {
    val groups = detailGroups(state)
    BoxWithConstraints {
        if (maxWidth >= TWO_COLUMN_MIN_WIDTH && groups.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
                DetailGroups(
                    groups.filterIndexed { index, _ -> index % 2 == 0 },
                    Modifier.weight(1f)
                )
                DetailGroups(
                    groups.filterIndexed { index, _ -> index % 2 == 1 },
                    Modifier.weight(1f)
                )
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
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = if (row.alert != null) alertSegmentedColors() else ListItemDefaults.segmentedColors(),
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
private fun alertSegmentedColors(): ListItemColors {
    val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer
    return ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = onErrorContainer,
        leadingContentColor = onErrorContainer,
        trailingContentColor = onErrorContainer,
        overlineContentColor = onErrorContainer,
        supportingContentColor = onErrorContainer,
    )
}

@Composable
private fun RowIcon(@DrawableRes icon: Int) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ROW_ICON_SIZE))
}

@CoverageExcludedGenerated
@MedTimerPreview
@Preview(name = "Two columns", widthDp = 560, showBackground = true)
@Composable
private fun MedicineDetailsContentPreview() {
    val state = MedicineDetailsDialogUiState.Loaded(
        medicineName = "Vitamin X 500 mg",
        iconId = null,
        color = null,
        stockText = "2 pills left",
        isOutOfStock = true,
        productionDate = LocalDate.of(2025, 1, 31),
        expirationDate = LocalDate.of(2026, 1, 31),
        isExpired = true,
        notes = "Take with food. Do not combine with Medicine A.",
        reminderType = ReminderType.CONTINUOUS_INTERVAL,
        reminderSummary = listOf("Every 4 hours", "Continuous interval starting from 12/1/26 8:00 AM", "Take with water"),
    )
    MedTimerTheme {
        Surface {
            Column(modifier = Modifier.padding(24.dp)) {
                MedicineDetailsContent(state)
            }
        }
    }
}
