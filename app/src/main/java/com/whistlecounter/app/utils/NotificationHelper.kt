package com.whistlecounter.app.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.whistlecounter.app.R
import com.whistlecounter.app.service.WhistleDetectionService
import com.whistlecounter.app.ui.MainActivity
import timber.log.Timber

/**
 * Helper class for managing app notifications.
 * Handles both foreground service notifications and target reached alerts.
 */
class NotificationHelper(private val context: Context) {
    
    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    
    private var mediaPlayer: MediaPlayer? = null
    
    init {
        Timber.d("NotificationHelper initialized")
        createNotificationChannels()
    }
    
    companion object {
        const val CHANNEL_ID_FOREGROUND = "whistle_counter_foreground"
        const val CHANNEL_ID_ALERTS = "whistle_counter_alerts"
        const val NOTIFICATION_ID_FOREGROUND = 1
        const val NOTIFICATION_ID_ALERT = 2
        private const val MIN_SOUND_DURATION_MS = 3000L
    }
    
    /**
     * Creates notification channels for foreground service and alerts.
     * Configures high priority channel for alerts to be audible even in silent mode.
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Foreground service channel - low priority for persistent notification
            val foregroundChannel = NotificationChannel(
                CHANNEL_ID_FOREGROUND,
                context.getString(R.string.notification_channel_foreground_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_foreground_description)
                setShowBadge(false)
                enableVibration(false)
            }
            
            // Alert channel for target reached notifications - high priority
            // Configured to be audible even in silent mode
            val soundUri = try {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
            } catch (e: Exception) {
                android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
            }
            
            val alertChannel = NotificationChannel(
                CHANNEL_ID_ALERTS,
                context.getString(R.string.notification_channel_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_alerts_description)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
                setShowBadge(true)
                
                // Configure audio attributes to ensure sound plays even in silent mode
                setSound(
                    soundUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                
                // Bypass Do Not Disturb mode for critical alerts
                setBypassDnd(true)
            }
            
            notificationManager.createNotificationChannel(foregroundChannel)
            notificationManager.createNotificationChannel(alertChannel)
            
            Timber.d("Notification channels created")
        }
    }
    
    /**
     * Builds the persistent foreground service notification with current count.
     * Includes Stop and Reset action buttons.
     * 
     * @param currentCount Current number of detected whistles
     * @param targetCount Target number of whistles
     * @return Notification object for foreground service
     */
    fun buildForegroundNotification(currentCount: Int, targetCount: Int): Notification {
        // Intent to open MainActivity when notification is tapped
        val contentIntent = Intent(context, MainActivity::class.java).let { intent ->
            PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        
        // Stop action - stops the monitoring service
        val stopIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Reset action - resets the whistle count
        val resetIntent = Intent(context, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_RESET
        }
        val resetPendingIntent = PendingIntent.getService(
            context,
            1,
            resetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(context, CHANNEL_ID_FOREGROUND)
            .setContentTitle(context.getString(R.string.notification_foreground_title))
            .setContentText(context.getString(R.string.notification_foreground_text, currentCount, targetCount))
            .setSmallIcon(R.drawable.ic_notification_monitoring)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(0, context.getString(R.string.stop_monitoring), stopPendingIntent)
            .addAction(0, context.getString(R.string.reset_count), resetPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }
    
    /**
     * Builds and shows the target reached notification with custom sound.
     * Configured as high priority with full-screen intent for locked screens.
     * Sound plays for at least 3 seconds using MediaPlayer.
     * 
     * @param currentCount The count that was reached
     */
    fun showTargetReachedNotification(currentCount: Int) {
        // Intent to open MainActivity when notification is tapped
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Full screen intent for locked screen notifications
        val fullScreenIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            1,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Get notification sound URI
        val soundUri = getNotificationSoundUri()
        
        // Build high-priority notification with sound and vibration
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setContentTitle(context.getString(R.string.notification_target_reached_title))
            .setContentText(context.getString(R.string.notification_target_reached_text, currentCount))
            .setSmallIcon(R.drawable.ic_notification_whistle)
            .setContentIntent(contentPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 500, 200, 500, 200, 500))
            .setSound(soundUri)
            .build()
        
        notificationManager.notify(NOTIFICATION_ID_ALERT, notification)
        Timber.d("Target reached notification shown for count: $currentCount")
        
        // Play sound using MediaPlayer to ensure it plays for at least 3 seconds
        playNotificationSound(soundUri)
    }
    
    /**
     * Gets the notification sound URI.
     * Uses default alarm sound for maximum audibility.
     */
    private fun getNotificationSoundUri(): Uri {
        return try {
            // Try to get default alarm sound (loudest option)
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
        } catch (e: Exception) {
            Timber.e(e, "Error getting notification sound URI")
            android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
        }
    }
    
    /**
     * Plays the notification sound using MediaPlayer to ensure minimum duration.
     * Configured to play even when device is in silent mode by using ALARM stream.
     */
    private fun playNotificationSound(soundUri: Uri) {
        try {
            // Release any existing media player
            mediaPlayer?.release()
            
            // Create new MediaPlayer with alarm stream type (plays even in silent mode)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                
                setDataSource(context, soundUri)
                isLooping = false
                
                setOnPreparedListener { mp ->
                    val duration = mp.duration
                    Timber.d("Notification sound duration: ${duration}ms")
                    
                    // If sound is shorter than 3 seconds, loop it
                    if (duration < MIN_SOUND_DURATION_MS) {
                        mp.isLooping = true
                        Timber.d("Sound is shorter than 3 seconds, enabling looping")
                    }
                    
                    mp.start()
                    
                    // Stop after minimum duration
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        try {
                            if (mp.isPlaying) {
                                mp.stop()
                            }
                            mp.release()
                            Timber.d("Notification sound playback completed")
                        } catch (e: Exception) {
                            Timber.e(e, "Error stopping notification sound")
                        }
                    }, MIN_SOUND_DURATION_MS)
                }
                
                setOnErrorListener { mp, what, extra ->
                    Timber.e("MediaPlayer error: what=$what, extra=$extra")
                    mp.release()
                    true
                }
                
                setOnCompletionListener { mp ->
                    if (!mp.isLooping) {
                        mp.release()
                        Timber.d("Notification sound completed naturally")
                    }
                }
                
                prepareAsync()
            }
            
            Timber.d("Started playing notification sound")
        } catch (e: Exception) {
            Timber.e(e, "Error playing notification sound")
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }
    
    /**
     * Stops any currently playing notification sound.
     */
    fun stopNotificationSound() {
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.stop()
                }
                mp.release()
                mediaPlayer = null
                Timber.d("Notification sound stopped")
            }
        } catch (e: Exception) {
            Timber.e(e, "Error stopping notification sound")
        }
    }
    
    /**
     * Updates the foreground notification with new count.
     * 
     * @param currentCount Updated whistle count
     * @param targetCount Target whistle count
     */
    fun updateForegroundNotification(currentCount: Int, targetCount: Int) {
        val notification = buildForegroundNotification(currentCount, targetCount)
        notificationManager.notify(NOTIFICATION_ID_FOREGROUND, notification)
        Timber.d("Foreground notification updated: $currentCount / $targetCount")
    }
}
