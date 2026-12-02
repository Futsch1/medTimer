package com.futsch1.medtimer.feature.ui.symptoms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.domain.model.SymptomHistory
import com.futsch1.medtimer.core.ui.R
import java.time.LocalDate

@Composable
internal fun LogSymptomDialog(history: SymptomHistory, day: LocalDate, viewModel: SymptomsViewModel, onDismiss: () -> Unit) {
    var symptomId by rememberSaveable { mutableStateOf<Long?>(null) }
    var quantity by rememberSaveable(symptomId, day.toEpochDay()) { mutableStateOf("") }
    var saving by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    val available = history.symptoms.filterNot { it.archived }
    val symptom = available.firstOrNull { it.id == symptomId }
    val value = quantity.toIntOrNull()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(symptom?.name ?: stringResource(R.string.log_symptom)) },
        text = {
            if (symptom == null) {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(available, key = { it.id }) {
                        TextButton(onClick = { symptomId = it.id }, modifier = Modifier.fillMaxWidth()) { Text(it.name) }
                    }
                    if (available.isEmpty()) item { Text(stringResource(R.string.symptom_no_definitions)) }
                }
            } else {
                Column {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it; error = false },
                        label = { Text(stringResource(R.string.symptom_value)) },
                        supportingText = { Text("${symptom.minimum}–${symptom.maximum}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = error,
                    )
                }
            }
        },
        confirmButton = {
            if (symptom != null) {
                TextButton(enabled = !saving && value != null && value in symptom.minimum..symptom.maximum, onClick = {
                    saving = true
                    viewModel.log(symptom, day, checkNotNull(value)) { saved ->
                        saving = false
                        if (saved) onDismiss() else error = true
                    }
                }) { Text(stringResource(R.string.ok)) }
            }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
