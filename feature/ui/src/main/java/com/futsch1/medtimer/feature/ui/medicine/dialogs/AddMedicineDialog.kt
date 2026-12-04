package com.futsch1.medtimer.feature.ui.medicine.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.futsch1.medtimer.core.ui.component.TextInputDialog
import com.futsch1.medtimer.core.ui.R as CoreUiR

object AddMedicineTestTags {
    const val DIALOG = "add_medicine_dialog"
    const val NAME_FIELD = "add_medicine_name"
}

/**
 * Asks for the name of a new medicine.
 * [onConfirm] gets the trimmed name, which is never blank.
 */
@Composable
fun AddMedicineDialog(onConfirm: (String) -> Unit, onDismissRequest: () -> Unit) {
    TextInputDialog(
        title = stringResource(CoreUiR.string.add_medicine),
        label = stringResource(CoreUiR.string.medicine_name),
        onConfirm = { onConfirm(it.trim()) },
        onDismissRequest = onDismissRequest,
        modifier = Modifier.testTag(AddMedicineTestTags.DIALOG),
        fieldModifier = Modifier.testTag(AddMedicineTestTags.NAME_FIELD),
        isValid = { it.isNotBlank() },
    )
}
