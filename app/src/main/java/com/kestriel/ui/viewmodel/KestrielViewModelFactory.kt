package com.kestriel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.kestriel.data.AppContainer

/**
 * Thin factory so screens can obtain ViewModels that hold [AppContainer]
 * without a DI framework. Keeps pure machines (DownloadMachine, UrlSafety,
 * vault crypto) underneath the ViewModel layer.
 */
class KestrielViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(LibraryViewModel::class.java) ->
                LibraryViewModel(container) as T
            modelClass.isAssignableFrom(DownloadsViewModel::class.java) ->
                DownloadsViewModel(container) as T
            modelClass.isAssignableFrom(VaultViewModel::class.java) ->
                VaultViewModel(container) as T
            modelClass.isAssignableFrom(BrowserViewModel::class.java) ->
                BrowserViewModel(container) as T
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
