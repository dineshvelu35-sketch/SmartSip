package com.smartsip.dailygk.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.smartsip.dailygk.AppContainer

/**
 * Minimal manual-DI ViewModel factory (no Hilt). Each ViewModel that needs repositories declares
 * a constructor taking [AppContainer]; this factory just forwards it.
 */
class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        return modelClass.getConstructor(AppContainer::class.java).newInstance(container)
    }
}
