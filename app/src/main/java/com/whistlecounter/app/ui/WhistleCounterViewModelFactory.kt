package com.whistlecounter.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.whistlecounter.app.data.SessionRepository
import com.whistlecounter.app.data.SettingsRepository

/**
 * Factory for creating WhistleCounterViewModel with dependencies
 */
class WhistleCounterViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository
) : ViewModelProvider.Factory {
    
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WhistleCounterViewModel::class.java)) {
            return WhistleCounterViewModel(settingsRepository, sessionRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
