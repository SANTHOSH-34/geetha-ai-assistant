# Test Plan: STT Fix - Robust Speech Recognition

## Pre-Test Setup

1. **Build the app:**
   ```bash
   ./gradlew clean assembleDebug
   ```

2. **Install on device:**
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

3. **Clear app data (optional, for clean test):**
   ```bash
   adb shell pm clear com.geetha.geetha
   ```

4. **Start logcat monitoring:**
   ```bash
   adb logcat -c  # Clear logcat
   adb logcat | grep -E "MIC BUTTON|TapController|SpeechHelper|ASR|AppOps|PermissionHelper"
   ```

---

## Test Cases

### Test 1: First Launch - Permission Request

**Steps:**
1. Launch app: `adb shell am start -n com.geetha.geetha/.MainActivity`
2. Tap microphone button
3. Grant microphone permission when prompted

**Expected:**
- Permission dialog appears
- After granting, AppOps check runs
- If AppOps blocked (MIUI), dialog appears with instructions
- Logcat shows: `D/TapController: Quick check: OSPerm=true AppOps=true`

**Success Criteria:**
- ✅ Permission dialog appears
- ✅ AppOps check completes
- ✅ No crashes

---

### Test 2: Basic Speech Recognition

**Prerequisites:** Permission and AppOps granted

**Steps:**
1. Tap microphone button
2. Wait for "Listening..." toast
3. Speak clearly: "What time is it?"
4. Wait for response

**Expected Logcat:**
```
D/MainActivity: 🎤 MICROPHONE BUTTON CLICKED
D/TapController: 🎤🎤🎤 MIC BUTTON TAPPED 🎤🎤🎤
D/TapController: 🚀 Starting listen flow...
D/TapController: ✅ All permission checks passed
D/TapController: 🎤 Starting SpeechHelper.listenOnce()
D/SpeechHelper: 🎤 Starting SpeechRecognizer...
D/SpeechHelper: ✅ onReadyForSpeech
D/SpeechHelper: ✅ onBeginningOfSpeech - user started speaking
D/SpeechHelper: onRmsChanged: -12.5 dB (audio detected)
D/SpeechHelper: ✅ onResults: text='what time is it' conf=0.92
D/TapController: ✅ SpeechHelper: onResult: text='what time is it' conf=0.92
```

**Success Criteria:**
- ✅ "Listening..." toast appears
- ✅ Speech is recognized
- ✅ App responds with current time
- ✅ No "couldn't hear you" error

---

### Test 3: Auto-Retry on Transient Error

**Steps:**
1. Tap microphone button
2. Stay silent (don't speak)
3. Wait for timeout

**Expected:**
- First attempt: ERROR_NO_MATCH or ERROR_SPEECH_TIMEOUT
- Auto-retry after 400ms
- Second attempt starts
- If still no speech: User-friendly error message

**Logcat:**
```
D/SpeechHelper: STT error 7: No match
D/SpeechHelper: Auto-retrying (attempt 1/1) after transient error
D/SpeechHelper: 🎤 Starting SpeechRecognizer...
```

**Success Criteria:**
- ✅ Auto-retry occurs for transient errors
- ✅ User sees friendly error message after retry fails
- ✅ No crash

---

### Test 4: AppOps Blocking (MIUI)

**Prerequisites:** MIUI device with AppOps blocking microphone

**Steps:**
1. Grant runtime permission
2. Block microphone in AppOps (Settings → Apps → Geetha → Permissions → Microphone → Deny)
3. Tap microphone button

**Expected:**
- Dialog appears: "⚠️ Microphone Blocked by System"
- Instructions for MIUI users
- "Open Settings" button opens app settings

**Success Criteria:**
- ✅ Dialog appears with clear instructions
- ✅ Settings open when "Open Settings" tapped
- ✅ User can enable microphone and return to app

---

### Test 5: Permission Denied

**Steps:**
1. Deny microphone permission
2. Tap microphone button
3. Tap "Don't allow" in permission dialog

**Expected:**
- Dialog appears: "Microphone permission required"
- "Open settings" button available
- User can grant permission manually

**Success Criteria:**
- ✅ Dialog appears
- ✅ Settings open when button tapped
- ✅ App handles denied permission gracefully

---

### Test 6: Interrupt TTS

**Steps:**
1. Ask a question that triggers TTS response
2. While TTS is speaking, tap microphone button
3. Speak new command

**Expected:**
- TTS stops immediately
- STT starts listening
- New command is processed

**Success Criteria:**
- ✅ TTS stops when mic button tapped
- ✅ STT starts without delay
- ✅ New command recognized

---

### Test 7: Rapid Taps

**Steps:**
1. Tap microphone button rapidly (3-4 times quickly)

**Expected:**
- Only one STT session starts
- Subsequent taps show "Already listening..." toast
- No duplicate recognizers

**Success Criteria:**
- ✅ Only one STT session active
- ✅ No crashes or errors
- ✅ User feedback shown

---

## Logcat Filters for Monitoring

### All STT-related logs:
```bash
adb logcat | grep -E "MIC BUTTON|TapController|SpeechHelper|ASR|AppOps"
```

### Permission flow:
```bash
adb logcat | grep -E "PermissionHelper|AppOps|Mic check"
```

### Errors only:
```bash
adb logcat | grep -E "error|ERROR|❌|⚠️" | grep -E "TapController|SpeechHelper|VoiceService"
```

---

## Success Indicators

### ✅ App is working correctly if:

1. **Permission flow:**
   - Dialog appears on first tap
   - AppOps check runs after permission grant
   - Settings open when needed

2. **STT recognition:**
   - "Listening..." appears
   - Speech is recognized (logcat shows `onResults`)
   - App responds correctly
   - No "couldn't hear you" errors

3. **Error handling:**
   - Transient errors trigger auto-retry
   - User-friendly error messages
   - No crashes

4. **MIUI compatibility:**
   - AppOps blocking detected
   - Clear instructions shown
   - Settings navigation works

---

## Known Issues / Limitations

1. **MIUI AppOps:** Some MIUI devices may require manual AppOps enablement even after permission grant
2. **Background recording:** Android 13+ may require additional permission for background recording (not implemented yet)
3. **Network STT:** Cloud fallback (Whisper/OpenAI) is not yet implemented (TODO)

---

## Device-Specific Notes

### MIUI (Xiaomi/Redmi/POCO)
- AppOps blocking is common
- User must enable in two places:
  1. Permissions → Microphone → Allow
  2. App permissions → Permissions → Microphone → Enable

### Stock Android
- Standard permission flow
- AppOps usually follows permission grant automatically

### Android 13+
- May require additional permissions for background recording
- Test with app in foreground first

---

## Troubleshooting

### Issue: "Couldn't hear you" still appears

**Check:**
1. Logcat for `onRmsChanged` values (should be > -30 dB when speaking)
2. AppOps status: `adb shell dumpsys appops com.geetha.geetha | grep RECORD_AUDIO`
3. Permission status: `adb shell dumpsys package com.geetha.geetha | grep RECORD_AUDIO`

**Fix:**
- Enable microphone in Settings → Apps → Geetha → Permissions
- For MIUI: Also enable in App permissions → Permissions → Microphone

### Issue: No "Listening..." toast

**Check:**
- Logcat for `SpeechHelper: onReadyForSpeech`
- If missing: Permission or AppOps issue

**Fix:**
- Grant permission and enable AppOps
- Check logcat for error messages

### Issue: App crashes on mic tap

**Check:**
- Logcat for stack trace
- Verify SpeechHelper initialized in TapController

**Fix:**
- Check TapController initialization in MainActivity
- Verify SpeechHelper is not null

---

**Last Updated**: 2025-12-10
**Status**: Ready for testing

