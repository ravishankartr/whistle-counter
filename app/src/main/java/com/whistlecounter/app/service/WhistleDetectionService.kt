package com.whistlecounter.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import com.whistlecounter.app.audio.AudioProcessor
import com.whistlecounter.app.audio.DetectionConfig
import com.whistlecounter.app.audio.WhistleDetector
import com.whistlecounter.app.data.SessionRepository
import com.whistlecounter.app.data.SettingsRepository
import com.whistlecounter.app.data.models.WhistleEvent
import com.whistlecounter.app.utils.NotificationHelper
import timber.log.Timber

/**
 * Foreground service that continuously monitors audio input for whistle sounds.
 * Runs in the background and provides notifications when target count is reached.
 */
class WhistleDetectionService : Service() {
    
    private lateinit var sessionRepository: SessionRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var notificationHelper: NotificationHelper
    private lateinit var audioManager: AudioManager
    
    private var audioProcessor: AudioProcessor? = null
    private var whistleDetector: WhistleDetector? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    
    private var restartAttempts = 0
    private val maxRestartAttempts = 3
    
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var isPausedByFocusLoss = false
    
    companion object {
        const val ACTION_STOP = "com.whistlecounter.app.ACTION_STOP"
        const val ACTION_RESET = "com.whistlecounter.app.ACTION_RESET"
        private const val RESTART_DELAY_MS = 2000L
    }
    
    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        handleAudioFocusChange(focusChange)
    }
    
    override fun onCreate() {
        super.onCreate()
        
        // Get singleton repositories from application
        val app = application as com.whistlecounter.app.WhistleCounterApplication
        sessionRepository = app.sessionRepository
        settingsRepository = app.settingsRepository
        
        // Initialize notification helper
        notificationHelper = NotificationHelper(this)
        
        // Initialize audio manager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESET -> {
                sessionRepository.resetCount()
                updateForegroundNotification()
                return START_STICKY
            }
            else -> {
                // Start foreground service with notification
                val settings = settingsRepository.getSettings()
                val notification = notificationHelper.buildForegroundNotification(0, settings.targetCount)
                startForeground(NotificationHelper.NOTIFICATION_ID_FOREGROUND, notification)
                
                // Start new monitoring session
                sessionRepository.startSession(settings.targetCount)
                
                // Request audio focus before starting
                if (requestAudioFocus()) {
                    // Initialize and start audio processing
                    startAudioProcessing()
                } else {
                    Timber.w("Failed to obtain audio focus")
                    showErrorToUser("Cannot start monitoring: audio focus unavailable")
                    stopSelf()
                }
                
                return START_STICKY
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Timber.d("WhistleDetectionService destroyed")
        
        // Cancel any pending restart attempts
        mainHandler.removeCallbacksAndMessages(null)
        
        // Clean up audio resources with timeout
        val cleanupStartTime = System.currentTimeMillis()
        cleanupAudioResources()
        val cleanupDuration = System.currentTimeMillis() - cleanupStartTime
        Timber.d("Cleanup completed in ${cleanupDuration}ms")
        
        // Release audio focus
        abandonAudioFocus()
        
        // Stop session
        sessionRepository.stopSession()
        
        // Ensure cleanup completes within 2 seconds
        if (cleanupDuration > 2000) {
            Timber.w("Cleanup took longer than 2 seconds: ${cleanupDuration}ms")
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Timber.d("Task removed - app killed by user")
        
        // Preserve session state before stopping
        // Session state is already in repository, so it will be available on restart
        
        // Stop the service gracefully
        stopSelf()
    }
    
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
    
    /**
     * Updates the foreground notification with current count
     */
    private fun updateForegroundNotification() {
        val currentCount = sessionRepository.getCurrentCount()
        val targetCount = settingsRepository.getSettings().targetCount
        notificationHelper.updateForegroundNotification(currentCount, targetCount)
    }
    
    /**
     * Starts audio processing and whistle detection
     */
    private fun startAudioProcessing() {
        try {
            // Get detection sensitivity from settings
            val settings = settingsRepository.getSettings()
            val detectionConfig = DetectionConfig(
                energyThreshold = settings.detectionSensitivity
            )
            
            // Initialize whistle detector with callback
            whistleDetector = WhistleDetector(
                config = detectionConfig,
                onWhistleDetected = { whistleEvent ->
                    handleWhistleDetected(whistleEvent)
                }
            )
            
            // Initialize audio processor with error handling callback
            audioProcessor = AudioProcessor(
                onAudioData = { audioData: ShortArray ->
                    whistleDetector?.processAudio(audioData)
                },
                onError = { error: AudioProcessor.AudioError ->
                    handleAudioError(error)
                }
            )
            
            // Start audio capture
            val started = audioProcessor?.start() ?: false
            
            if (started) {
                Timber.d("Audio processing started successfully")
                restartAttempts = 0
            } else {
                Timber.e("Failed to start audio processing")
                // Error already handled by onError callback
            }
        } catch (e: Exception) {
            Timber.e(e, "Exception starting audio processing")
            showErrorToUser("Failed to start audio monitoring: ${e.message}")
            stopSelf()
        }
    }

    /**
     * Handles audio processing errors with retry logic
     */
    private fun handleAudioError(error: AudioProcessor.AudioError) {
        Timber.e("Audio error: ${error.message}, recoverable: ${error.isRecoverable}")
        
        mainHandler.post {
            showErrorToUser(error.message)
        }
        
        if (error.isRecoverable && restartAttempts < maxRestartAttempts) {
            restartAttempts++
            Timber.d("Attempting to restart audio processing (attempt $restartAttempts/$maxRestartAttempts)")
            
            // Clean up current resources
            cleanupAudioResources()
            
            // Schedule restart after delay
            mainHandler.postDelayed({
                if (sessionRepository.sessionFlow.value != null) {
                    Timber.d("Restarting audio processing...")
                    startAudioProcessing()
                }
            }, RESTART_DELAY_MS)
        } else {
            Timber.e("Cannot recover from audio error or max restart attempts reached")
            mainHandler.post {
                showErrorToUser("Audio monitoring stopped due to errors. Please restart the app.")
            }
            stopSelf()
        }
    }

    /**
     * Shows an error message to the user
     */
    private fun showErrorToUser(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
    
    /**
     * Handles a detected whistle event
     */
    private fun handleWhistleDetected(whistleEvent: WhistleEvent) {
        Timber.d("Whistle detected in service: $whistleEvent")
        
        // Update session repository
        val updatedSession = sessionRepository.addWhistleEvent(whistleEvent)
        
        if (updatedSession != null) {
            // Update foreground notification with new count
            updateForegroundNotification()
            
            Timber.d("Whistle count updated: ${updatedSession.currentCount} / ${updatedSession.targetCount}")
            
            // Check if target count is reached
            if (updatedSession.isTargetReached) {
                handleTargetReached()
            }
        }
    }
    
    /**
     * Handles when target whistle count is reached
     */
    private fun handleTargetReached() {
        Timber.d("Target count reached!")
        
        // Trigger high-priority notification
        showTargetReachedNotification()
        
        // Check if auto-stop is enabled
        val settings = settingsRepository.getSettings()
        if (settings.autoStopAfterTarget) {
            Timber.d("Auto-stop enabled, stopping service")
            stopSelf()
        }
    }
    
    /**
     * Shows a high-priority notification when target is reached
     */
    private fun showTargetReachedNotification() {
        val currentCount = sessionRepository.getCurrentCount()
        notificationHelper.showTargetReachedNotification(currentCount)
    }
    
    /**
     * Cleans up audio processing resources with timeout protection
     */
    private fun cleanupAudioResources() {
        try {
            Timber.d("Starting audio resource cleanup")
            
            // Stop audio processor with timeout
            val cleanupThread = Thread {
                try {
                    audioProcessor?.stop()
                } catch (e: Exception) {
                    Timber.e(e, "Error stopping audio processor")
                }
            }
            
            cleanupThread.start()
            cleanupThread.join(1500) // Wait max 1.5 seconds
            
            if (cleanupThread.isAlive) {
                Timber.w("Audio processor cleanup timed out, interrupting")
                cleanupThread.interrupt()
            }
            
            audioProcessor = null
            whistleDetector = null
            Timber.d("Audio resources cleaned up successfully")
        } catch (e: Exception) {
            Timber.e(e, "Error cleaning up audio resources")
            // Force cleanup even on error
            audioProcessor = null
            whistleDetector = null
        }
    }

    /**
     * Requests audio focus for recording
     * @return true if audio focus was granted
     */
    private fun requestAudioFocus(): Boolean {
        return try {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(audioAttributes)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                    .build()
                
                audioManager.requestAudioFocus(audioFocusRequest!!)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            
            hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (hasAudioFocus) {
                Timber.d("Audio focus granted")
            } else {
                Timber.w("Audio focus denied")
            }
            hasAudioFocus
        } catch (e: Exception) {
            Timber.e(e, "Error requesting audio focus")
            false
        }
    }

    /**
     * Abandons audio focus
     */
    private fun abandonAudioFocus() {
        try {
            if (hasAudioFocus) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    audioFocusRequest?.let {
                        audioManager.abandonAudioFocusRequest(it)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.abandonAudioFocus(audioFocusChangeListener)
                }
                hasAudioFocus = false
                Timber.d("Audio focus abandoned")
            }
        } catch (e: Exception) {
            Timber.e(e, "Error abandoning audio focus")
        }
    }

    /**
     * Handles audio focus changes
     */
    private fun handleAudioFocusChange(focusChange: Int) {
        Timber.d("Audio focus changed: $focusChange")
        
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                // Regained audio focus
                Timber.d("Audio focus gained")
                if (isPausedByFocusLoss && sessionRepository.isSessionActive()) {
                    Timber.d("Resuming monitoring after regaining audio focus")
                    isPausedByFocusLoss = false
                    startAudioProcessing()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Permanently lost audio focus
                Timber.d("Audio focus lost permanently")
                isPausedByFocusLoss = false
                pauseMonitoring()
                showErrorToUser("Monitoring paused: another app is using audio")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Temporarily lost audio focus (e.g., phone call)
                Timber.d("Audio focus lost temporarily")
                isPausedByFocusLoss = true
                pauseMonitoring()
                showErrorToUser("Monitoring paused: phone call or other audio event")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Can continue at lower volume, but for recording we should pause
                Timber.d("Audio focus lost (can duck)")
                isPausedByFocusLoss = true
                pauseMonitoring()
            }
        }
    }

    /**
     * Pauses monitoring by stopping audio processing
     */
    private fun pauseMonitoring() {
        Timber.d("Pausing monitoring")
        cleanupAudioResources()
    }
}
