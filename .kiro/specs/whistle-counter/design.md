# Whistle Counter App - Design Document

## Overview

The Whistle Counter is an Android application that uses audio signal processing to detect pressure cooker whistle sounds and notify users when a configured count is reached. The app operates as a foreground service to ensure reliable background operation and uses machine learning or signal processing techniques to distinguish whistle sounds from ambient noise.

## Architecture

### High-Level Architecture

```mermaid
graph TB
    UI[MainActivity/UI Layer]
    VM[ViewModel Layer]
    REPO[Repository Layer]
    SERVICE[WhistleDetectionService]
    AUDIO[AudioProcessor]
    DETECTOR[WhistleDetector]
    NOTIF[NotificationManager]
    PREFS[SharedPreferences]
    
    UI --> VM
    VM --> REPO
    VM --> SERVICE
    SERVICE --> AUDIO
    AUDIO --> DETECTOR
    SERVICE --> NOTIF
    REPO --> PREFS
```

### Architecture Pattern

- **MVVM (Model-View-ViewModel)**: For UI layer separation and lifecycle management
- **Repository Pattern**: For data access abstraction
- **Foreground Service**: For reliable background audio processing
- **Observer Pattern**: For real-time UI updates using LiveData/StateFlow

## Components and Interfaces

### 1. UI Layer

#### MainActivity
- **Responsibility**: Primary user interface for the app
- **Key Features**:
  - Display current whistle count
  - Show target count configuration
  - Start/Stop/Reset controls
  - Visual feedback for whistle detection
  - Settings access

#### WhistleCounterViewModel
- **Responsibility**: Manage UI state and business logic
- **State Management**:
  ```kotlin
  data class WhistleCounterState(
      val currentCount: Int = 0,
      val targetCount: Int = 3,
      val isMonitoring: Boolean = false,
      val lastWhistleTimestamp: Long? = null
  )
  ```
- **Methods**:
  - `startMonitoring()`
  - `stopMonitoring()`
  - `resetCount()`
  - `updateTargetCount(count: Int)`

### 2. Service Layer

#### WhistleDetectionService (Foreground Service)
- **Responsibility**: Background audio monitoring and whistle detection
- **Lifecycle**:
  - Started via `startForegroundService()` from MainActivity
  - Runs as foreground service with persistent notification
  - Stopped explicitly by user or when target reached (configurable)
- **Key Operations**:
  - Initialize AudioRecord for microphone access
  - Process audio in real-time using AudioProcessor
  - Emit whistle detection events
  - Trigger notifications when target reached
  - Update persistent notification with current count

### 3. Audio Processing Layer

#### AudioProcessor
- **Responsibility**: Capture and preprocess audio data
- **Implementation**:
  - Use `AudioRecord` API for low-latency audio capture
  - Sample rate: 44100 Hz (standard for audio processing)
  - Buffer size: Optimized for real-time processing (e.g., 4096 samples)
  - Audio format: PCM 16-bit
- **Processing Pipeline**:
  1. Capture raw audio buffer
  2. Apply noise reduction (optional)
  3. Pass to WhistleDetector for analysis

#### WhistleDetector
- **Responsibility**: Detect whistle patterns in audio data
- **Detection Approach** (Two possible strategies):

**Option A: Frequency-Based Detection**
- Pressure cooker whistles typically produce sound in 2-4 kHz range
- Use Fast Fourier Transform (FFT) to analyze frequency spectrum
- Detect sustained energy in whistle frequency band
- Implement threshold-based detection with hysteresis to avoid false positives
- Debounce mechanism to prevent multiple detections for single whistle

**Option B: Machine Learning Model**
- Train a lightweight audio classification model (TensorFlow Lite)
- Use pre-trained audio embeddings (YAMNet or similar)
- Fine-tune on pressure cooker whistle samples
- Run inference on audio chunks in real-time

**Recommended**: Start with Option A (frequency-based) for simplicity and lower resource usage, with Option B as future enhancement.

- **Detection Parameters**:
  ```kotlin
  data class DetectionConfig(
      val frequencyRangeLow: Float = 2000f,  // Hz
      val frequencyRangeHigh: Float = 4000f, // Hz
      val energyThreshold: Float = 0.7f,     // Normalized
      val minDuration: Int = 500,            // milliseconds
      val debouncePeriod: Int = 2000         // milliseconds
  )
  ```

### 4. Data Layer

#### SettingsRepository
- **Responsibility**: Persist and retrieve user settings
- **Storage**: SharedPreferences
- **Data**:
  - Target whistle count
  - Detection sensitivity (optional)
  - Notification sound preference
  - Auto-stop after target reached (boolean)

#### SessionRepository
- **Responsibility**: Track current monitoring session
- **In-Memory State**:
  - Current whistle count
  - Session start time
  - Whistle timestamps (for debugging/history)

### 5. Notification Layer

#### NotificationHelper
- **Responsibility**: Manage all app notifications
- **Notification Types**:
  1. **Foreground Service Notification**:
     - Shows current count and target
     - Provides quick actions (Stop, Reset)
     - Always visible while monitoring
  2. **Target Reached Notification**:
     - High priority with sound
     - Full-screen intent option for locked screen
     - Custom notification sound
     - Vibration pattern

## Data Models

### Core Models

```kotlin
// Whistle event detected by the system
data class WhistleEvent(
    val timestamp: Long,
    val confidence: Float,
    val frequencyPeak: Float
)

// User configuration
data class UserSettings(
    val targetCount: Int = 3,
    val autoStopAfterTarget: Boolean = true,
    val notificationSoundUri: String? = null,
    val detectionSensitivity: Float = 0.7f
)

// Monitoring session
data class MonitoringSession(
    val sessionId: String,
    val startTime: Long,
    val whistleEvents: List<WhistleEvent>,
    val targetCount: Int
) {
    val currentCount: Int get() = whistleEvents.size
    val isTargetReached: Boolean get() = currentCount >= targetCount
}
```

## Error Handling

### Permission Errors
- **Microphone Permission Denied**:
  - Show rationale dialog explaining why permission is needed
  - Provide button to open app settings
  - Disable start button until permission granted

### Audio Errors
- **AudioRecord Initialization Failure**:
  - Log error details
  - Show user-friendly error message
  - Suggest checking if another app is using microphone
  - Provide retry mechanism

- **Audio Processing Errors**:
  - Implement try-catch around audio processing loop
  - Log errors but continue processing
  - If errors persist, stop service and notify user

### Service Errors
- **Service Crash**:
  - Implement service restart mechanism
  - Preserve session state if possible
  - Notify user of interruption

### Resource Constraints
- **Low Battery**:
  - Monitor battery level
  - Optionally warn user about battery usage
  - Consider reducing processing frequency in low battery mode

- **Memory Pressure**:
  - Limit buffer sizes
  - Clean up resources promptly
  - Handle OutOfMemoryError gracefully

## Testing Strategy

### Unit Tests
- **WhistleDetector**: Test frequency detection algorithm with synthetic audio
- **ViewModel**: Test state management and business logic
- **Repository**: Test data persistence and retrieval
- **AudioProcessor**: Test buffer management and preprocessing

### Integration Tests
- **Service Lifecycle**: Test service start, stop, and restart scenarios
- **Notification Flow**: Test notification creation and updates
- **Permission Handling**: Test permission request and denial flows

### Manual Testing
- **Real-World Audio**: Test with actual pressure cooker whistles
- **Background Operation**: Test with screen off and app in background
- **Interference Testing**: Test with various kitchen noises (running water, utensils, conversation)
- **Edge Cases**: Test rapid whistles, very quiet whistles, overlapping sounds

### Performance Testing
- **CPU Usage**: Monitor CPU usage during active monitoring
- **Battery Drain**: Measure battery consumption over extended periods
- **Memory Leaks**: Use Android Profiler to detect memory leaks
- **Audio Latency**: Measure time from whistle to detection

## Technical Considerations

### Android Permissions
Required permissions in AndroidManifest.xml:
- `RECORD_AUDIO`: For microphone access
- `FOREGROUND_SERVICE`: For background operation
- `POST_NOTIFICATIONS`: For Android 13+ notification display
- `WAKE_LOCK`: To keep processing during screen off (optional)

### Battery Optimization
- Use `PowerManager.WakeLock` judiciously
- Request exemption from battery optimization for reliable operation
- Provide user control over background behavior

### Audio Focus
- Request audio focus appropriately
- Handle audio focus loss (e.g., when phone call comes in)
- Pause monitoring during calls or other audio interruptions

### Threading
- Audio processing on dedicated background thread
- Use Kotlin Coroutines for async operations
- Main thread only for UI updates

### Dependencies
- **AndroidX Libraries**: Core, Lifecycle, ViewModel
- **Kotlin Coroutines**: For async operations
- **JTransforms or KissFFT**: For FFT implementation
- **TensorFlow Lite** (optional): For ML-based detection
- **Timber**: For logging

## Future Enhancements

1. **Whistle History**: Track and display history of cooking sessions
2. **Multiple Profiles**: Save different target counts for different recipes
3. **Adaptive Detection**: Learn and adapt to user's specific pressure cooker sound
4. **Voice Feedback**: Announce count verbally
5. **Smart Watch Integration**: Display count on wearable devices
6. **Cloud Sync**: Sync settings across devices
