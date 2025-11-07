package com.whistlecounter.app.data.models

/**
 * UI state for the whistle counter application
 *
 * @property currentCount Current number of detected whistles
 * @property targetCount Target number of whistles before notification
 * @property isMonitoring Whether monitoring is currently active
 * @property lastWhistleTimestamp Timestamp of the last detected whistle, null if none detected
 */
data class WhistleCounterState(
    val currentCount: Int = 0,
    val targetCount: Int = 3,
    val isMonitoring: Boolean = false,
    val lastWhistleTimestamp: Long? = null
)
