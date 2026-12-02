package com.futsch1.medtimer.feature.ui.symptoms

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futsch1.medtimer.core.domain.model.Symptom
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.MedTimerTopAppBar
import com.futsch1.medtimer.core.ui.component.MedTimerTimePickerDialog
import com.futsch1.medtimer.core.ui.theme.MedTimerTheme
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@AndroidEntryPoint
class SymptomsFragment : Fragment() {
    private val viewModel: SymptomsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MedTimerTheme {
                    val history by viewModel.history.collectAsStateWithLifecycle()
                    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
                    val selected = history.symptoms.firstOrNull { it.id == selectedId }
                    Column(Modifier.fillMaxSize()) {
                        MedTimerTopAppBar(title = stringResource(R.string.symptoms))
                        Button(onClick = { selectedId = 0 }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(stringResource(R.string.add_symptom))
                        }
                        LazyColumn {
                            items(history.symptoms.sortedWith(compareBy({ it.archived }, { it.name.lowercase() })), key = { it.id }) { symptom ->
                                ListItem(
                                    supportingContent = {
                                        val frequency = when {
                                            symptom.archived -> stringResource(R.string.symptom_archived)
                                            symptom.reminderMinute == null -> stringResource(R.string.symptom_on_demand)
                                            else -> "${stringResource(R.string.daily)} · ${reminderTime(symptom.reminderMinute ?: 0)}"
                                        }
                                        Text("${symptom.minimum}–${symptom.maximum} · $frequency")
                                    },
                                    modifier = Modifier.clickable { selectedId = symptom.id },
                                ) { Text(symptom.name) }
                            }
                        }
                    }
                    if (selectedId == 0L || selected != null) {
                        SymptomEditor(
                            symptom = selected,
                            hasLogs = history.logs.any { it.symptomId == selectedId },
                            onDismiss = { selectedId = null },
                            onSave = viewModel::save,
                        )
                    }
                }
            }
        }
}

internal fun reminderTime(minute: Int): String =
    LocalTime.ofSecondOfDay(minute * 60L).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

@Composable
private fun SymptomEditor(
    symptom: Symptom?,
    hasLogs: Boolean,
    onDismiss: () -> Unit,
    onSave: (Symptom, (Boolean) -> Unit) -> Unit,
) {
    var name by rememberSaveable(symptom?.id) { mutableStateOf(symptom?.name.orEmpty()) }
    var minimum by rememberSaveable(symptom?.id) { mutableStateOf(symptom?.minimum?.toString() ?: "0") }
    var maximum by rememberSaveable(symptom?.id) { mutableStateOf(symptom?.maximum?.toString() ?: "10") }
    var daily by rememberSaveable(symptom?.id) { mutableStateOf(symptom?.reminderMinute != null) }
    var minute by rememberSaveable(symptom?.id) { mutableStateOf(symptom?.reminderMinute ?: 9 * 60) }
    var timePicker by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    val lower = minimum.toIntOrNull()
    val upper = maximum.toIntOrNull()
    val valid = name.isNotBlank() && lower != null && upper != null && lower < upper

    fun save(archived: Boolean) {
        saving = true
        onSave(Symptom(symptom?.id ?: 0, name.trim(), checkNotNull(lower), checkNotNull(upper), minute.takeIf { daily }, archived)) {
            saving = false
            if (it) onDismiss() else error = true
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(symptom?.name ?: stringResource(R.string.add_symptom)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
                Text(stringResource(R.string.symptom_scale))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        minimum, { minimum = it }, modifier = Modifier.weight(1f), enabled = !hasLogs,
                        label = { Text(stringResource(R.string.symptom_scale_min)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    )
                    OutlinedTextField(
                        maximum, { maximum = it }, modifier = Modifier.weight(1f), enabled = !hasLogs,
                        label = { Text(stringResource(R.string.symptom_scale_max)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    )
                }
                FilterChip(!daily, { daily = false }, label = { Text(stringResource(R.string.symptom_on_demand)) })
                FilterChip(daily, { daily = true }, label = { Text(stringResource(R.string.symptom_daily)) })
                if (daily) {
                    TextButton(onClick = { timePicker = true }) { Text(reminderTime(minute)) }
                }
                if (symptom != null) {
                    TextButton(enabled = valid && !saving, onClick = { save(!symptom.archived) }) {
                        Text(stringResource(if (symptom.archived) R.string.restore else R.string.symptom_archive))
                    }
                }
                if (error) Text(stringResource(R.string.invalid_input))
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = { save(symptom?.archived == true) }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (timePicker) {
        MedTimerTimePickerDialog(
            initialTime = LocalTime.ofSecondOfDay(minute * 60L),
            onConfirm = { minute = it.hour * 60 + it.minute; timePicker = false },
            onDismissRequest = { timePicker = false },
        )
    }
}
