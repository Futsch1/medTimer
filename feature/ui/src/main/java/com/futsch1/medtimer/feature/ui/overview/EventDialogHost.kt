package com.futsch1.medtimer.feature.ui.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.futsch1.medtimer.core.ui.component.dialogViewModelStores

/** An event dialog that can be open on the Overview. */
sealed interface EventDialog {
    data class MedicineDetails(val reminderId: Int) : EventDialog
}

private val EventDialogSaver = Saver<MutableState<EventDialog?>, List<Int>>(
    save = { state ->
        when (val dialog = state.value) {
            is EventDialog.MedicineDetails -> listOf(MEDICINE_DETAILS, dialog.reminderId)
            null -> emptyList()
        }
    },
    restore = { saved ->
        mutableStateOf(
            when (saved.firstOrNull()) {
                MEDICINE_DETAILS -> EventDialog.MedicineDetails(saved[1])
                else -> null
            }
        )
    },
)

private const val MEDICINE_DETAILS = 0

@Composable
fun rememberEventDialogState(): MutableState<EventDialog?> =
    rememberSaveable(saver = EventDialogSaver) { mutableStateOf(null) }

/** Shows [dialog] and clears the view models of a dialog when it closes. */
@Composable
fun EventDialogHost(
    dialog: EventDialog?,
    onClose: () -> Unit,
) {
    val stores = dialogViewModelStores()
    val close: (EventDialog) -> Unit = {
        stores.clear(it)
        onClose()
    }
    when (dialog) {
        is EventDialog.MedicineDetails -> MedicineDetailsDialog(
            reminderId = dialog.reminderId,
            onDismissRequest = { close(dialog) })

        null -> Unit
    }
}
