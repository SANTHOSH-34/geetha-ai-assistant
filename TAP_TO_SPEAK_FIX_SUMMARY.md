# Tap-to-Speak Fix Summary

## Files Created/Modified

### 1. Created: `app/src/main/java/com/geetha/geetha/controllers/TapController.kt`
- Central controller for tap-to-speak button behavior
- Handles interrupt logic (stops TTS when tapped)
- Manages permission checks via PermissionHelperV2
- Routes STT results to IntentRouterV2
- Handles TTS response speaking

### 2. Modified: `app/src/main/java/com/geetha/geetha/utils/PermissionHelperV2.kt`
- Added `ensureMicPermission()` method
- Shows TTS prompt and requests permission if needed
- Returns true/false based on permission grant status
- Handles permanently denied permissions with settings notification

### 3. Modified: `app/src/main/java/com/geetha/geetha/services/VoiceService.kt`
- Added `playBeep()` method (safe no-op for now)
- Added `friendlyErrorText()` method for STT failures
- `listenOnce()` already has robust permission checks and Whisper/Android STT fallback

### 4. Modified: `app/src/main/java/com/geetha/geetha/services/IntentRouterV2.kt`
- Added `handleRecognizedText()` method
- Captures vision and location context automatically
- Routes to appropriate handler and returns ResponseResult
- Added imports for VisionService and VisionStreamService

### 5. Modified: `app/src/main/java/com/geetha/geetha/MainActivity.kt`
- Added `permissionHelperV2: PermissionHelperV2` field
- Added `tapController: TapController?` field
- Added `appScope: CoroutineScope` for TapController
- Initialize TapController in `initializeComponents()`
- Wire microphone button to `tapController.onMicButtonTap()`
- Clean up in `onDestroy()` (cancel appScope and tapController)

### 6. Created: `app/src/main/java/com/geetha/geetha/debug/ListenDebugger.kt`
- Debug helper for testing tap-to-speak flows
- Run smoke tests programmatically
- DEBUG only - not for production

## Key Features Implemented

### ✅ Tap-to-Speak Interrupt
- When TTS is speaking and user taps mic button:
  1. Immediately stops TTS playback
  2. Cancels current job
  3. Waits 250ms for TTS to fully stop
  4. Starts listening immediately

### ✅ Permission Handling
- Checks microphone permission before starting STT
- Shows TTS prompt if permission needed
- Shows settings notification if permanently denied
- Uses PermissionHelperV2 for async permission requests

### ✅ STT Pipeline
- VoiceService.listenOnce() supports:
  - Whisper (cloud) if API key available and cloudOptIn=true
  - Android SpeechRecognizer fallback
  - Auto language detection
  - Robust error handling

### ✅ IntentRouter Integration
- handleRecognizedText() automatically:
  - Captures vision context (if available)
  - Gets location context
  - Routes to appropriate handler
  - Returns ResponseResult with text and langCode

### ✅ TTS Response
- TapController speaks the response via VoiceService
- Uses interruptible TTS
- Sets isSpeaking flag for interrupt detection

## Flow Diagram

```
User taps mic button
    ↓
TapController.onMicButtonTap()
    ↓
Check if TTS speaking → interrupt if yes
    ↓
Check microphone permission → request if needed
    ↓
Play haptic feedback + beep
    ↓
VoiceService.listenOnce() → STT (Whisper or Android)
    ↓
IntentRouterV2.handleRecognizedText()
    ↓
Capture vision/location context
    ↓
Route to appropriate handler (local/vision/LLM/etc)
    ↓
VoiceService.speak(response) → TTS output
```

## Testing

### Build
```bash
./gradlew clean assembleDebug --no-daemon
```

### Runtime Logs
Filter for key components:
```bash
adb logcat -d | grep -E "TapController|VoiceService|IntentRouter|VisionStream"
```

### Smoke Tests
Use ListenDebugger in debug mode:
```kotlin
val debugger = ListenDebugger(tapController)
lifecycleScope.launch {
    debugger.runSmokeTests()
}
```

## Notes

- All TTS is interruptible by default
- Permission requests are async and non-blocking
- Vision context is captured on-demand (not continuously)
- Location context uses last known location (cached)
- All operations are cancellable via coroutines

