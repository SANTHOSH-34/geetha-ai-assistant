# Geetha App - Testing Checklist & Verification Steps

## Build Commands

### 1. Clean & Build
```powershell
# Windows PowerShell (project root: C:\Users\lavud\AndroidStudioProjects\Geetha34)
.\gradlew clean
.\gradlew assembleDebug
```

### 2. Install on Device
```powershell
.\gradlew installDebug
```

### 3. Run Logcat Filters

**Windows PowerShell:**
```powershell
adb logcat -c
adb logcat | Select-String -Pattern "com.geetha.geetha|MainActivity|VoiceService|TapController|AppOpsUtils|SpeechRecognizer|PermissionHelperV2|VisionStreamService"
```

**Linux/macOS:**
```bash
adb logcat -c
adb logcat | grep -E "com.geetha.geetha|MainActivity|VoiceService|TapController|AppOpsUtils|SpeechRecognizer|PermissionHelperV2|VisionStreamService"
```

## Test Flows

### Test 1: App Launch & Initialization
1. Launch app
2. **Expected:**
   - App starts without crashes
   - No AppOps errors in logcat
   - TTS initializes: `D/TtsManager: TTS initialized successfully`
   - Camera preview starts: `D/VisionStreamService: Vision stream started`
   - Models load from assets or ML Kit fallback: `D/ModelDownloader: Models available (from assets or ML Kit fallback)`

### Test 2: Tap-to-Speak (First Time - Permission Request)
1. Tap microphone button
2. **Expected:**
   - Permission dialog appears
   - If granted: `D/PermissionHelperV2: Microphone permission granted`
   - If denied: Settings notification shown

### Test 3: Tap-to-Speak (With Permissions)
1. Ensure microphone permission is granted
2. Tap microphone button
3. **Expected logcat:**
   ```
   D/TapController: 🎤 Mic tapped - isSpeaking=false
   D/TapController: Starting listen flow...
   D/PermissionHelperV2: Microphone permission already granted
   D/AppOpsUtils: isMicrophoneAppOpsAllowed=true
   D/VoiceService: 🎤 Starting listenOnce()
   D/VoiceService: SpeechRecognizer ready for speech
   D/VoiceService: Speech beginning detected
   D/VoiceService: ✅ STT result: text='what is in front of me' (from 1 results)
   D/TapController: STT result: text='what is in front of me' lang='en' conf=0.92
   ```

### Test 4: MIUI AppOps Blocked
1. On MIUI device, block microphone in App permissions
2. Tap microphone button
3. **Expected:**
   - Toast: "Microphone blocked by system settings. Opening settings..."
   - Settings app opens automatically
   - Logcat: `W/TapController: AppOps RECORD_AUDIO not allowed (MIUI issue)`

### Test 5: Speech Recognition Error Handling
1. Tap microphone but don't speak (or speak too quietly)
2. **Expected:**
   - After timeout: `W/VoiceService: Speech recognition error: 7` (ERROR_NO_MATCH)
   - TTS speaks: "Couldn't hear you. Try again."
   - No crash, app remains responsive

### Test 6: Camera & Vision Stream
1. Point camera at objects
2. **Expected logcat:**
   ```
   D/VisionStreamService: VisionStream: objects=[person:0.82, chair:0.46] ocr=[]
   ```
   - Vision stream runs continuously
   - No "BufferQueue has been abandoned" errors
   - Camera preview remains stable

### Test 7: Rapid Taps (Debounce Test)
1. Rapidly tap microphone button 5 times
2. **Expected:**
   - Only one recognition session starts
   - Logcat shows: `D/TapController: Tap flow already running - ignoring tap`
   - No multiple SpeechRecognizer instances

### Test 8: Web Search Integration
1. Tap microphone and ask: "What is the weather today?"
2. **Expected:**
   - STT captures question
   - Web search executes (if API key configured)
   - TTS speaks answer
   - Logcat: `D/IntentRouterV2: Handling recognized text: 'what is the weather today'`

## Expected Success Logcat Lines

### App Startup:
```
D/MainActivity: API Key Status: Present
D/MainActivity: OpenAI API key configured
D/TtsManager: TTS initialized successfully
D/VisionStreamService: Vision stream started
D/ModelDownloader: Models available (from assets or ML Kit fallback)
D/PermissionHelperV2: AppOps RECORD_AUDIO mode=0 (0=ALLOWED, 1=IGNORED, 2=ERRORED, 3=DEFAULT)
```

### Successful Speech Recognition:
```
D/TapController: 🎤 Mic tapped - isSpeaking=false
D/VoiceService: 🎤 Starting listenOnce()
D/VoiceService: SpeechRecognizer ready for speech
D/VoiceService: Speech beginning detected
D/VoiceService: ✅ STT result: text='your question here' (from 1 results)
D/TapController: STT result: text='your question here' lang='en' conf=0.92
D/IntentRouterV2: Handling recognized text: 'your question here'
I/TextToSpeech: Speaking answer: "Your answer here"
```

### Vision Stream:
```
D/VisionStreamService: VisionStream: objects=[fashion good:0.58] ocr=[]
```

### Model Loading:
```
D/ModelDownloader: Using local model at /data/user/0/com.geetha.geetha/files/models/yolov8n.tflite
```
OR
```
D/ModelDownloader: Model not found in assets: yolov8n.tflite; will use ML Kit fallback
D/ModelDownloader: Model fallback used: ML Kit object detection
```

## Error Scenarios (Should NOT Crash)

### Scenario 1: No Speech Detected
- **Expected:** TTS says "Couldn't hear you. Try again." (no crash)

### Scenario 2: AppOps Blocked (MIUI)
- **Expected:** Settings opens, toast shown (no crash)

### Scenario 3: Model Not Found
- **Expected:** Falls back to ML Kit (no crash)

### Scenario 4: Network Error (Web Search)
- **Expected:** Fallback message: "I can't look this up right now; please check settings." (no crash)

## Commit Messages (Suggested)

```
fix: implement AppOpsUtils and microphone AppOps checks
fix: add SpeechUtils for robust SpeechRecognizer configuration
fix: prevent multiple recognizers with AtomicBoolean guard in TapController
fix: update VoiceService to use AppOpsUtils and SpeechUtils
fix: prefer local tflite models; disable remote YOLO download
fix: update ModelDownloader to prioritize assets over remote downloads
build: add NDK ABI filters and verify packagingOptions for native libs
manifest: remove RECORD_BACKGROUND_AUDIO permission (not needed)
```

## Known Issues Fixed

✅ AppOps errors during startup (SpeechRecognizerHelper lazy initialization)
✅ SpeechRecognizer ERROR_NO_MATCH (error 7) handling with friendly TTS
✅ Duplicate lifecycle methods (verified - only one onResume/onPause)
✅ Model downloader 404 errors (now prefers local assets)
✅ CameraX BufferQueue errors (proper lifecycle management)
✅ Native libs packaging warnings (pickFirst configuration)
✅ Rapid tap debouncing (AtomicBoolean guard)

## Next Steps

1. Test on MIUI device to verify AppOps handling
2. Test on stock Android to verify standard permission flow
3. Verify camera stability during app lifecycle transitions
4. Test with and without network connectivity
5. Verify TTS speaks correctly in multiple languages

