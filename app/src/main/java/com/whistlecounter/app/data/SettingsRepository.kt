package com.whistlecounter.app.data

import android.content.Context
import android.content.SharedPreferences
import com.whistlecounter.app.data.models.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repository for managing user settings with persistence
 */
class SettingsRepository(context: Context) {
    
    private val sharedPreferences: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    
    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<UserSettings> = _settingsFlow.asStateFlow()
    
    /**
     * Get current settings
     */
    fun getSettings(): UserSettings = _settingsFlow.value
    
    /**
     * Update target count with validation (1-20 range)
     * @param count Target whistle count
     * @return true if update was successful, false if validation failed
     */
    fun setTargetCount(count: Int): Boolean {
        if (count !in TARGET_COUNT_MIN..TARGET_COUNT_MAX) {
            return false
        }
        
        sharedPreferences.edit()
            .putInt(KEY_TARGET_COUNT, count)
            .apply()
        
        _settingsFlow.value = _settingsFlow.value.copy(targetCount = count)
        return true
    }
    
    /**
     * Update auto-stop setting
     * @param autoStop Whether to automatically stop after reaching target
     */
    fun setAutoStopAfterTarget(autoStop: Boolean) {
        sharedPreferences.edit()
            .putBoolean(KEY_AUTO_STOP, autoStop)
            .apply()
        
        _settingsFlow.value = _settingsFlow.value.copy(autoStopAfterTarget = autoStop)
    }
    
    /**
     * Update detection sensitivity
     * @param sensitivity Detection sensitivity threshold (0.0 to 1.0)
     * @return true if update was successful, false if validation failed
     */
    fun setDetectionSensitivity(sensitivity: Float): Boolean {
        if (sensitivity !in 0.0f..1.0f) {
            return false
        }
        
        sharedPreferences.edit()
            .putFloat(KEY_DETECTION_SENSITIVITY, sensitivity)
            .apply()
        
        _settingsFlow.value = _settingsFlow.value.copy(detectionSensitivity = sensitivity)
        return true
    }
    
    /**
     * Update all settings at once
     * @param settings New settings to save
     * @return true if all validations passed, false otherwise
     */
    fun updateSettings(settings: UserSettings): Boolean {
        // Validate all fields
        if (settings.targetCount !in TARGET_COUNT_MIN..TARGET_COUNT_MAX) {
            return false
        }
        if (settings.detectionSensitivity !in 0.0f..1.0f) {
            return false
        }
        
        sharedPreferences.edit()
            .putInt(KEY_TARGET_COUNT, settings.targetCount)
            .putBoolean(KEY_AUTO_STOP, settings.autoStopAfterTarget)
            .putFloat(KEY_DETECTION_SENSITIVITY, settings.detectionSensitivity)
            .apply()
        
        _settingsFlow.value = settings
        return true
    }
    
    /**
     * Load settings from SharedPreferences
     */
    private fun loadSettings(): UserSettings {
        return UserSettings(
            targetCount = sharedPreferences.getInt(KEY_TARGET_COUNT, DEFAULT_TARGET_COUNT),
            autoStopAfterTarget = sharedPreferences.getBoolean(KEY_AUTO_STOP, DEFAULT_AUTO_STOP),
            detectionSensitivity = sharedPreferences.getFloat(
                KEY_DETECTION_SENSITIVITY,
                DEFAULT_DETECTION_SENSITIVITY
            )
        )
    }
    
    companion object {
        private const val PREFS_NAME = "whistle_counter_prefs"
        private const val KEY_TARGET_COUNT = "target_count"
        private const val KEY_AUTO_STOP = "auto_stop_after_target"
        private const val KEY_DETECTION_SENSITIVITY = "detection_sensitivity"
        
        private const val DEFAULT_TARGET_COUNT = 3
        private const val DEFAULT_AUTO_STOP = true
        private const val DEFAULT_DETECTION_SENSITIVITY = 0.7f
        
        const val TARGET_COUNT_MIN = 1
        const val TARGET_COUNT_MAX = 20
    }
}
