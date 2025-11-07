package com.whistlecounter.app.ui

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.whistlecounter.app.R
import com.whistlecounter.app.WhistleCounterApplication
import com.whistlecounter.app.data.SessionRepository
import com.whistlecounter.app.data.SettingsRepository
import com.whistlecounter.app.databinding.ActivityMainBinding
import com.whistlecounter.app.service.WhistleDetectionService
import com.whistlecounter.app.utils.PermissionHelper
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Main activity for the Whistle Counter app.
 * Provides UI for starting/stopping monitoring, displaying count, and configuring settings.
 */
class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    
    private val viewModel: WhistleCounterViewModel by viewModels {
        val app = application as WhistleCounterApplication
        WhistleCounterViewModelFactory(
            app.settingsRepository,
            app.sessionRepository
        )
    }
    
    private var lastWhistleTimestamp: Long? = null
    private var lastDisplayedCount: Int = 0
    
    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }
    
    // Permission launcher for requesting multiple permissions
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        handlePermissionResults(permissions)
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupNumberPicker()
        setupButtons()
        observeState()
        
        // Check permissions on app launch
        checkAndRequestPermissions()
    }
    
    override fun onResume() {
        super.onResume()
        // Update button state when returning from settings
        updateStartButtonState()
    }
    
    /**
     * Sets up the NumberPicker for target count configuration
     */
    private fun setupNumberPicker() {
        binding.numberPicker.apply {
            minValue = SettingsRepository.TARGET_COUNT_MIN
            maxValue = SettingsRepository.TARGET_COUNT_MAX
            value = viewModel.state.value.targetCount
            wrapSelectorWheel = false
            
            setOnValueChangedListener { _, _, newVal ->
                viewModel.updateTargetCount(newVal)
                updateTargetDisplay(newVal)
            }
        }
        
        // Initialize target display
        updateTargetDisplay(viewModel.state.value.targetCount)
    }
    
    /**
     * Updates the target count display
     */
    private fun updateTargetDisplay(targetCount: Int) {
        binding.tvTargetDisplay.text = getString(R.string.target_of, targetCount)
    }
    
    /**
     * Sets up button click listeners
     */
    private fun setupButtons() {
        binding.btnStart.setOnClickListener {
            startMonitoring()
        }
        
        binding.btnStop.setOnClickListener {
            stopMonitoring()
        }
        
        binding.btnReset.setOnClickListener {
            resetCount()
        }
    }
    
    /**
     * Observes ViewModel state and updates UI accordingly
     */
    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    updateUI(state)
                }
            }
        }
    }
    
    /**
     * Updates UI based on current state
     */
    private fun updateUI(state: com.whistlecounter.app.data.models.WhistleCounterState) {
        // Update count display with animation if count changed
        if (state.currentCount != lastDisplayedCount) {
            animateCountUpdate(state.currentCount)
            lastDisplayedCount = state.currentCount
        }
        
        // Update monitoring status
        if (state.isMonitoring) {
            binding.tvMonitoringStatus.text = getString(R.string.monitoring_active)
            binding.statusIndicator.setBackgroundResource(R.drawable.bg_status_active)
        } else {
            binding.tvMonitoringStatus.text = getString(R.string.monitoring_inactive)
            binding.statusIndicator.setBackgroundResource(R.drawable.bg_status_inactive)
        }
        
        // Update button visibility
        binding.btnStart.visibility = if (state.isMonitoring) View.GONE else View.VISIBLE
        binding.btnStop.visibility = if (state.isMonitoring) View.VISIBLE else View.GONE
        binding.btnReset.visibility = if (state.isMonitoring) View.VISIBLE else View.GONE
        
        // Disable number picker during monitoring
        binding.numberPicker.isEnabled = !state.isMonitoring
        
        // Update last whistle timestamp
        if (state.lastWhistleTimestamp != null) {
            updateLastWhistleDisplay(state.lastWhistleTimestamp)
            
            // Show visual feedback for new whistle detection
            if (lastWhistleTimestamp != state.lastWhistleTimestamp) {
                showWhistleDetectedFeedback()
                performHapticFeedback()
            }
            
            lastWhistleTimestamp = state.lastWhistleTimestamp
        } else {
            binding.tvLastWhistle.visibility = View.GONE
        }
    }
    
    /**
     * Updates the last whistle timestamp display
     */
    private fun updateLastWhistleDisplay(timestamp: Long) {
        val secondsAgo = (System.currentTimeMillis() - timestamp) / 1000
        val timeText = if (secondsAgo < 2) {
            getString(R.string.time_just_now)
        } else {
            getString(R.string.time_seconds_ago, secondsAgo)
        }
        
        binding.tvLastWhistle.text = getString(R.string.last_whistle, timeText)
        binding.tvLastWhistle.visibility = View.VISIBLE
    }
    
    /**
     * Animates the count display with a smooth scale animation
     */
    private fun animateCountUpdate(newCount: Int) {
        // Update the text
        binding.tvCurrentCount.text = newCount.toString()
        
        // Scale animation for emphasis
        val scaleX = ObjectAnimator.ofFloat(binding.tvCurrentCount, "scaleX", 1f, 1.3f, 1f)
        val scaleY = ObjectAnimator.ofFloat(binding.tvCurrentCount, "scaleY", 1f, 1.3f, 1f)
        
        scaleX.duration = 400
        scaleY.duration = 400
        scaleX.interpolator = OvershootInterpolator()
        scaleY.interpolator = OvershootInterpolator()
        
        scaleX.start()
        scaleY.start()
    }
    
    /**
     * Shows visual feedback when a whistle is detected (animation or color flash)
     */
    private fun showWhistleDetectedFeedback() {
        // Flash the count display with a color animation
        val colorFrom = Color.BLACK
        val colorTo = Color.GREEN
        
        val colorAnimation = ValueAnimator.ofObject(ArgbEvaluator(), colorFrom, colorTo, colorFrom)
        colorAnimation.duration = 500 // 500ms animation
        colorAnimation.addUpdateListener { animator ->
            binding.tvCurrentCount.setTextColor(animator.animatedValue as Int)
        }
        colorAnimation.start()
    }
    
    /**
     * Performs haptic feedback when a whistle is detected
     */
    private fun performHapticFeedback() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Use VibrationEffect for API 26+
                val effect = VibrationEffect.createOneShot(
                    100, // Duration in milliseconds
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
                vibrator.vibrate(effect)
            } else {
                // Fallback for older devices
                @Suppress("DEPRECATION")
                vibrator.vibrate(100)
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to perform haptic feedback")
        }
    }
    
    /**
     * Checks and requests required permissions on app launch
     */
    private fun checkAndRequestPermissions() {
        val missingPermissions = PermissionHelper.getRequiredPermissions(this)
        
        if (missingPermissions.isEmpty()) {
            updateStartButtonState()
            // Check battery optimization after permissions are granted
            checkBatteryOptimization()
            return
        }
        
        // Check if we should show rationale for any permission
        val shouldShowRationale = missingPermissions.any { permission ->
            ActivityCompat.shouldShowRequestPermissionRationale(this, permission)
        }
        
        if (shouldShowRationale) {
            showPermissionRationaleDialog(missingPermissions)
        } else {
            // Request permissions directly
            permissionLauncher.launch(missingPermissions)
        }
    }
    
    /**
     * Shows a dialog explaining why permissions are needed
     */
    private fun showPermissionRationaleDialog(permissions: Array<String>) {
        val message = buildString {
            if (permissions.contains(Manifest.permission.RECORD_AUDIO)) {
                append(getString(R.string.permission_microphone_rationale))
                append("\n\n")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && 
                permissions.contains(Manifest.permission.POST_NOTIFICATIONS)) {
                append(getString(R.string.permission_notification_rationale))
            }
        }
        
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.app_name))
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                permissionLauncher.launch(permissions)
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                dialog.dismiss()
                updateStartButtonState()
            }
            .show()
    }
    
    /**
     * Handles the results of permission requests
     */
    private fun handlePermissionResults(permissions: Map<String, Boolean>) {
        val allGranted = permissions.values.all { it }
        
        if (allGranted) {
            updateStartButtonState()
            // Check battery optimization after permissions are granted
            checkBatteryOptimization()
        } else {
            // Check which permissions were denied
            val deniedPermissions = permissions.filterValues { !it }.keys
            
            Timber.w("Permissions denied: $deniedPermissions")
            
            // Check if user selected "Don't ask again"
            val permanentlyDenied = deniedPermissions.any { permission ->
                !ActivityCompat.shouldShowRequestPermissionRationale(this, permission)
            }
            
            if (permanentlyDenied) {
                showPermissionDeniedDialog()
            } else {
                // User denied but can be asked again
                updateStartButtonState()
            }
        }
    }
    
    /**
     * Shows a dialog when permissions are permanently denied
     */
    private fun showPermissionDeniedDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.app_name))
            .setMessage(getString(R.string.permission_denied))
            .setPositiveButton(getString(R.string.open_settings)) { _, _ ->
                PermissionHelper.openAppSettings(this)
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }
    
    /**
     * Updates the start button enabled state based on permissions
     */
    private fun updateStartButtonState() {
        val hasPermissions = PermissionHelper.hasAllRequiredPermissions(this)
        binding.btnStart.isEnabled = hasPermissions
    }
    
    /**
     * Checks if the app is exempted from battery optimization and prompts user if not
     */
    private fun checkBatteryOptimization() {
        if (PermissionHelper.isIgnoringBatteryOptimizations(this)) {
            return
        }
        
        // Check if we've already shown this dialog in this session
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val hasShownDialog = prefs.getBoolean("battery_optimization_dialog_shown", false)
        
        if (!hasShownDialog) {
            showBatteryOptimizationDialog()
            // Mark that we've shown the dialog
            prefs.edit().putBoolean("battery_optimization_dialog_shown", true).apply()
        }
    }
    
    /**
     * Shows a dialog requesting user to exempt app from battery optimization
     */
    private fun showBatteryOptimizationDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.battery_optimization_title))
            .setMessage(getString(R.string.battery_optimization_message))
            .setPositiveButton(getString(R.string.battery_optimization_button)) { _, _ ->
                PermissionHelper.openBatteryOptimizationSettings(this)
            }
            .setNegativeButton(getString(R.string.battery_optimization_later)) { dialog, _ ->
                dialog.dismiss()
            }
            .setCancelable(true)
            .show()
    }
    
    /**
     * Starts the whistle monitoring service
     */
    private fun startMonitoring() {
        // Double-check permissions before starting
        if (!PermissionHelper.hasAllRequiredPermissions(this)) {
            Timber.w("Cannot start monitoring - missing permissions")
            checkAndRequestPermissions()
            return
        }
        
        val serviceIntent = Intent(this, WhistleDetectionService::class.java)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        
        viewModel.startMonitoring()
    }
    
    /**
     * Stops the whistle monitoring service
     */
    private fun stopMonitoring() {
        val serviceIntent = Intent(this, WhistleDetectionService::class.java)
        stopService(serviceIntent)
        
        viewModel.stopMonitoring()
    }
    
    /**
     * Resets the whistle count
     */
    private fun resetCount() {
        // Send reset action to service
        val serviceIntent = Intent(this, WhistleDetectionService::class.java).apply {
            action = WhistleDetectionService.ACTION_RESET
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        
        viewModel.resetCount()
    }
}
