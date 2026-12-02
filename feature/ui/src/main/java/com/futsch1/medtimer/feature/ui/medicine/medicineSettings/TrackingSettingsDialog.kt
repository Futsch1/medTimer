package com.futsch1.medtimer.feature.ui.medicine.medicineSettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.domain.model.MedicineTracking
import com.futsch1.medtimer.core.domain.model.SubstanceStrength
import com.futsch1.medtimer.core.domain.model.TrackingMode
import com.futsch1.medtimer.core.ui.R
import java.text.NumberFormat
import java.text.ParsePosition

internal val TrackingMode.label: Int
    get() = when (this) {
        TrackingMode.UNITS -> R.string.tracking_medicine_mode
        TrackingMode.DOSAGE -> R.string.tracking_substance_mode
    }

private data class StrengthInput(val name: String = "", val amount: String = "", val measurementUnit: String = "") {
    fun toStrength(): SubstanceStrength? {
        val text = amount.trim()
        val end = ParsePosition(0)
        val format = NumberFormat.getNumberInstance().apply { isGroupingUsed = false }
        val value = format.parse(text, end)?.toDouble()?.takeIf { end.index == text.length } ?: return null
        return SubstanceStrength(name.trim(), value, measurementUnit.trim())
    }
}

@Composable
internal fun TrackingSettingsDialog(
    initial: MedicineTracking?,
    saving: Boolean,
    hasSaveError: Boolean,
    onDismiss: () -> Unit,
    onSave: (MedicineTracking) -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(initial?.mode ?: TrackingMode.UNITS) }
    var unit by rememberSaveable { mutableStateOf(initial?.unitName.orEmpty()) }
    var strengths by rememberSaveable(stateSaver = listSaver<List<StrengthInput>, String>(
        save = { items -> items.flatMap { listOf(it.name, it.amount, it.measurementUnit) } },
        restore = { values -> values.chunked(3).map { StrengthInput(it[0], it[1], it[2]) } },
    )) {
        mutableStateOf(initial?.strengths?.map {
            StrengthInput(it.substance, MedicineHelper.formatTrackedQuantity(it.amount), it.measurementUnit)
        } ?: listOf(StrengthInput()))
    }
    val parsed = strengths.mapNotNull(StrengthInput::toStrength)
    val configuration = MedicineTracking(mode, unit.trim(), parsed)
    val valid = parsed.size == strengths.size && configuration.isValid

    AlertDialog(
        title = { Text(stringResource(R.string.tracking_mode)) },
        onDismissRequest = { if (!saving) onDismiss() },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == TrackingMode.UNITS,
                        onClick = { mode = TrackingMode.UNITS },
                        label = { Text(stringResource(TrackingMode.UNITS.label)) },
                    )
                    FilterChip(
                        selected = mode == TrackingMode.DOSAGE,
                        onClick = { mode = TrackingMode.DOSAGE },
                        enabled = strengths.size == 1,
                        label = { Text(stringResource(TrackingMode.DOSAGE.label)) },
                    )
                }
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text(stringResource(R.string.tracking_medicine_unit)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                strengths.forEachIndexed { index, strength ->
                    StrengthFields(strength, onChange = { updated ->
                        strengths = strengths.toMutableList().apply { set(index, updated) }
                    }, onRemove = if (strengths.size > 1) {
                        { strengths = strengths.filterIndexed { position, _ -> position != index } }
                    } else null)
                }
                TextButton(onClick = {
                    mode = TrackingMode.UNITS
                    strengths += StrengthInput()
                }) {
                    Text(stringResource(R.string.tracking_add_substance))
                }
                if (initial == null) {
                    Text(stringResource(R.string.tracking_existing_amounts), style = MaterialTheme.typography.bodySmall)
                }
                if (hasSaveError) {
                    Text(stringResource(R.string.tracking_incompatible_amounts), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(configuration) }, enabled = valid && !saving) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun StrengthFields(strength: StrengthInput, onChange: (StrengthInput) -> Unit, onRemove: (() -> Unit)?) {
    OutlinedTextField(
        value = strength.name,
        onValueChange = { onChange(strength.copy(name = it)) },
        label = { Text(stringResource(R.string.tracking_substance)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = strength.amount,
        onValueChange = { onChange(strength.copy(amount = it)) },
        label = { Text(stringResource(R.string.tracking_strength_per_unit)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = strength.measurementUnit,
        onValueChange = { onChange(strength.copy(measurementUnit = it)) },
        label = { Text(stringResource(R.string.tracking_measurement_unit)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (onRemove != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.delete)) }
}
