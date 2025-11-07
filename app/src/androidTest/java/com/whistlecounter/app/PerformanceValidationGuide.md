# Performance Validation Guide

This guide provides instructions for validating the performance characteristics of the Whistle Counter app.

## Requirements Tested
- 4.4: Service stops within 2 seconds when requested

## Tools Required

### Android Studio Profiler
- CPU Profiler: Monitor CPU usage
- Memory Profiler: Detect memory leaks and track allocations
- Energy Profiler: Measure battery consumption

### ADB Commands
```bash
# Monitor CPU usage
adb shell top -n 1 | grep whistlecounter

# Monitor memory usage
adb shell dumpsys meminfo com.whistlecounter.app

# Monitor battery stats
adb shell dumpsys batterystats com.whistlecounter.app

# Reset battery stats
adb shell dumpsys batterystats --reset
```

## Performance Tests

### Test 1: CPU Usage During Active Monitoring

**Objective**: Verify CPU usage is reasonable during audio monitoring.

**Steps**:
1. Open Android Studio Profiler
2. Select CPU Profiler
3. Install and launch the app
4. Start monitoring
5. Record CPU usage for 5 minutes
6. Analyze CPU usage patterns

**Expected Results**:
- Average CPU usage < 15%
- No sustained CPU spikes
- CPU usage drops when idle

**Using ADB**:
```bash
# Start monitoring
adb shell top -d 1 | grep whistlecounter > cpu_usage.log

# Let it run for 5 minutes, then analyze the log
```

**Pass Criteria**:
- Average CPU usage < 15%
- No CPU usage > 50% for more than 1 second

---

### Test 2: Battery Drain Over 30 Minutes

**Objective**: Measure battery consumption during a 30-minute monitoring session.

**Steps**:
1. Fully charge device to 100%
2. Reset battery stats: `adb shell dumpsys batterystats --reset`
3. Disconnect from charger
4. Start app and begin monitoring
5. Let run for exactly 30 minutes
6. Stop monitoring
7. Check battery level

**Expected Results**:
- Battery drain < 10% over 30 minutes
- Approximately 20% per hour consumption

**Using ADB**:
```bash
# After 30 minutes, get battery stats
adb shell dumpsys batterystats com.whistlecounter.app > battery_stats.txt

# Check current battery level
adb shell dumpsys battery
```

**Pass Criteria**:
- Battery drain ≤ 10% over 30 minutes
- No abnormal wake locks

---

### Test 3: Memory Leak Detection

**Objective**: Detect memory leaks using Android Profiler.

**Steps**:
1. Open Android Studio Memory Profiler
2. Launch app and start monitoring
3. Let run for 5 minutes
4. Stop monitoring
5. Start monitoring again
6. Repeat start/stop cycle 5 times
7. Force garbage collection
8. Analyze memory heap

**Expected Results**:
- Memory usage returns to baseline after stop
- No continuous memory growth
- No leaked activities or services

**Using Memory Profiler**:
1. Take heap dump after each cycle
2. Compare heap dumps
3. Look for increasing object counts
4. Check for leaked contexts

**Pass Criteria**:
- Zero memory leaks detected
- Memory returns to within 5MB of baseline after GC

---

### Test 4: Service Stop Time Validation

**Objective**: Verify service stops within 2 seconds (Requirement 4.4).

**Steps**:
1. Start monitoring
2. Use stopwatch to measure time
3. Press Stop button
4. Measure time until:
   - Notification disappears
   - Service fully stops
   - Resources are released

**Expected Results**:
- Service stops within 2 seconds
- All resources cleaned up promptly
- No lingering threads or audio capture

**Using ADB**:
```bash
# Check running services before stop
adb shell dumpsys activity services com.whistlecounter.app

# Stop the service and immediately check again
adb shell dumpsys activity services com.whistlecounter.app
```

**Pass Criteria**:
- Service stop time ≤ 2 seconds
- All audio resources released
- No zombie threads

---

### Test 5: Memory Usage Stability

**Objective**: Verify memory usage remains stable during extended monitoring.

**Steps**:
1. Open Memory Profiler
2. Start monitoring
3. Record memory usage every 5 minutes for 30 minutes
4. Plot memory usage over time
5. Calculate variance

**Expected Results**:
- Memory usage remains stable (±10MB)
- No continuous growth trend
- Garbage collection works effectively

**Memory Readings Template**:
```
Time (min) | Memory (MB) | Delta (MB)
0          | 45          | 0
5          | 48          | +3
10         | 47          | -1
15         | 49          | +2
20         | 48          | -1
25         | 50          | +2
30         | 48          | -2
```

**Pass Criteria**:
- Memory variance < 15MB
- No continuous upward trend
- Final memory within 10MB of initial

---

### Test 6: Audio Processing Performance

**Objective**: Measure audio processing latency and efficiency.

**Steps**:
1. Enable debug logging in AudioProcessor
2. Start monitoring
3. Generate test whistle sounds
4. Measure time from audio capture to detection
5. Analyze processing time per buffer

**Expected Results**:
- Audio buffer processing < 50ms
- Detection latency < 500ms total
- No dropped audio buffers

**Debug Logging**:
Add timing logs in AudioProcessor:
```kotlin
val startTime = System.currentTimeMillis()
// Process audio buffer
val processingTime = System.currentTimeMillis() - startTime
Timber.d("Buffer processing time: ${processingTime}ms")
```

**Pass Criteria**:
- Average buffer processing time < 50ms
- Total detection latency < 500ms
- Zero dropped buffers

---

### Test 7: Resource Cleanup Validation

**Objective**: Verify all resources are properly cleaned up after service stop.

**Steps**:
1. Start monitoring
2. Take memory snapshot
3. Stop monitoring
4. Force garbage collection
5. Take another memory snapshot
6. Compare snapshots

**Expected Results**:
- AudioRecord released
- All threads stopped
- Memory returned to baseline
- No leaked resources

**Using Memory Profiler**:
1. Capture heap dump before start
2. Capture heap dump during monitoring
3. Capture heap dump after stop + GC
4. Compare object counts:
   - AudioRecord instances: 0
   - Thread instances: back to baseline
   - Service instances: 0

**Pass Criteria**:
- All audio resources released
- Thread count returns to baseline
- Memory within 5MB of initial

---

### Test 8: Performance Under Load

**Objective**: Test performance with rapid consecutive whistles.

**Steps**:
1. Set target count to 20
2. Start monitoring
3. Generate rapid whistle sounds (1 per second)
4. Monitor CPU and memory during detection
5. Verify all whistles are counted

**Expected Results**:
- All whistles detected accurately
- No performance degradation
- CPU and memory remain stable

**Pass Criteria**:
- 100% detection accuracy
- CPU usage < 20%
- Memory stable (±5MB)

---

## Performance Benchmarks Summary

| Metric | Target | Acceptable | Fail |
|--------|--------|------------|------|
| CPU Usage (avg) | < 10% | < 15% | > 20% |
| Battery Drain (30min) | < 8% | < 10% | > 12% |
| Memory Usage | < 80MB | < 100MB | > 120MB |
| Service Stop Time | < 1s | < 2s | > 2s |
| Detection Latency | < 300ms | < 500ms | > 500ms |
| Memory Leak | 0 | 0 | > 0 |

## Automated Performance Tests

Run the automated performance test suite:

```bash
# Run all performance tests
./gradlew connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.whistlecounter.app.PerformanceValidationTest

# Run specific test
./gradlew connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.whistlecounter.app.PerformanceValidationTest#testServiceStopsWithin2Seconds
```

## Profiling Best Practices

1. **Always test on physical device**: Emulators don't accurately reflect performance
2. **Test on low-end devices**: Verify performance on minimum spec devices
3. **Test with battery saver mode**: Ensure app works with power restrictions
4. **Test with other apps running**: Verify performance in realistic conditions
5. **Use release builds**: Debug builds have performance overhead

## Common Performance Issues

### High CPU Usage
- Check FFT calculation efficiency
- Verify audio buffer size is optimal
- Ensure no busy-wait loops

### Excessive Battery Drain
- Verify wake locks are released
- Check for unnecessary background work
- Optimize audio processing frequency

### Memory Leaks
- Check for leaked contexts
- Verify listeners are unregistered
- Ensure coroutines are cancelled

### Slow Service Stop
- Check for blocking operations in onDestroy
- Verify threads are interrupted properly
- Ensure audio resources are released immediately

## Performance Optimization Tips

1. **Audio Buffer Size**: Use optimal buffer size (4096 samples)
2. **FFT Efficiency**: Use native FFT library (JTransforms)
3. **Thread Management**: Use single background thread for audio
4. **Memory Allocation**: Reuse buffers, avoid allocations in hot path
5. **Wake Locks**: Use partial wake lock only when necessary

## Reporting Performance Results

Use this template to report performance validation results:

```
Performance Validation Report
Date: ___________
Device: ___________
Android Version: ___________
App Version: ___________

CPU Usage:
- Average: ___ %
- Peak: ___ %
- Pass/Fail: ______

Battery Drain (30min):
- Drain: ___ %
- Pass/Fail: ______

Memory:
- Average: ___ MB
- Peak: ___ MB
- Leaks: ___ 
- Pass/Fail: ______

Service Stop Time:
- Average: ___ ms
- Max: ___ ms
- Pass/Fail: ______

Detection Latency:
- Average: ___ ms
- Max: ___ ms
- Pass/Fail: ______

Overall Performance: PASS / FAIL

Notes: ___________
```
