package com.whistlecounter.app.data.models

/**
 * Represents a monitoring session with whistle tracking
 *
 * @property sessionId Unique identifier for the session
 * @property startTime Unix timestamp in milliseconds when session started
 * @property whistleEvents List of detected whistle events in this session
 * @property targetCount Target number of whistles for this session
 */
data class MonitoringSession(
    val sessionId: String,
    val startTime: Long,
    val whistleEvents: List<WhistleEvent>,
    val targetCount: Int
) {
    /**
     * Current count of detected whistles
     */
    val currentCount: Int
        get() = whistleEvents.size

    /**
     * Whether the target count has been reached
     */
    val isTargetReached: Boolean
        get() = currentCount >= targetCount
}
