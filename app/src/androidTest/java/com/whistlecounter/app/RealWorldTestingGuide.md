# Real-World Testing Guide for Whistle Counter App

This guide provides instructions for conducting real-world testing with actual pressure cooker whistles in a kitchen environment.

## Requirements Tested
- 1.3: Visual feedback within 500ms of whistle
- 1.4: Detection accuracy with background kitchen noises
- 3.1: Notification triggers within 1 second of target reached
- 3.4: Notification sound is audible in various scenarios

## Prerequisites
- Physical Android device (API 26+)
- Pressure cooker
- Kitchen environment with typical background noises
- Stopwatch or timer app for measuring response times

## Test Scenarios

### Test 1: Basic Whistle Detection in Quiet Environment

**Objective**: Verify the app can detect pressure cooker whistles accurately in a quiet setting.

**Steps**:
1. Install the app on a physical device
2. Grant all required permissions (microphone, notifications)
3. Set target count to 5
4. Place device 2-3 feet from pressure cooker
5. Start monitoring
6. Allow pressure cooker to whistle naturally
7. Observe the app's response to each whistle

**Expected Results**:
- Each whistle should increment the counter by 1
- Visual feedback should appear within 500ms of whistle sound
- Count should reach 5 after 5 whistles
- No false positives (count increments without whistle)

**Pass Criteria**: 
- Detection accuracy ≥ 85% (at least 4 out of 5 whistles detected correctly)
- Visual feedback latency ≤ 500ms

---

### Test 2: Detection with Background Kitchen Noises

**Objective**: Test detection accuracy with typical kitchen ambient noise.

**Steps**:
1. Set target count to 3
2. Start monitoring
3. Create typical kitchen background noises:
   - Running water from tap
   - Clanging utensils
   - Opening/closing cabinets
   - Conversation at normal volume
4. Allow pressure cooker to whistle 3 times
5. Record any false positives or missed detections

**Expected Results**:
- App should detect actual whistles despite background noise
- Background noises should NOT trigger false detections
- Count should accurately reflect number of whistles

**Pass Criteria**:
- Detection accuracy ≥ 85%
- False positive rate < 15%

---

### Test 3: Notification Timing and Audibility

**Objective**: Verify notification triggers promptly and is audible.

**Steps**:
1. Set target count to 3
2. Start monitoring
3. Use stopwatch to measure time from 3rd whistle to notification
4. Test in different scenarios:
   - Device in pocket
   - Device on counter 10 feet away
   - Device in silent mode
   - Device screen locked
5. Verify notification sound plays for at least 3 seconds

**Expected Results**:
- Notification appears within 1 second of target reached
- Notification sound is clearly audible in all scenarios
- Sound plays for minimum 3 seconds
- Notification appears even when device is locked

**Pass Criteria**:
- Notification latency ≤ 1 second
- Sound duration ≥ 3 seconds
- Audible in all test scenarios

---

### Test 4: Detection Response Time

**Objective**: Measure time from whistle sound to visual feedback.

**Steps**:
1. Set up device with stopwatch app in split-screen mode
2. Start monitoring
3. For each whistle:
   - Start stopwatch when whistle sound begins
   - Stop when visual feedback appears in app
   - Record the time
4. Repeat for 5 whistles
5. Calculate average response time

**Expected Results**:
- Average response time ≤ 500ms
- Consistent response times across multiple whistles

**Pass Criteria**:
- Average detection latency ≤ 500ms
- No detection takes longer than 1 second

---

### Test 5: Distance and Positioning

**Objective**: Test detection at various distances and device positions.

**Steps**:
1. Set target count to 2
2. Test at different distances:
   - 1 foot from pressure cooker
   - 3 feet from pressure cooker
   - 6 feet from pressure cooker
   - 10 feet from pressure cooker
3. Test different device orientations:
   - Screen facing up
   - Screen facing down
   - Device in pocket
   - Device in another room (door open)
4. Record detection success rate for each configuration

**Expected Results**:
- Reliable detection up to 6 feet
- Detection works regardless of device orientation
- May detect from adjacent room with door open

**Pass Criteria**:
- 100% detection rate at 1-3 feet
- ≥ 85% detection rate at 6 feet

---

### Test 6: Rapid Consecutive Whistles

**Objective**: Verify debounce mechanism prevents multiple counts for single whistle.

**Steps**:
1. Set target count to 5
2. Start monitoring
3. Observe behavior during rapid whistle sequences
4. Note if single whistles are counted multiple times
5. Verify count matches actual number of distinct whistles

**Expected Results**:
- Each distinct whistle counted exactly once
- No double-counting of single whistles
- Debounce period prevents false increments

**Pass Criteria**:
- Zero instances of double-counting
- Count accuracy = 100%

---

### Test 7: Extended Monitoring Session

**Objective**: Test app stability during extended use.

**Steps**:
1. Set target count to 10
2. Start monitoring
3. Allow pressure cooker to whistle 10 times over 20-30 minutes
4. Monitor app for:
   - Crashes or freezes
   - Memory issues
   - Battery drain
   - Audio processing errors
5. Verify all 10 whistles are detected correctly

**Expected Results**:
- App remains stable throughout session
- No crashes or performance degradation
- All whistles detected accurately
- Reasonable battery consumption

**Pass Criteria**:
- Zero crashes
- Detection accuracy ≥ 85%
- Battery drain < 10% over 30 minutes

---

### Test 8: Notification in Various Scenarios

**Objective**: Verify notification works in different device states.

**Steps**:
1. Set target count to 2
2. Test notification in each scenario:
   - Device unlocked, app in foreground
   - Device unlocked, app in background
   - Device locked, screen off
   - Device in Do Not Disturb mode
   - Device in silent mode
   - Device with low battery
3. Verify notification appears and sound plays in each case

**Expected Results**:
- Notification appears in all scenarios
- Sound plays even in silent mode (high priority channel)
- Notification wakes screen when locked
- Full-screen intent works on locked screen

**Pass Criteria**:
- Notification appears in 100% of scenarios
- Sound audible in all cases except Do Not Disturb

---

## Test Results Template

Use this template to record test results:

```
Test Date: ___________
Device Model: ___________
Android Version: ___________
App Version: ___________

Test 1: Basic Detection
- Whistles detected: __ / 5
- Average response time: ___ ms
- Pass/Fail: ______

Test 2: Background Noise
- Whistles detected: __ / 3
- False positives: __
- Pass/Fail: ______

Test 3: Notification Timing
- Notification latency: ___ ms
- Sound duration: ___ seconds
- Audible in all scenarios: Yes/No
- Pass/Fail: ______

Test 4: Response Time
- Average latency: ___ ms
- Max latency: ___ ms
- Pass/Fail: ______

Test 5: Distance Testing
- 1 foot: __ / 2 detected
- 3 feet: __ / 2 detected
- 6 feet: __ / 2 detected
- 10 feet: __ / 2 detected
- Pass/Fail: ______

Test 6: Rapid Whistles
- Double-counts: __
- Pass/Fail: ______

Test 7: Extended Session
- Crashes: __
- Detection rate: __ / 10
- Battery drain: ___ %
- Pass/Fail: ______

Test 8: Notification Scenarios
- Scenarios passed: __ / 6
- Pass/Fail: ______

Overall Result: PASS / FAIL
Notes: ___________
```

## Troubleshooting

### Low Detection Rate
- Check microphone is not obstructed
- Verify RECORD_AUDIO permission is granted
- Increase detection sensitivity in settings
- Move device closer to pressure cooker
- Check for other apps using microphone

### False Positives
- Reduce detection sensitivity
- Verify frequency range is appropriate (2000-4000 Hz)
- Check for other high-pitched sounds in environment

### Notification Not Audible
- Verify POST_NOTIFICATIONS permission granted
- Check notification channel settings
- Ensure device volume is not muted
- Verify app is not in battery optimization

### App Crashes
- Check logcat for error messages
- Verify sufficient device memory
- Check for AudioRecord initialization errors
- Report crash logs for debugging

## Acceptance Criteria Summary

For the app to pass real-world testing:
1. Detection accuracy ≥ 85% in all scenarios
2. Visual feedback latency ≤ 500ms
3. Notification latency ≤ 1 second
4. Notification sound duration ≥ 3 seconds
5. Zero double-counting incidents
6. Zero crashes during testing
7. Notification audible in all required scenarios
