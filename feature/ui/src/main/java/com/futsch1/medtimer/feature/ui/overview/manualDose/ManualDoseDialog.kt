package com.futsch1.medtimer.feature.ui.overview.manualDose

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.core.domain.model.Medicine
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.MedTimerTimePickerDialog
import com.futsch1.medtimer.core.ui.component.MedicineSwatch
import com.futsch1.medtimer.core.ui.preview.CoverageExcludedGenerated
import com.futsch1.medtimer.core.ui.preview.MedTimerPreview
import com.futsch1.medtimer.core.ui.rememberMedicineIcon
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalTime

object ManualDoseTestTags {
    const val DIALOG = "manual_dose_dialog"
    const val MEDICINE_SEARCH = "manual_dose_medicine_search"
    const val MEDICINE_LIST = "manual_dose_medicine_list"
    const val MEDICINE_ENTRY = "manual_dose_medicine_entry"
    const val EXISTING_MEDICINE_BUTTON = "manual_dose_existing_medicine_button"
    const val MEDICINE_CHOICES_DIVIDER = "manual_dose_medicine_choices_divider"
    const val AMOUNT_LIST = "manual_dose_amount_list"
    const val AMOUNT_ENTRY = "manual_dose_amount_entry"
    const val RECENT_DOSE = "manual_dose_recent_dose"
    const val CUSTOM_BUTTON = "manual_dose_custom_button"
    const val CUSTOM_INPUT = "manual_dose_custom_input"
    const val CUSTOM_CONFIRM = "manual_dose_custom_confirm"
    const val CUSTOM_CANCEL = "manual_dose_custom_cancel"
    const val CUSTOM_ERROR = "manual_dose_custom_error"
    const val SELECTED_DOSE_SUMMARY = "manual_dose_selected_summary"
    const val ENTER_TIME = "manual_dose_enter_time"
    const val LOG_CURRENT_TIME = "manual_dose_log_current_time"
    const val INTERVAL_RESET_PICKER = "manual_dose_interval_reset_picker"
    const val INTERVAL_RESET_MENU = "manual_dose_interval_reset_menu"
    const val QUICK_LOG_LABEL = "manual_dose_quick_log_label"
    const val CANCEL = "manual_dose_cancel"
    const val BACK = "manual_dose_back"
}

object ManualDoseConstants {
    /** About as many medicines as the list shows before it scrolls; below that a search field is just clutter. */
    const val SEARCH_MIN_MEDICINES = 4
}

@Composable
fun ManualDoseDialog(
    onLogged: (ManualDoseSaveResult) -> Unit,
    onDismissDialog: () -> Unit,
    viewModel: ManualDoseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle(initialValue = ManualDoseState())
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var selectedResetIntervalReminderId by rememberSaveable(
        state.selectedMedicine?.medicine?.id,
        state.selectedMedicine?.label,
    ) { mutableStateOf<Int?>(null) }
    val selectedResetIntervalReminder = state.manualDoseIntervalReminders.firstOrNull {
        it.id == selectedResetIntervalReminderId
    }
    val onLogManualDose: (LocalTime?) -> Unit = { time ->
        viewModel.selectTimeAndLog(time, selectedResetIntervalReminder?.id, onLogged)
    }

    Dialog(
        onDismissRequest = onDismissDialog,
        properties = DialogProperties(
            dismissOnBackPress = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        DialogContent(
            state = state,
            searchQuery = viewModel.searchQuery,
            onSearch = viewModel::search,
            onSelectMedicineEntry = { viewModel.selectMedicineEntry(it) },
            onSelectAmount = viewModel::selectAmount,
            selectedResetIntervalReminderId = selectedResetIntervalReminder?.id,
            onSelectResetIntervalReminder = { selectedResetIntervalReminderId = it },
            onLogManualDose = onLogManualDose,
            onLogRecentDose = { viewModel.logRecentDose(it, onLogged) },
            onDeleteRecentDose = { viewModel.deleteRecentDose(it) },
            onEnterTime = { showTimePicker = true },
            onStepBack = viewModel::goOneStepBack,
            onDismissDialog = onDismissDialog,
        )
    }

    if (showTimePicker) {
        MedTimerTimePickerDialog(
            initialTime = LocalTime.now(),
            onConfirm = { time ->
                showTimePicker = false
                onLogManualDose(time)
            },
            onDismissRequest = { showTimePicker = false },
        )
    }
}

@Composable
private fun DialogContent(
    state: ManualDoseState,
    searchQuery: String,
    onSearch: (String) -> Unit,
    onSelectMedicineEntry: (ManualDoseMedicineEntry) -> Unit,
    onSelectAmount: (String) -> Unit,
    selectedResetIntervalReminderId: Int?,
    onSelectResetIntervalReminder: (Int?) -> Unit,
    onLogManualDose: (LocalTime?) -> Unit,
    onLogRecentDose: (ManualDoseMedicineWithAmountEntry) -> Unit,
    onDeleteRecentDose: (ManualDoseMedicineWithAmountEntry) -> Unit,
    onEnterTime: () -> Unit,
    onStepBack: () -> Unit,
    onDismissDialog: () -> Unit,
) {
    var showExistingMedicines by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (state.step == ManualDoseStep.MEDICINE) onDismissDialog() else onStepBack()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 520.dp)
            .heightIn(max = 680.dp)
            .testTag(ManualDoseTestTags.DIALOG),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)) {
            Header(
                state = state,
                modifier = Modifier.padding(horizontal = 24.dp),
                onStepBack = onStepBack
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(
                        if (state.step == ManualDoseStep.MEDICINE) {
                            Modifier.verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DoseStepContent(
                    state = state,
                    showExistingMedicines = showExistingMedicines,
                    onShowExistingMedicines = { showExistingMedicines = true },
                    searchQuery = searchQuery,
                    onSearch = onSearch,
                    onSelectMedicineEntry = onSelectMedicineEntry,
                    onSelectAmount = onSelectAmount,
                    selectedResetIntervalReminderId = selectedResetIntervalReminderId,
                    onSelectResetIntervalReminder = onSelectResetIntervalReminder,
                    onLogManualDose = onLogManualDose,
                    onLogRecentDose = onLogRecentDose,
                    onDeleteRecentDose = onDeleteRecentDose,
                    onEnterTime = onEnterTime,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismissDialog,
                    modifier = Modifier.testTag(ManualDoseTestTags.CANCEL),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                if (state.step != ManualDoseStep.MEDICINE) {
                    OutlinedButton(
                        onClick = onStepBack,
                        modifier = Modifier.testTag(ManualDoseTestTags.BACK),
                    ) {
                        Text(stringResource(R.string.back))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.DoseStepContent(
    state: ManualDoseState,
    showExistingMedicines: Boolean,
    onShowExistingMedicines: () -> Unit,
    searchQuery: String,
    onSearch: (String) -> Unit,
    onSelectMedicineEntry: (ManualDoseMedicineEntry) -> Unit,
    onSelectAmount: (String) -> Unit,
    selectedResetIntervalReminderId: Int?,
    onSelectResetIntervalReminder: (Int?) -> Unit,
    onLogManualDose: (LocalTime?) -> Unit,
    onLogRecentDose: (ManualDoseMedicineWithAmountEntry) -> Unit,
    onDeleteRecentDose: (ManualDoseMedicineWithAmountEntry) -> Unit,
    onEnterTime: () -> Unit,
) {
    when (state.step) {
        ManualDoseStep.MEDICINE -> {
            Column {
                if (!showExistingMedicines && state.lastCustomDoses.isNotEmpty()) {
                    RecentDoses(
                        doses = state.lastCustomDoses,
                        selectedDateTime = state.selectedDateTime.orEmpty(),
                        onLogRecentDose = onLogRecentDose,
                        onDeleteRecentDose = onDeleteRecentDose
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                CustomButton(
                    R.string.medicine_name,
                    Modifier.fillMaxWidth(),
                    requireNonBlank = true,
                    buttonLabel = R.string.use_custom_medication,
                ) { name -> onSelectMedicineEntry(ManualDoseMedicineEntry(name, null)) }
                HorizontalDivider(
                    modifier = Modifier
                        .padding(vertical = 6.dp)
                        .testTag(ManualDoseTestTags.MEDICINE_CHOICES_DIVIDER),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                if (showExistingMedicines) {
                    if (state.totalEntries > ManualDoseConstants.SEARCH_MIN_MEDICINES) {
                        MedicineSearchField(searchQuery, onSearch)
                    }
                    MedicineList(
                        medicineEntries = state.medicineEntries,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .heightIn(max = 300.dp),
                        onSelectMedicineEntry = onSelectMedicineEntry
                    )
                } else {
                    OutlinedButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(ManualDoseTestTags.EXISTING_MEDICINE_BUTTON),
                        onClick = onShowExistingMedicines,
                    ) {
                        Text(stringResource(R.string.use_existing_medication))
                    }
                }
            }
        }

        ManualDoseStep.AMOUNT -> {
            SectionLabel(R.string.amount)
            OutlinedButton(onClick = { onSelectAmount("") }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.no_amount))
            }
            CustomButton(R.string.amount, Modifier.fillMaxWidth(), onEntered = onSelectAmount)
            AmountList(
                amounts = state.amounts,
                modifier = Modifier.weight(1f, fill = false),
                onSelectAmount = onSelectAmount,
            )
        }

        ManualDoseStep.TIME -> {
            Text(
                text = stringResource(R.string.time),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SelectedDoseSummary(state)
            if (state.manualDoseIntervalReminders.isNotEmpty()) {
                IntervalResetPicker(
                    reminders = state.manualDoseIntervalReminders,
                    selectedReminderId = selectedResetIntervalReminderId,
                    onSelectReminder = onSelectResetIntervalReminder,
                )
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ManualDoseTestTags.LOG_CURRENT_TIME),
                onClick = { onLogManualDose(null) },
            ) {
                Text(stringResource(R.string.log_at_current_time, state.selectedDateTime.orEmpty()))
            }
            OutlinedButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ManualDoseTestTags.ENTER_TIME),
                onClick = onEnterTime,
            ) {
                Text(stringResource(R.string.log_at_another_time))
            }
        }
    }
}

@Composable
private fun IntervalResetPicker(
    reminders: ImmutableList<ManualDoseIntervalReminder>,
    selectedReminderId: Int?,
    onSelectReminder: (Int?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedReminder = reminders.firstOrNull { it.id == selectedReminderId }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedReminder?.summary ?: stringResource(R.string.off),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.reset_interval)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .testTag(ManualDoseTestTags.INTERVAL_RESET_PICKER),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.testTag(ManualDoseTestTags.INTERVAL_RESET_MENU),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.off)) },
                onClick = {
                    onSelectReminder(null)
                    expanded = false
                },
            )
            reminders.forEach { reminder ->
                DropdownMenuItem(
                    text = { Text(reminder.summary) },
                    onClick = {
                        onSelectReminder(reminder.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun Header(state: ManualDoseState, modifier: Modifier = Modifier, onStepBack: () -> Unit) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.log_additional_dose),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        GuidedSteps(state, onStepBack)
        if (state.step == ManualDoseStep.AMOUNT) {
            Text(
                text = state.selectedMedicine?.label.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun headerStepLabel(step: ManualDoseStep): String = when (step) {
    ManualDoseStep.MEDICINE -> stringResource(R.string.medicine)
    ManualDoseStep.AMOUNT -> stringResource(R.string.amount)
    ManualDoseStep.TIME -> stringResource(R.string.time)
}

@Composable
private fun GuidedSteps(state: ManualDoseState, onStepBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ManualDoseStep.entries.forEachIndexed { index, step ->
            val complete = index < state.step.ordinal
            HeaderStepItem(
                modifier = Modifier.weight(1f),
                label = headerStepLabel(step),
                current = step == state.step,
                complete = complete,
                index = index,
                enabled = complete,
                onClick = headerStepClick(step, state.step, onStepBack),
            )
        }
    }
}

private fun headerStepClick(
    step: ManualDoseStep,
    currentStep: ManualDoseStep,
    onStepBack: () -> Unit,
): () -> Unit = {
    when (step) {
        ManualDoseStep.MEDICINE -> when (currentStep) {
            ManualDoseStep.AMOUNT -> onStepBack()
            ManualDoseStep.TIME -> repeat(2) { onStepBack() }
            ManualDoseStep.MEDICINE -> Unit
        }

        ManualDoseStep.AMOUNT -> if (currentStep == ManualDoseStep.TIME) onStepBack()
        ManualDoseStep.TIME -> Unit
    }
}

@Composable
private fun HeaderStepItem(
    modifier: Modifier,
    label: String,
    current: Boolean,
    complete: Boolean,
    index: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = when {
            current -> MaterialTheme.colorScheme.primaryContainer
            complete -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        onClick = onClick,
        enabled = enabled,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HeaderIcon(complete, current, index)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (current) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun HeaderIcon(complete: Boolean, current: Boolean, index: Int) {
    if (complete) {
        Icon(
            painter = painterResource(R.drawable.check2_circle),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    } else {
        Surface(
            shape = CircleShape,
            color = if (current) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
            modifier = Modifier.size(20.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = (index + 1).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (current) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun SelectedDoseSummary(state: ManualDoseState) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ManualDoseTestTags.SELECTED_DOSE_SUMMARY),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = state.selectedMedicine?.label.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            state.selectedAmount?.takeIf(String::isNotBlank)?.let { amount ->
                Text(
                    text = amount,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(@StringRes label: Int) {
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun RecentDoses(
    doses: ImmutableList<ManualDoseMedicineWithAmountEntry>,
    selectedDateTime: String,
    onLogRecentDose: (ManualDoseMedicineWithAmountEntry) -> Unit,
    onDeleteRecentDose: (ManualDoseMedicineWithAmountEntry) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.quick_log, selectedDateTime),
            modifier = Modifier.testTag(ManualDoseTestTags.QUICK_LOG_LABEL),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        doses.forEach { dose ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .testTag(ManualDoseTestTags.RECENT_DOSE),
                    onClick = { onLogRecentDose(dose) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = dose.label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        if (dose.amount.isNotBlank()) {
                            Text(
                                text = dose.amount,
                                modifier = Modifier.padding(start = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
                IconButton(onClick = { onDeleteRecentDose(dose) }) {
                    Icon(
                        painter = painterResource(R.drawable.trash),
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CustomButton(
    @StringRes text: Int,
    modifier: Modifier = Modifier,
    requireNonBlank: Boolean = false,
    @StringRes buttonLabel: Int = R.string.custom,
    onEntered: (String) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    OutlinedButton(
        modifier = modifier.testTag(ManualDoseTestTags.CUSTOM_BUTTON),
        onClick = { value = ""; showError = false; showDialog = true },
    ) {
        Text(stringResource(buttonLabel))
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.log_additional_dose)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { value = it; showError = false },
                        label = { Text(stringResource(text)) },
                        isError = showError,
                        modifier = Modifier.testTag(ManualDoseTestTags.CUSTOM_INPUT),
                    )
                    if (showError) {
                        Text(
                            text = stringResource(R.string.medicine_name_required),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag(ManualDoseTestTags.CUSTOM_ERROR),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.testTag(ManualDoseTestTags.CUSTOM_CONFIRM),
                    onClick = {
                        val entered = value.trim()
                        if (requireNonBlank && entered.isEmpty()) {
                            showError = true
                        } else {
                            onEntered(entered)
                            showDialog = false
                        }
                    },
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.testTag(ManualDoseTestTags.CUSTOM_CANCEL),
                    onClick = { showDialog = false },
                ) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun MedicineSearchField(query: String, onSearch: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onSearch,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ManualDoseTestTags.MEDICINE_SEARCH),
        label = { Text(stringResource(R.string.search)) },
        leadingIcon = { Icon(painterResource(R.drawable.search), contentDescription = null) },
        singleLine = true,
    )
}

@Composable
fun MedicineList(
    medicineEntries: ImmutableList<ManualDoseMedicineEntry>,
    modifier: Modifier = Modifier,
    onSelectMedicineEntry: (ManualDoseMedicineEntry) -> Unit
) {
    LazyColumn(
        modifier = modifier
            .testTag(ManualDoseTestTags.MEDICINE_LIST),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(medicineEntries, key = { entry ->
            entry.medicine?.let { "medicine:${it.id}:${entry.label}" } ?: "label:${entry.label}"
        }) { entry ->
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ManualDoseTestTags.MEDICINE_ENTRY)
                    .clickable { onSelectMedicineEntry(entry) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    entry.medicine?.let { medicine ->
                        MedicineSwatch(
                            icon = rememberMedicineIcon(medicine.iconId),
                            color = medicine.color.takeIf { medicine.useColor },
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    }
                    Text(
                        text = entry.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Icon(
                        painter = painterResource(R.drawable.chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AmountList(
    amounts: ImmutableList<String>,
    modifier: Modifier = Modifier,
    onSelectAmount: (String) -> Unit,
) {
    LazyColumn(
        modifier = modifier
            .heightIn(max = 300.dp)
            .testTag(ManualDoseTestTags.AMOUNT_LIST),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(amounts, key = { it }) { amount ->
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ManualDoseTestTags.AMOUNT_ENTRY)
                    .clickable { onSelectAmount(amount) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(amount, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

fun previewState(step: ManualDoseStep): ManualDoseState = ManualDoseState(
    medicineEntries = listOf(
        ManualDoseMedicineEntry("Last dose", Medicine.default().copy(id = 3)),
        ManualDoseMedicineEntry("Vitamin X 500 mg", Medicine.default().copy(id = 1, useColor = true)),
        ManualDoseMedicineEntry("Medicine A", Medicine.default().copy(id = 2)),
    ).toImmutableList(),
    lastCustomDoses = listOf(ManualDoseMedicineWithAmountEntry("Medicine C", null, "5 mg")).toImmutableList(),
    amounts = listOf("1 tablet", "2 tablets").toImmutableList(),
    manualDoseIntervalReminders = listOf(
        ManualDoseIntervalReminder(
            "Every 6 hours, continuous interval",
            4
        )
    ).toImmutableList(),
    selectedMedicine = ManualDoseMedicineEntry("Vitamin X 500 mg", Medicine.default().copy(id = 1)),
    selectedAmount = "1 tablet",
    selectedDateTime = "08/01/2026 11:30 AM",
    step = step,
)

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
fun ManualDosePreviewMedicine() {
    ManualDosePreview(ManualDoseStep.MEDICINE)
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
fun ManualDosePreviewAmount() {
    ManualDosePreview(ManualDoseStep.AMOUNT)
}

@CoverageExcludedGenerated
@MedTimerPreview
@Composable
fun ManualDosePreviewTime() {
    ManualDosePreview(ManualDoseStep.TIME)
}

@Composable
private fun ManualDosePreview(step: ManualDoseStep) {
    MedTimerTheme {
        Surface {
            DialogContent(
                state = previewState(step),
                searchQuery = "",
                onSearch = {},
                onSelectMedicineEntry = {},
                onSelectAmount = {},
                selectedResetIntervalReminderId = null,
                onSelectResetIntervalReminder = {},
                onLogManualDose = {},
                onLogRecentDose = {},
                onDeleteRecentDose = {},
                onEnterTime = {},
                onStepBack = {},
                onDismissDialog = {},
            )
        }
    }
}
