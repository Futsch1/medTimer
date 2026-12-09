package com.futsch1.medtimer.feature.ui.medicine

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.futsch1.medtimer.core.common.helpers.DoseAmountParser
import com.futsch1.medtimer.core.common.helpers.MedicineHelper
import com.futsch1.medtimer.core.ui.R
import com.futsch1.medtimer.core.ui.component.EditValueField
import com.futsch1.medtimer.core.ui.component.TextInputDialog

@Composable
fun EditTextButton(
    label: String,
    value: String,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    showStockEffect: Boolean = false,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    EditValueField(value = value, label = label, onClick = { showDialog = true }, modifier = modifier)
    if (showDialog) {
        EditTextDialog(
            label = label,
            initialValue = value,
            showStockEffect = showStockEffect,
            onDismiss = { showDialog = false },
            onConfirm = {
                if (it != value) onConfirm(it)
                showDialog = false
            },
        )
    }
}

@Composable
private fun EditTextDialog(
    label: String,
    initialValue: String,
    showStockEffect: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    TextInputDialog(
        title = label,
        label = label,
        onConfirm = onConfirm,
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(EditMedicineTestTags.EDIT_VALUE_DIALOG),
        fieldModifier = Modifier.testTag(EditMedicineTestTags.EDIT_VALUE_INPUT),
        initialValue = initialValue,
        supportingContent = if (showStockEffect) {
            { text -> StockEffectText(text) }
        } else {
            null
        },
    )
}

@Composable
internal fun StockEffectText(dosage: String) {
    val dose = DoseAmountParser.parse(dosage)
    Text(
        text = if (dose == null) {
            stringResource(R.string.stock_decrement_unreadable)
        } else {
            stringResource(R.string.stock_decrement_preview, MedicineHelper.formatAmount(dose.amount, dose.unit))
        },
        style = MaterialTheme.typography.bodySmall,
    )
}
