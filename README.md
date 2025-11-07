# Whistle Counter

An Android application that automatically detects and counts pressure cooker whistle sounds, providing notifications when a configured number of whistles is reached.

## Features

- **Automatic Whistle Detection**: Uses audio signal processing to detect pressure cooker whistles
- **Background Monitoring**: Continues to work even when the app is in the background or screen is off
- **Configurable Target Count**: Set the number of whistles (1-20) before receiving a notification
- **Real-time Updates**: Visual feedback within 500ms of whistle detection
- **Persistent Notifications**: Shows current count while monitoring is active
- **Alert Notifications**: Audible alerts when target count is reached

## Requirements

- Android 8.0 (API 26) or higher
- Microphone permission
- Notification permission (Android 13+)

## Project Structure

```
app/
├── src/main/java/com/whistlecounter/app/
│   ├── audio/              # Audio processing and whistle detection
│   │   ├── AudioProcessor.kt
│   │   ├── WhistleDetector.kt
│   │   └── DetectionConfig.kt
│   ├── data/               # Data layer and repositories
│   │   ├── models/
│   │   │   ├── WhistleEvent.kt
│   │   │   ├── UserSettings.kt
│   │   │   ├── MonitoringSession.kt
│   │   │   └── WhistleCounterState.kt
│   │   ├── SessionRepository.kt
│   │   └── SettingsRepository.kt
│   ├── service/            # Background service
│   │   └── WhistleDetectionService.kt
│   ├── ui/                 # UI layer
│   │   ├── MainActivity.kt
│   │   └── WhistleCounterViewModel.kt
│   ├── utils/              # Utility classes
│   │   ├── NotificationHelper.kt
│   │   └── PermissionHelper.kt
│   └── WhistleCounterApplication.kt
```

## Dependencies

- **AndroidX Libraries**: Core, AppCompat, Material, ConstraintLayout, Lifecycle
- **Kotlin Coroutines**: For asynchronous operations
- **Timber**: For logging
- **JTransforms**: For FFT-based audio frequency analysis

## Building the Project

1. Clone the repository
2. Open the project in Android Studio
3. Sync Gradle files
4. Build and run on an Android device or emulator

## Permissions

The app requires the following permissions:

- `RECORD_AUDIO`: To capture audio from the microphone for whistle detection
- `FOREGROUND_SERVICE`: To run the detection service in the background
- `FOREGROUND_SERVICE_MICROPHONE`: To specify the foreground service type
- `POST_NOTIFICATIONS`: To display notifications (Android 13+)

## How It Works

1. **Audio Capture**: Uses `AudioRecord` API to capture audio at 44100 Hz sample rate
2. **Frequency Analysis**: Applies FFT to analyze the frequency spectrum of captured audio
3. **Whistle Detection**: Detects sustained energy in the 2-4 kHz frequency range (typical for pressure cooker whistles)
4. **Debouncing**: Prevents multiple detections for a single whistle using a 2-second debounce period
5. **Notification**: Triggers an alert when the configured target count is reached

## License

[Add your license here]
