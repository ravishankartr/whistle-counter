package com.whistlecounter.app.data.models

/**
 * Represents a detected whistle event with metadata
 *
 * @property timestamp Unix timestamp in milliseconds when the whistle was detected
 * @property confidence Detection confidence score (0.0 to 1.0)
 * @property frequencyPeak Peak frequency detected in Hz
 */
data class WhistleEvent(
    val timestamp: Long,
    val confidence: Float,
    val frequencyPeak: Float
)
