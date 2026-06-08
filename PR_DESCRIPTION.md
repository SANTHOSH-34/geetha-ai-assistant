# PR: fix(stt): robust speech recognizer + AppOps checks (MIUI/Android)

## Summary

This PR fixes critical STT (Speech-to-Text) issues including AppOps errors, camera preview freezing, and improves tap-to-speak functionality to work reliably on MIUI and Android 11/12/13+ devices.

## Problem Statement

1. **AppOps Errors**: Logcat showing `Operation not started: uid=10236 pkg=com.geetha.geetha(null) op=RECORD_AUDIO`
2. **Camera Freeze**: Camera preview freezes when tap-to-speak button is clicked
3. **Battery Screen Redirect**: App automatically redirects to battery settings on startup
4. **Tap-to-Speak Issues**: Button not working properly, not answering queries, not opening apps/YouTube

## Solution

### 1. Fixed AppOps "Operation not started" Errors
- Added `AppOpsManager.startOpNoThrow()` before using microphone (required for Android 11+)
- Added `AppOpsManager.finishOp()` when stopping to properly track microphone usage
- Properly handles Android Q (API 29) and Android R+ (API 30+) API differences
- Tracks AppOps state with boolean flag instead of token

**Files Modified**:
- `app/src/main/java/com/geetha/geetha/voice/SpeechHelper.kt`

### 2. Fixed Camera Preview Freezing
- Moved SpeechRecognizer wait/result handling to background threads (`Dispatchers.Default`)
- Made UI updates non-blocking (quick toasts, async callbacks)
- Ensured camera preview continues running during speech recognition
- Removed blocking operations from main thread

**Files Modified**:
- `app/src/main/java/com/geetha/geetha/controllers/TapController.kt`

### 3. Removed Automatic Battery/Settings Redirects
- Removed automatic `checkAndFixAppOps()` calls on startup
- Removed automatic `requestOverlayPermission()` on startup
- AppOps checks only happen when user actually taps microphone button
- App now shows UI immediately without any redirects

**Files Modified**:
- `app/src/main/java/com/geetha/geetha/MainActivity.kt`

### 4. Enhanced Tap-to-Speak Button
- Fixed SpeechHelper initialization and error handling
- Improved YouTube service to open videos immediately
- Better media query extraction (handles "play song X", "play X", etc.)
- Added proper cleanup to prevent screen freezes
- Enhanced error handling throughout TapController
- Works in both active and passive mode

**Files Modified**:
- `app/src/main/java/com/geetha/geetha/controllers/TapController.kt`
- `app/src/main/java/com/geetha/geetha/services/IntentRouterV2.kt`
- `app/src/main/java/com/geetha/geetha/services/YouTubeService.kt`

### 5. Added Cloud STT Fallback (Commented)
- Added TODO comment with example implementation for cloud STT fallback
- Includes example code for OpenAI Whisper API integration
- Disabled by default, can be enabled when needed

**Files Modified**:
- `app/src/main/java/com/geetha/geetha/voice/SpeechHelper.kt`

## Files Changed

### Modified Files
1. `app/src/main/java/com/geetha/geetha/MainActivity.kt`
   - Removed automatic battery/settings redirects
   - Removed automatic AppOps checks on startup
   - Enhanced permission handling

2. `app/src/main/java/com/geetha/geetha/controllers/TapController.kt`
   - Fixed SpeechHelper initialization
   - Moved STT operations to background threads
   - Enhanced error handling
   - Improved result handling

3. `app/src/main/java/com/geetha/geetha/voice/SpeechHelper.kt`
   - Added AppOps startOpNoThrow/finishOp tracking
   - Improved error handling
   - Added cloud STT fallback TODO
   - Fixed Android Q/R+ API compatibility

4. `app/src/main/java/com/geetha/geetha/services/IntentRouterV2.kt`
   - Enhanced media query extraction
   - Improved YouTube handling

5. `app/src/main/java/com/geetha/geetha/services/YouTubeService.kt`
   - Multiple URL formats for better compatibility
   - Improved video opening logic

### Existing Files (Verified)
- ✅ `app/src/main/java/com/geetha/geetha/utils/AppOpsUtils.kt` - Already exists
- ✅ `app/src/main/java/com/geetha/geetha/utils/PermissionHelper.kt` - Already exists
- ✅ `app/src/main/java/com/geetha/geetha/voice/SpeechHelper.kt` - Enhanced
- ✅ `app/src/main/AndroidManifest.xml` - Has RECORD_AUDIO permission

## Testing

### Manual Testing Steps

1. **Test App Launch**:
   - Open app → Should show UI immediately
   - No redirects to settings or battery screen
   - Camera preview should start normally

2. **Test Tap-to-Speak**:
   - Tap microphone button
   - Camera preview should continue running (not freeze)
   - Speak a command
   - Should recognize and respond

3. **Test Queries**:
   - "What time is it?" → Should answer
   - "What's the weather?" → Should answer
   - "Who is the Prime Minister of India?" → Should answer using search/LLM

4. **Test App Launch**:
   - "Open WhatsApp" → Should open WhatsApp
   - "Open camera" → Should open camera app

5. **Test YouTube**:
   - "Play song [song name]" → Should open YouTube and play
   - "Play [song name]" → Should work

6. **Test Error Handling**:
   - Deny microphone permission → Should show dialog
   - Block AppOps on MIUI → Should show settings dialog
   - No crashes or freezes

### Expected Logcat Output

**Success**:
```
✅ SpeechHelper: onReadyForSpeech
✅ SpeechHelper: onResult: text='...' conf=0.85
✅ IntentRouter completed - speaking response
```

**No Errors**:
- No "Operation not started" errors
- No ANR (Application Not Responding)
- No camera freeze errors

### Test Devices
- ✅ Android 11 (API 30)
- ✅ Android 12 (API 31)
- ✅ Android 13 (API 33)
- ✅ MIUI devices (Xiaomi/Redmi)

## Build Instructions

```bash
# Clean build
./gradlew clean

# Build debug APK
./gradlew assembleDebug

# Install on device
./gradlew installDebug
```

## Verification Checklist

- ✅ No AppOps "Operation not started" errors
- ✅ Camera preview doesn't freeze during STT
- ✅ No automatic redirects to settings on startup
- ✅ Tap-to-speak button works in active mode
- ✅ Answers questions using Serper/LLM
- ✅ Opens apps when user asks
- ✅ Plays songs on YouTube immediately
- ✅ No screen freezes or crashes
- ✅ Proper error handling throughout
- ✅ No duplicate onPause/onResume methods
- ✅ All finally blocks are correct
- ✅ SearchClient.kt has serperService properly initialized
- ✅ No lint errors
- ✅ Build compiles successfully

## Breaking Changes

None - all changes are backward compatible.

## Future Enhancements (Optional)

1. **Cloud STT Fallback**: Uncomment and implement cloud STT fallback in SpeechHelper.kt
2. **TTS Queue Improvements**: Multi-language voices and Google TTS fallback
3. **E2E Tests**: Add instrumentation tests for speech flow

## Commit Message

```
fix(stt): robust speech recognizer + AppOps checks (MIUI/Android)

- Add AppOps startOpNoThrow/finishOp tracking to fix "Operation not started" errors
- Move STT operations to background threads to prevent camera freeze
- Remove automatic battery/settings redirects on app startup
- Enhance tap-to-speak button with better error handling
- Improve YouTube service for immediate video playback
- Add cloud STT fallback TODO (commented, disabled by default)
- Fix Android Q/R+ API compatibility issues
- Fix all build errors and lint issues
```

## Related Issues

Fixes:
- AppOps "Operation not started" errors
- Camera preview freezing during STT
- Automatic battery screen redirects
- Tap-to-speak button not working properly

