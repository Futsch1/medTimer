package com.futsch1.medtimer.feature.ui.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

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

/**
 * One [ViewModelStore] per open dialog.
 * The ViewModel of a dialog survives a configuration change together with the fragment.
 * [EventDialogHost] clears the store on dismiss, so a reopened event loads its data again.
 */
class EventDialogViewModelStores : ViewModel() {
    private val stores = mutableMapOf<EventDialog, ViewModelStore>()

    fun storeFor(dialog: EventDialog): ViewModelStore = stores.getOrPut(dialog) { ViewModelStore() }

    fun clear(dialog: EventDialog) {
        stores.remove(dialog)?.clear()
    }

    override fun onCleared() {
        stores.values.forEach(ViewModelStore::clear)
        stores.clear()
    }
}

/**
 * A [ViewModelStoreOwner] with the store of one dialog.
 * It creates view models with the factory and extras of [host].
 */
private class EventDialogViewModelStoreOwner(
    override val viewModelStore: ViewModelStore,
    host: HasDefaultViewModelProviderFactory,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory = host.defaultViewModelProviderFactory
    override val defaultViewModelCreationExtras = host.defaultViewModelCreationExtras
}

/**
 * The view model owner of [dialog].
 * The [EventDialogViewModelStores] of the host holds the store.
 */
@Composable
internal fun rememberEventDialogViewModelStoreOwner(dialog: EventDialog): ViewModelStoreOwner {
    val host =
        checkNotNull(LocalViewModelStoreOwner.current) { "Event dialogs need a ViewModelStoreOwner" }
    val stores: EventDialogViewModelStores = viewModel(host)
    return remember(dialog, host) {
        EventDialogViewModelStoreOwner(
            stores.storeFor(dialog),
            host as HasDefaultViewModelProviderFactory
        )
    }
}

@Composable
fun EventDialogHost(
    dialog: EventDialog?,
    onClose: () -> Unit,
) {
    val stores: EventDialogViewModelStores = viewModel()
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
