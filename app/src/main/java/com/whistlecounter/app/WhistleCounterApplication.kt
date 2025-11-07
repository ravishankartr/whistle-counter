package com.whistlecounter.app

import android.app.Application
import com.whistlecounter.app.data.SessionRepository
import com.whistlecounter.app.data.SettingsRepository
import timber.log.Timber

class WhistleCounterApplication : Application() {
    
    // Singleton repositories
    lateinit var sessionRepository: SessionRepository
        private set
    
    lateinit var settingsRepository: SettingsRepository
        private set
    
    override fun onCreate() {
        super.onCreate()
        
        // Initialize Timber for logging
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        
        // Initialize repositories
        sessionRepository = SessionRepository(applicationContext)
        settingsRepository = SettingsRepository(applicationContext)
    }
}
