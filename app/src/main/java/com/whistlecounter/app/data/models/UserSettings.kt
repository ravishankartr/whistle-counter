package com.whistlecounter.app.data.models

/**
 * User configuration settings for the whistle counter
 *
 * @property targetCount Number of whistles before notification (1-20)
 * @property autoStopAfterTarget Whether to automatically stop monitoring after reaching target
 * @property detectionSensitivity Sensitivity threshold for whistle detection (0.0 to 1.0)
 */
data class UserSettings(
    val targetCount: Int = 3,
    val autoStopAfterTarget: Boolean = true,
    val detectionSensitivity: Float = 0.7f
)
