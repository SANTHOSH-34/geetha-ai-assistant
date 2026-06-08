# Test Plan: STT Fixes

## Pre-Testing Setup

1. **Device Requirements**:
   - Android 11+ device (preferably MIUI device for AppOps testing)
   - Microphone permission should be revokable
   - Camera should be functional

2. **Build APK**:
   ```bash
   ./gradlew clean assembleDebug
   ```

3. **Install APK**:
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

## Test Cases

### TC1: App Launch (No Redirects)
**Objective**: Verify app doesn't redirect to settings/battery screen on startup

**Steps**:
1. Uninstall app if already installed
2. Install fresh APK
3. Launch app
4. Observe behavior

**Expected Result**:
- ✅ App shows main UI immediately
- ✅ Camera preview starts
- ✅ No redirects to settings or battery screen
- ✅ No automatic dialogs

**Pass Criteria**: App shows UI without any redirects

---

### TC2: Tap-to-Speak Basic Functionality
**Objective**: Verify tap-to-speak button works and camera doesn't freeze

**Steps**:
1. Launch app
2. Wait for camera preview to start
3. Tap microphone button
4. Observe camera preview (should continue running)
5. Speak: "What time is it?"
6. Wait for response

**Expected Result**:
- ✅ Camera preview continues running (no freeze)
- ✅ "Listening..." toast appears
- ✅ Speech is recognized
- ✅ App responds with current time
- ✅ No AppOps errors in logcat

**Pass Criteria**: Speech recognition works, camera doesn't freeze

---

### TC3: AppOps Permission Handling
**Objective**: Verify AppOps errors are fixed

**Steps**:
1. Launch app
2. Open logcat: `adb logcat | grep -i "appops\|operation not started"`
3. Tap microphone button
4. Speak any command
5. Check logcat for errors

**Expected Result**:
- ✅ No "Operation not started" errors
- ✅ AppOps operation properly started/finished
- ✅ Speech recognition works

**Pass Criteria**: No AppOps errors in logcat

---

### TC4: Query Answering (LLM/Serper)
**Objective**: Verify app answers questions using search/LLM

**Steps**:
1. Launch app
2. Tap microphone button
3. Speak: "Who is the Prime Minister of India?"
4. Wait for response

**Expected Result**:
- ✅ App searches web (Serper)
- ✅ App uses LLM to generate answer
- ✅ App speaks the answer
- ✅ Answer is relevant and accurate

**Pass Criteria**: App provides accurate answer

---

### TC5: App Launch via Voice
**Objective**: Verify app opens other apps when requested

**Steps**:
1. Launch app
2. Tap microphone button
3. Speak: "Open WhatsApp" (or any installed app)
4. Observe behavior

**Expected Result**:
- ✅ App recognizes command
- ✅ Target app opens
- ✅ App confirms action

**Pass Criteria**: Requested app opens successfully

---

### TC6: YouTube Playback
**Objective**: Verify YouTube opens and plays songs

**Steps**:
1. Launch app
2. Tap microphone button
3. Speak: "Play song [song name]" or "Play [song name]"
4. Observe behavior

**Expected Result**:
- ✅ App recognizes command
- ✅ YouTube app opens
- ✅ Song search/playback starts
- ✅ App confirms action

**Pass Criteria**: YouTube opens and plays requested song

---

### TC7: Permission Denial Handling
**Objective**: Verify graceful handling when permission denied

**Steps**:
1. Launch app
2. Go to Settings → Apps → Geetha → Permissions
3. Revoke microphone permission
4. Return to app
5. Tap microphone button

**Expected Result**:
- ✅ App detects missing permission
- ✅ Shows permission request dialog
- ✅ Guides user to settings if denied
- ✅ No crashes

**Pass Criteria**: App handles permission denial gracefully

---

### TC8: MIUI AppOps Blocking
**Objective**: Verify AppOps blocking is handled on MIUI devices

**Steps**:
1. Launch app on MIUI device
2. Grant microphone permission
3. Block microphone in MIUI AppOps settings
4. Return to app
5. Tap microphone button

**Expected Result**:
- ✅ App detects AppOps blocking
- ✅ Shows dialog explaining issue
- ✅ Provides "Open Settings" button
- ✅ Dialog is helpful and clear

**Pass Criteria**: App detects and handles AppOps blocking

---

### TC9: Error Recovery
**Objective**: Verify app recovers from transient errors

**Steps**:
1. Launch app
2. Tap microphone button
3. Don't speak anything (wait for timeout)
4. Tap microphone button again
5. Speak normally

**Expected Result**:
- ✅ App handles timeout gracefully
- ✅ Shows appropriate message
- ✅ Can retry without issues
- ✅ No crashes or freezes

**Pass Criteria**: App recovers from errors and allows retry

---

### TC10: Active Mode Functionality
**Objective**: Verify tap-to-speak works in active mode

**Steps**:
1. Launch app
2. Toggle to Active Mode (if switch exists)
3. Tap microphone button
4. Test various queries (time, weather, general questions)

**Expected Result**:
- ✅ Tap-to-speak works in active mode
- ✅ All query types work
- ✅ App responds appropriately

**Pass Criteria**: All functionality works in active mode

---

## Logcat Verification

### Success Indicators
```
✅ SpeechHelper: onReadyForSpeech
✅ SpeechHelper: onResult: text='...' conf=0.85
✅ IntentRouter completed - speaking response
✅ AppOps operation started: mode=0
✅ AppOps operation finished
```

### Error Indicators (Should NOT appear)
```
❌ Operation not started: uid=... op=RECORD_AUDIO
❌ ANR in com.geetha.geetha
❌ Camera freeze
❌ Main thread blocked
```

## Performance Metrics

- **STT Response Time**: < 3 seconds from tap to recognition
- **Camera Freeze**: 0 occurrences
- **AppOps Errors**: 0 occurrences
- **ANR**: 0 occurrences

## Regression Testing

Verify existing functionality still works:
- ✅ Camera preview
- ✅ Object detection
- ✅ Text recognition
- ✅ TTS (text-to-speech)
- ✅ All other features

## Sign-off

**Tester**: _________________  
**Date**: _________________  
**Status**: ☐ Pass  ☐ Fail  
**Notes**: _________________

