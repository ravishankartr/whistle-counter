package com.whistlecounter.app.audio

/**
 * Configuration parameters for whistle detection.
 * 
 * @property frequencyRangeLow Lower bound of whistle frequency range in Hz
 * @property frequencyRangeHigh Upper bound of whistle frequency range in Hz
 * @property energyThreshold Normalized energy threshold for detection (0.0 to 1.0)
 * @property minDuration Minimum duration of whistle sound in milliseconds
 * @property debouncePeriod Time period to prevent multiple detections in milliseconds
 */
data class DetectionConfig(
    val frequencyRangeLow: Float = 2000f,
    val frequencyRangeHigh: Float = 4000f,
    val energyThreshold: Float = 0.7f,
    val minDuration: Int = 500,
    val debouncePeriod: Int = 2000
)
