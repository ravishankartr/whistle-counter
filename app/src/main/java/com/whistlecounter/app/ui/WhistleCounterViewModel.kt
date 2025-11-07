package com.whistlecounter.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.whistlecounter.app.data.SessionRepository
import com.whistlecounter.app.data.SettingsRepository
import com.whistlecounter.app.data.models.WhistleCounterState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * ViewModel for the Whistle Counter UI.
 * Manages UI state and coordinates between repositories and the service.
 */
class WhistleCounterViewModel(
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {
    
    private val _state = MutableStateFlow(
        WhistleCounterState(
            targetCount = settingsRepository.getSettings().targetCount
        )
    )
    val state: StateFlow<WhistleCounterState> = _state.asStateFlow()
    
    init {
        Timber.d("WhistleCounterViewModel initialized")
        
        // Observe settings changes
        settingsRepository.settingsFlow
            .onEach { settings ->
                Timber.d("Settings updated: targetCount=${settings.targetCount}")
                _state.value = _state.value.copy(targetCount = settings.targetCount)
            }
            .launchIn(viewModelScope)
        
        // Observe session changes
        sessionRepository.sessionFlow
            .onEach { session ->
                if (session != null) {
                    Timber.d("Session updated: count=${session.currentCount}, isActive=true")
                    _state.value = _state.value.copy(
                        currentCount = session.currentCount,
                        isMonitoring = true,
                        lastWhistleTimestamp = session.whistleEvents.lastOrNull()?.timestamp
                    )
                } else {
                    Timber.d("Session ended")
                    _state.value = _state.value.copy(
                        isMonitoring = false
                    )
                }
            }
            .launchIn(viewModelScope)
    }
    
    /**
     * Starts whistle monitoring.
     * This should be called after the service is started.
     */
    fun startMonitoring() {
        viewModelScope.launch {
            Timber.d("Starting monitoring")
            val targetCount = settingsRepository.getSettings().targetCount
            sessionRepository.startSession(targetCount)
            _state.value = _state.value.copy(
                isMonitoring = true,
                currentCount = 0,
                lastWhistleTimestamp = null
            )
        }
    }
    
    /**
     * Stops whistle monitoring.
     * This should be called after the service is stopped.
     */
    fun stopMonitoring() {
        viewModelScope.launch {
            Timber.d("Stopping monitoring")
            sessionRepository.stopSession()
            _state.value = _state.value.copy(isMonitoring = false)
        }
    }
    
    /**
     * Resets the whistle count to zero.
     */
    fun resetCount() {
        viewModelScope.launch {
            Timber.d("Resetting count")
            sessionRepository.resetCount()
            _state.value = _state.value.copy(
                currentCount = 0,
                lastWhistleTimestamp = null
            )
        }
    }
    
    /**
     * Updates the target whistle count.
     */
    fun updateTargetCount(count: Int) {
        viewModelScope.launch {
            Timber.d("Updating target count to $count")
            val success = settingsRepository.setTargetCount(count)
            if (success) {
                _state.value = _state.value.copy(targetCount = count)
            } else {
                Timber.w("Failed to update target count: invalid value $count")
            }
        }
    }
}
