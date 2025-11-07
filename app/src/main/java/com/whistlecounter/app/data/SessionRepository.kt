package com.whistlecounter.app.data

import android.content.Context
import android.content.SharedPreferences
import com.whistlecounter.app.data.models.MonitoringSession
import com.whistlecounter.app.data.models.WhistleEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import java.util.UUID

/**
 * Repository for managing in-memory monitoring session state with persistence
 */
class SessionRepository(private val context: Context) {
    
    private val _sessionFlow = MutableStateFlow<MonitoringSession?>(null)
    val sessionFlow: StateFlow<MonitoringSession?> = _sessionFlow.asStateFlow()
    
    private val prefs: SharedPreferences = context.getSharedPreferences(
        "session_prefs", Context.MODE_PRIVATE
    )
    
    companion object {
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_START_TIME = "start_time"
        private const val KEY_TARGET_COUNT = "target_count"
        private const val KEY_WHISTLE_COUNT = "whistle_count"
        private const val KEY_SESSION_ACTIVE = "session_active"
    }
    
    init {
        // Attempt to restore session on initialization
        restoreSession()
    }
    
    /**
     * Get current session, if any
     */
    fun getCurrentSession(): MonitoringSession? = _sessionFlow.value
    
    /**
     * Get current whistle count
     */
    fun getCurrentCount(): Int = _sessionFlow.value?.currentCount ?: 0
    
    /**
     * Check if a session is currently active
     */
    fun isSessionActive(): Boolean = _sessionFlow.value != null
    
    /**
     * Start a new monitoring session
     * @param targetCount Target number of whistles for this session
     * @return The newly created session
     */
    fun startSession(targetCount: Int): MonitoringSession {
        val session = MonitoringSession(
            sessionId = UUID.randomUUID().toString(),
            startTime = System.currentTimeMillis(),
            whistleEvents = emptyList(),
            targetCount = targetCount
        )
        _sessionFlow.value = session
        persistSession(session)
        return session
    }
    
    /**
     * Persist session state to SharedPreferences
     */
    private fun persistSession(session: MonitoringSession?) {
        prefs.edit().apply {
            if (session != null) {
                putString(KEY_SESSION_ID, session.sessionId)
                putLong(KEY_START_TIME, session.startTime)
                putInt(KEY_TARGET_COUNT, session.targetCount)
                putInt(KEY_WHISTLE_COUNT, session.currentCount)
                putBoolean(KEY_SESSION_ACTIVE, true)
            } else {
                putBoolean(KEY_SESSION_ACTIVE, false)
            }
            apply()
        }
    }
    
    /**
     * Restore session state from SharedPreferences
     */
    private fun restoreSession() {
        try {
            val isActive = prefs.getBoolean(KEY_SESSION_ACTIVE, false)
            if (isActive) {
                val sessionId = prefs.getString(KEY_SESSION_ID, null)
                val startTime = prefs.getLong(KEY_START_TIME, 0L)
                val targetCount = prefs.getInt(KEY_TARGET_COUNT, 3)
                val whistleCount = prefs.getInt(KEY_WHISTLE_COUNT, 0)
                
                if (sessionId != null && startTime > 0) {
                    // Recreate whistle events (simplified - just count)
                    val events = (0 until whistleCount).map {
                        WhistleEvent(
                            timestamp = startTime + (it * 1000L),
                            confidence = 1.0f,
                            frequencyPeak = 3000f
                        )
                    }
                    
                    val session = MonitoringSession(
                        sessionId = sessionId,
                        startTime = startTime,
                        whistleEvents = events,
                        targetCount = targetCount
                    )
                    _sessionFlow.value = session
                    Timber.d("Session restored: count=$whistleCount, target=$targetCount")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to restore session")
        }
    }
    
    /**
     * Add a detected whistle event to the current session
     * @param whistleEvent The detected whistle event
     * @return Updated session, or null if no active session
     */
    fun addWhistleEvent(whistleEvent: WhistleEvent): MonitoringSession? {
        val currentSession = _sessionFlow.value ?: return null
        
        val updatedSession = currentSession.copy(
            whistleEvents = currentSession.whistleEvents + whistleEvent
        )
        _sessionFlow.value = updatedSession
        persistSession(updatedSession)
        return updatedSession
    }
    
    /**
     * Increment whistle count by creating a new whistle event
     * @param confidence Detection confidence score
     * @param frequencyPeak Peak frequency detected
     * @return Updated session, or null if no active session
     */
    fun incrementCount(confidence: Float = 1.0f, frequencyPeak: Float = 0f): MonitoringSession? {
        val whistleEvent = WhistleEvent(
            timestamp = System.currentTimeMillis(),
            confidence = confidence,
            frequencyPeak = frequencyPeak
        )
        return addWhistleEvent(whistleEvent)
    }
    
    /**
     * Reset the whistle count while keeping the session active
     * @return Updated session with cleared events, or null if no active session
     */
    fun resetCount(): MonitoringSession? {
        val currentSession = _sessionFlow.value ?: return null
        
        val resetSession = currentSession.copy(
            whistleEvents = emptyList()
        )
        _sessionFlow.value = resetSession
        persistSession(resetSession)
        return resetSession
    }
    
    /**
     * Stop the current monitoring session
     */
    fun stopSession() {
        _sessionFlow.value = null
        persistSession(null)
    }
    
    /**
     * Get all whistle events from the current session
     */
    fun getWhistleEvents(): List<WhistleEvent> {
        return _sessionFlow.value?.whistleEvents ?: emptyList()
    }
    
    /**
     * Get the timestamp of the last detected whistle
     */
    fun getLastWhistleTimestamp(): Long? {
        return _sessionFlow.value?.whistleEvents?.lastOrNull()?.timestamp
    }
    
    /**
     * Check if the target count has been reached
     */
    fun isTargetReached(): Boolean {
        return _sessionFlow.value?.isTargetReached ?: false
    }
}
