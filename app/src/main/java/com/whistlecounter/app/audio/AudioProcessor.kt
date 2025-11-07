package com.whistlecounter.app.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles audio capture and preprocessing from the device microphone.
 * Captures raw audio data and prepares it for whistle detection analysis.
 */
class AudioProcessor(
    private val onAudioData: (ShortArray) -> Unit,
    private val onError: (AudioError) -> Unit = {}
) {
    companion object {
        private const val SAMPLE_RATE = 44100 // Hz
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val BUFFER_SIZE = 4096 // samples
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val RETRY_DELAY_MS = 1000L
    }

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    private val isRecording = AtomicBoolean(false)
    private val minBufferSize: Int
    private var consecutiveErrors = 0

    init {
        minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        Timber.d("AudioProcessor initialized with minBufferSize: $minBufferSize")
    }

    /**
     * Represents different types of audio errors
     */
    sealed class AudioError(val message: String, val isRecoverable: Boolean) {
        class InitializationFailed(reason: String) : 
            AudioError("Failed to initialize audio recording: $reason", true)
        class MicrophoneInUse : 
            AudioError("Microphone is being used by another app. Please close other apps and try again.", true)
        class PermissionDenied : 
            AudioError("Microphone permission is required to detect whistles.", false)
        class ProcessingError(reason: String) : 
            AudioError("Audio processing error: $reason", true)
        class UnknownError(reason: String) : 
            AudioError("An unexpected error occurred: $reason", true)
    }

    /**
     * Starts audio capture from the microphone with retry mechanism.
     * @return true if started successfully, false otherwise
     */
    fun start(): Boolean {
        if (isRecording.get()) {
            Timber.w("AudioProcessor already running")
            return true
        }

        var attempt = 0
        var lastError: AudioError? = null

        while (attempt < MAX_RETRY_ATTEMPTS) {
            try {
                attempt++
                Timber.d("Starting AudioProcessor (attempt $attempt/$MAX_RETRY_ATTEMPTS)")

                // Use the larger of BUFFER_SIZE or minBufferSize
                val bufferSize = maxOf(BUFFER_SIZE * 2, minBufferSize)
                
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    bufferSize
                )

                val state = audioRecord?.state
                if (state != AudioRecord.STATE_INITIALIZED) {
                    val error = when {
                        state == AudioRecord.STATE_UNINITIALIZED -> {
                            AudioError.MicrophoneInUse()
                        }
                        else -> {
                            AudioError.InitializationFailed("AudioRecord state: $state")
                        }
                    }
                    lastError = error
                    Timber.e("AudioRecord initialization failed: ${error.message}")
                    cleanup()
                    
                    if (attempt < MAX_RETRY_ATTEMPTS) {
                        Thread.sleep(RETRY_DELAY_MS)
                        continue
                    } else {
                        onError(error)
                        return false
                    }
                }

                audioRecord?.startRecording()
                isRecording.set(true)
                consecutiveErrors = 0

                // Start background thread for continuous audio reading
                recordingThread = Thread({
                    processAudio()
                }, "AudioProcessorThread").apply {
                    priority = Thread.MAX_PRIORITY
                    start()
                }

                Timber.d("AudioProcessor started successfully")
                return true

            } catch (e: SecurityException) {
                Timber.e(e, "Security exception - microphone permission denied")
                lastError = AudioError.PermissionDenied()
                cleanup()
                onError(lastError)
                return false
            } catch (e: IllegalArgumentException) {
                Timber.e(e, "Invalid AudioRecord parameters")
                lastError = AudioError.InitializationFailed(e.message ?: "Invalid parameters")
                cleanup()
                if (attempt >= MAX_RETRY_ATTEMPTS) {
                    onError(lastError)
                    return false
                }
                Thread.sleep(RETRY_DELAY_MS)
            } catch (e: Exception) {
                Timber.e(e, "Failed to start AudioProcessor")
                lastError = AudioError.UnknownError(e.message ?: "Unknown error")
                cleanup()
                if (attempt >= MAX_RETRY_ATTEMPTS) {
                    onError(lastError)
                    return false
                }
                Thread.sleep(RETRY_DELAY_MS)
            }
        }

        lastError?.let { onError(it) }
        return false
    }

    /**
     * Continuously reads audio data from the microphone and passes it to the callback.
     */
    private fun processAudio() {
        val buffer = ShortArray(BUFFER_SIZE)
        
        while (isRecording.get()) {
            try {
                val readResult = audioRecord?.read(buffer, 0, BUFFER_SIZE) ?: -1
                
                when {
                    readResult > 0 -> {
                        // Successfully read audio data
                        consecutiveErrors = 0
                        onAudioData(buffer.copyOf(readResult))
                    }
                    readResult == AudioRecord.ERROR_INVALID_OPERATION -> {
                        Timber.e("AudioRecord invalid operation")
                        consecutiveErrors++
                        handleProcessingError("Invalid operation")
                        break
                    }
                    readResult == AudioRecord.ERROR_BAD_VALUE -> {
                        Timber.e("AudioRecord bad value")
                        consecutiveErrors++
                        handleProcessingError("Bad value")
                        break
                    }
                    readResult == AudioRecord.ERROR_DEAD_OBJECT -> {
                        Timber.e("AudioRecord dead object - attempting recovery")
                        consecutiveErrors++
                        handleProcessingError("Audio device disconnected")
                        break
                    }
                    else -> {
                        Timber.w("AudioRecord read returned: $readResult")
                        consecutiveErrors++
                        if (consecutiveErrors > 10) {
                            handleProcessingError("Too many consecutive errors")
                            break
                        }
                    }
                }
            } catch (e: IllegalStateException) {
                Timber.e(e, "IllegalStateException reading audio data")
                consecutiveErrors++
                handleProcessingError("Audio recording stopped unexpectedly")
                break
            } catch (e: Exception) {
                Timber.e(e, "Error reading audio data")
                consecutiveErrors++
                if (consecutiveErrors > 5) {
                    handleProcessingError(e.message ?: "Unknown error")
                    break
                }
            }
        }
        
        Timber.d("Audio processing loop ended")
    }

    /**
     * Handles processing errors and notifies the error callback
     */
    private fun handleProcessingError(reason: String) {
        Timber.e("Processing error: $reason (consecutive errors: $consecutiveErrors)")
        isRecording.set(false)
        onError(AudioError.ProcessingError(reason))
    }

    /**
     * Stops audio capture and releases resources.
     */
    fun stop() {
        if (!isRecording.get()) {
            Timber.w("AudioProcessor not running")
            return
        }

        Timber.d("Stopping AudioProcessor")
        isRecording.set(false)

        // Wait for recording thread to finish
        recordingThread?.let { thread ->
            try {
                thread.join(1000) // Wait up to 1 second
                if (thread.isAlive) {
                    Timber.w("Recording thread did not finish in time")
                }
            } catch (e: InterruptedException) {
                Timber.e(e, "Interrupted while waiting for recording thread")
                Thread.currentThread().interrupt()
            }
        }

        cleanup()
        Timber.d("AudioProcessor stopped")
    }

    /**
     * Releases AudioRecord resources.
     */
    private fun cleanup() {
        try {
            audioRecord?.apply {
                if (state == AudioRecord.STATE_INITIALIZED) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Timber.e(e, "Error during AudioRecord cleanup")
        } finally {
            audioRecord = null
            recordingThread = null
        }
    }
}
