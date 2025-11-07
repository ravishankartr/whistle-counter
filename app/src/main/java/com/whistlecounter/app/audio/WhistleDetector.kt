package com.whistlecounter.app.audio

import com.whistlecounter.app.data.models.WhistleEvent
import org.jtransforms.fft.DoubleFFT_1D
import timber.log.Timber
import kotlin.math.sqrt

/**
 * Analyzes audio data to detect whistle patterns using frequency-based detection.
 * Uses FFT to identify whistle sounds in the 2-4 kHz frequency range.
 */
class WhistleDetector(
    private val config: DetectionConfig = DetectionConfig(),
    private val sampleRate: Int = 44100,
    private val onWhistleDetected: (WhistleEvent) -> Unit
) {
    
    private var lastDetectionTime: Long = 0
    private var isAboveThreshold = false
    
    /**
     * Analyzes an audio buffer to detect whistle sounds.
     * @param audioBuffer The audio data to analyze
     */
    fun processAudio(audioBuffer: ShortArray) {
        val currentTime = System.currentTimeMillis()
        
        // Check debounce period
        if (currentTime - lastDetectionTime < config.debouncePeriod) {
            return
        }
        
        // Perform FFT analysis
        val fftResult = performFFT(audioBuffer)
        
        // Calculate energy in whistle frequency band
        val whistleEnergy = calculateBandEnergy(fftResult, config.frequencyRangeLow, config.frequencyRangeHigh)
        
        // Calculate total energy for normalization
        val totalEnergy = calculateTotalEnergy(fftResult)
        
        // Normalize energy
        val normalizedEnergy = if (totalEnergy > 0) whistleEnergy / totalEnergy else 0.0
        
        // Find peak frequency in whistle band
        val peakFrequency = findPeakFrequency(fftResult, config.frequencyRangeLow, config.frequencyRangeHigh)
        
        // Implement hysteresis for threshold detection
        val detectionThreshold = if (isAboveThreshold) {
            config.energyThreshold.toDouble() * 0.8 // Lower threshold for staying in detection state
        } else {
            config.energyThreshold.toDouble() // Higher threshold for entering detection state
        }
        
        if (normalizedEnergy >= detectionThreshold) {
            if (!isAboveThreshold) {
                // Transition to above threshold state
                isAboveThreshold = true
                
                // Calculate confidence score
                val confidence = calculateConfidence(normalizedEnergy, peakFrequency)
                
                // Trigger whistle detection
                val whistleEvent = WhistleEvent(
                    timestamp = currentTime,
                    confidence = confidence.toFloat(),
                    frequencyPeak = peakFrequency.toFloat()
                )
                
                onWhistleDetected(whistleEvent)
                lastDetectionTime = currentTime
            }
        } else {
            isAboveThreshold = false
        }
    }
    
    /**
     * Performs FFT on the audio buffer and returns magnitude spectrum.
     */
    private fun performFFT(audioBuffer: ShortArray): DoubleArray {
        val fftSize = audioBuffer.size
        val fft = DoubleFFT_1D(fftSize.toLong())
        
        // Convert short array to double array and normalize
        val fftData = DoubleArray(fftSize * 2)
        for (i in audioBuffer.indices) {
            fftData[i * 2] = audioBuffer[i].toDouble() / Short.MAX_VALUE
            fftData[i * 2 + 1] = 0.0 // Imaginary part
        }
        
        // Perform FFT
        fft.complexForward(fftData)
        
        // Calculate magnitude spectrum
        val magnitudes = DoubleArray(fftSize / 2)
        for (i in magnitudes.indices) {
            val real = fftData[i * 2]
            val imag = fftData[i * 2 + 1]
            magnitudes[i] = sqrt(real * real + imag * imag)
        }
        
        return magnitudes
    }
    
    /**
     * Calculates energy in a specific frequency band.
     */
    private fun calculateBandEnergy(magnitudes: DoubleArray, lowFreq: Float, highFreq: Float): Double {
        val binSize = sampleRate.toDouble() / (magnitudes.size * 2)
        val lowBin = (lowFreq / binSize).toInt().coerceIn(0, magnitudes.size - 1)
        val highBin = (highFreq / binSize).toInt().coerceIn(0, magnitudes.size - 1)
        
        var energy = 0.0
        for (i in lowBin..highBin) {
            energy += magnitudes[i] * magnitudes[i]
        }
        
        return energy
    }
    
    /**
     * Calculates total energy across all frequencies.
     */
    private fun calculateTotalEnergy(magnitudes: DoubleArray): Double {
        var energy = 0.0
        for (magnitude in magnitudes) {
            energy += magnitude * magnitude
        }
        return energy
    }
    
    /**
     * Finds the peak frequency in the specified frequency band.
     */
    private fun findPeakFrequency(magnitudes: DoubleArray, lowFreq: Float, highFreq: Float): Double {
        val binSize = sampleRate.toDouble() / (magnitudes.size * 2)
        val lowBin = (lowFreq / binSize).toInt().coerceIn(0, magnitudes.size - 1)
        val highBin = (highFreq / binSize).toInt().coerceIn(0, magnitudes.size - 1)
        
        var maxMagnitude = 0.0
        var peakBin = lowBin
        
        for (i in lowBin..highBin) {
            if (magnitudes[i] > maxMagnitude) {
                maxMagnitude = magnitudes[i]
                peakBin = i
            }
        }
        
        return peakBin * binSize
    }
    
    /**
     * Calculates confidence score based on energy and frequency peak.
     */
    private fun calculateConfidence(normalizedEnergy: Double, peakFrequency: Double): Double {
        // Base confidence from energy level
        val energyConfidence = (normalizedEnergy / config.energyThreshold).coerceIn(0.0, 1.0)
        
        // Frequency confidence - higher for frequencies in the middle of the range
        val midFreq = (config.frequencyRangeLow + config.frequencyRangeHigh) / 2
        val freqRange = config.frequencyRangeHigh - config.frequencyRangeLow
        val freqDeviation = kotlin.math.abs(peakFrequency - midFreq) / (freqRange / 2)
        val frequencyConfidence = (1.0 - freqDeviation).coerceIn(0.0, 1.0)
        
        // Combine confidences (weighted average)
        return (energyConfidence * 0.7 + frequencyConfidence * 0.3).coerceIn(0.0, 1.0)
    }
    
    /**
     * Resets the detector state.
     */
    fun reset() {
        lastDetectionTime = 0
        isAboveThreshold = false
    }
}
