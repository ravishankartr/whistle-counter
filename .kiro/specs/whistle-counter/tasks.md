# Implementation Plan

- [x] 1. Set up Android project structure and dependencies
  - Create new Android project with Kotlin support and minimum SDK 26 (Android 8.0)
  - Add required dependencies: AndroidX libraries, Kotlin Coroutines, Timber for logging
  - Add FFT library (JTransforms or similar) for audio frequency analysis
  - Configure AndroidManifest.xml with required permissions (RECORD_AUDIO, FOREGROUND_SERVICE, POST_NOTIFICATIONS)
  - Set up project package structure: ui, service, audio, data, utils
  - _Requirements: 1.1, 4.1, 6.4_

- [x] 2. Implement data layer and models
  - [x] 2.1 Create core data models
    - Define WhistleEvent data class with timestamp, confidence, and frequency peak
    - Define UserSettings data class with target count, auto-stop flag, and detection sensitivity
    - Define MonitoringSession data class with session tracking and whistle events list
    - Define WhistleCounterState data class for UI state management
    - _Requirements: 2.1, 2.2, 5.1_
  
  - [x] 2.2 Implement SettingsRepository
    - Create SettingsRepository class using SharedPreferences for persistence
    - Implement methods to save and retrieve target count (1-20 range validation)
    - Implement methods for detection sensitivity and notification preferences
    - Add Flow/LiveData for reactive settings updates
    - _Requirements: 2.1, 2.2, 2.3_
  
  - [x] 2.3 Implement SessionRepository
    - Create SessionRepository for in-memory session state management
    - Implement whistle count tracking and increment logic
    - Add methods for session start, reset, and stop
    - Implement whistle event history tracking with timestamps
    - _Requirements: 1.2, 5.2_

- [x] 3. Implement audio processing components
  - [x] 3.1 Create AudioProcessor class
    - Initialize AudioRecord with 44100 Hz sample rate and PCM 16-bit format
    - Implement audio buffer capture with optimized buffer size (4096 samples)
    - Create background thread for continuous audio reading
    - Implement start and stop methods with proper resource cleanup
    - Add error handling for AudioRecord initialization failures
    - _Requirements: 1.1, 6.1, 6.2_
  
  - [x] 3.2 Implement WhistleDetector with frequency-based detection
    - Create DetectionConfig data class with frequency range (2000-4000 Hz), energy threshold, and debounce parameters
    - Implement FFT analysis on audio buffers to extract frequency spectrum
    - Add frequency band energy calculation for whistle detection range
    - Implement threshold-based detection with hysteresis to prevent false positives
    - Add debounce mechanism (2 second period) to prevent multiple detections for single whistle
    - Implement confidence scoring based on frequency peak and energy level
    - _Requirements: 1.1, 1.2, 1.4_
  
  - [ ]* 3.3 Write unit tests for audio detection
    - Create unit tests for WhistleDetector with synthetic audio signals
    - Test frequency detection accuracy with known whistle frequencies
    - Test debounce mechanism with rapid consecutive signals
    - Test false positive rejection with non-whistle sounds
    - _Requirements: 1.4_

- [x] 4. Implement WhistleDetectionService
  - [x] 4.1 Create foreground service structure
    - Create WhistleDetectionService extending Service class
    - Implement onStartCommand to handle service start with foreground notification
    - Create notification channel for foreground service notifications
    - Build persistent notification showing "Monitoring Active" status
    - Implement onDestroy for proper cleanup of audio resources
    - _Requirements: 6.1, 6.2, 6.3_
  
  - [x] 4.2 Integrate audio processing in service
    - Initialize AudioProcessor and WhistleDetector in service onCreate
    - Start audio capture when service starts monitoring
    - Implement whistle detection callback to handle WhistleEvent
    - Update SessionRepository when whistle is detected
    - Update foreground notification with current count in real-time
    - Stop audio processing when service is stopped
    - _Requirements: 1.1, 1.2, 1.3, 1.5, 6.3_
  
  - [x] 4.3 Implement target count notification logic
    - Check if current count equals target count after each whistle detection
    - Trigger high-priority notification when target is reached (within 1 second)
    - Implement notification sound that plays for at least 3 seconds
    - Add full-screen intent for locked screen notifications
    - Implement vibration pattern for notification
    - Optionally stop service automatically if auto-stop setting is enabled
    - _Requirements: 3.1, 3.2, 3.3, 3.4, 3.5_

- [x] 5. Implement UI layer with MVVM pattern
  - [x] 5.1 Create WhistleCounterViewModel
    - Define WhistleCounterState with current count, target count, and monitoring status
    - Implement StateFlow for reactive UI updates
    - Add methods: startMonitoring(), stopMonitoring(), resetCount(), updateTargetCount()
    - Integrate with SettingsRepository for target count persistence
    - Integrate with SessionRepository for count updates
    - Observe service state and update UI state accordingly
    - _Requirements: 1.5, 2.3, 4.1, 4.2, 5.1_
  
  - [x] 5.2 Create MainActivity UI
    - Design layout with current count display (large, prominent text)
    - Add target count configuration input (NumberPicker or similar, range 1-20)
    - Create Start button to begin monitoring with visual state changes
    - Create Stop button to end monitoring (visible only when monitoring active)
    - Create Reset button to reset count (visible only when monitoring active)
    - Add visual indicator for monitoring status (icon or color change)
    - Display last whistle timestamp for user feedback
    - _Requirements: 1.3, 1.5, 2.1, 2.3, 4.1, 4.2, 4.5, 5.1, 5.3_
  
  - [x] 5.3 Implement ViewModel-UI binding
    - Collect StateFlow in MainActivity using lifecycleScope
    - Update UI elements based on WhistleCounterState changes
    - Bind button clicks to ViewModel methods
    - Show visual feedback when whistle is detected (animation or color flash within 500ms)
    - Update count display in real-time as whistles are detected
    - _Requirements: 1.3, 1.5, 2.4, 5.3_

- [x] 6. Implement permission handling
  - [x] 6.1 Add runtime permission requests
    - Implement microphone permission check on app launch
    - Request RECORD_AUDIO permission with rationale dialog
    - Handle permission denial with explanation and settings redirect
    - Disable Start button until microphone permission is granted
    - Request POST_NOTIFICATIONS permission for Android 13+
    - _Requirements: 6.4_
  
  - [x] 6.2 Handle battery optimization exemption
    - Check if app is exempted from battery optimization
    - Show dialog requesting user to exempt app for reliable background operation
    - Provide button to open battery optimization settings
    - _Requirements: 6.1, 6.2_

- [x] 7. Implement notification system
  - [x] 7.1 Create NotificationHelper class
    - Create notification channels for foreground service and alerts
    - Implement method to build foreground service notification with current count
    - Implement method to build target reached notification with custom sound
    - Add notification actions for Stop and Reset in foreground notification
    - Configure notification to be audible even in silent mode (high priority channel)
    - _Requirements: 3.2, 3.3, 3.4, 6.3_
  
  - [x] 7.2 Integrate notifications with service
    - Update foreground notification whenever count changes
    - Trigger target reached notification from service when threshold met
    - Handle notification action clicks (Stop, Reset, Dismiss)
    - Ensure notification sound plays for minimum 3 seconds
    - _Requirements: 3.1, 3.2, 3.5, 6.3_

- [x] 8. Add error handling and edge cases
  - [x] 8.1 Implement audio error handling
    - Add try-catch around AudioRecord initialization with user-friendly error messages
    - Handle microphone in-use errors with retry mechanism
    - Implement service restart on audio processing errors
    - Log all errors using Timber for debugging
    - _Requirements: 1.1, 4.4_
  
  - [x] 8.2 Handle service lifecycle edge cases
    - Preserve session state during configuration changes
    - Handle service stop during active monitoring (cleanup resources within 2 seconds)
    - Implement proper cleanup in service onDestroy
    - Handle app kill and service restart scenarios
    - _Requirements: 4.4, 5.2, 6.1, 6.2_
  
  - [x] 8.3 Implement audio focus handling
    - Request audio focus when starting monitoring
    - Pause monitoring when audio focus is lost (e.g., phone call)
    - Resume monitoring when audio focus is regained
    - _Requirements: 1.1, 6.1_

- [x] 9. Testing and validation
  - [x] 9.1 Perform integration testing
    - Test complete flow: start monitoring → detect whistles → reach target → notification
    - Test background operation with screen off
    - Test app in background while using other apps
    - Test service restart after app kill
    - Test permission denial and re-grant scenarios
    - _Requirements: 6.1, 6.2_
  
  - [x] 9.2 Conduct real-world testing
    - Test with actual pressure cooker whistles in kitchen environment
    - Test detection accuracy with background kitchen noises
    - Measure and validate detection happens within 500ms of whistle
    - Test notification triggers within 1 second of target reached
    - Verify notification sound is audible in various scenarios
    - _Requirements: 1.3, 1.4, 3.1, 3.4_
  
  - [x] 9.3 Performance validation
    - Monitor CPU usage during active monitoring
    - Measure battery drain over 30-minute monitoring session
    - Check for memory leaks using Android Profiler
    - Validate service stops within 2 seconds when requested
    - _Requirements: 4.4_

- [x] 10. Polish and final integration
  - [x] 10.1 Add user feedback and polish
    - Add haptic feedback when whistle is detected
    - Implement smooth animations for count updates
    - Add app icon and notification icons
    - Ensure all UI text is clear and user-friendly
    - _Requirements: 1.3, 5.3_
  
  - [x] 10.2 Final integration and cleanup
    - Verify all requirements are met by testing each acceptance criterion
    - Remove debug logging and test code
    - Optimize detection parameters based on testing results
    - Ensure proper resource cleanup throughout the app
    - Verify app works correctly after device reboot
    - _Requirements: All_
