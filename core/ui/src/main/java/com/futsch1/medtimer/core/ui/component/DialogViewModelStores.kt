package com.futsch1.medtimer.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * One [ViewModelStore] per open dialog, keyed by an object that identifies the dialog.
 * The view models of a dialog survive a configuration change together with the host screen.
 * Clear the store of a dialog on dismiss, so a reopened dialog loads its data again.
 */
class DialogViewModelStores : ViewModel() {
    private val stores = mutableMapOf<Any, ViewModelStore>()

    fun storeFor(key: Any): ViewModelStore = stores.getOrPut(key) { ViewModelStore() }

    fun clear(key: Any) {
        stores.remove(key)?.clear()
    }

    override fun onCleared() {
        stores.values.forEach(ViewModelStore::clear)
        stores.clear()
    }
}

/** The [DialogViewModelStores] of the host screen. */
@Composable
fun dialogViewModelStores(): DialogViewModelStores =
    viewModel(checkNotNull(LocalViewModelStoreOwner.current) { "Dialogs need a ViewModelStoreOwner" })

/**
 * The view model owner of the dialog with [key].
 * It creates view models with the factory and the extras of the host screen, so Hilt view models work.
 */
@Composable
fun rememberDialogViewModelStoreOwner(key: Any): ViewModelStoreOwner {
    val host = checkNotNull(LocalViewModelStoreOwner.current) { "Dialogs need a ViewModelStoreOwner" }
    val stores = dialogViewModelStores()
    return remember(key, host) { DialogViewModelStoreOwner(stores.storeFor(key), host as HasDefaultViewModelProviderFactory) }
}

private class DialogViewModelStoreOwner(
    override val viewModelStore: ViewModelStore,
    host: HasDefaultViewModelProviderFactory,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory = host.defaultViewModelProviderFactory
    override val defaultViewModelCreationExtras = host.defaultViewModelCreationExtras
}
