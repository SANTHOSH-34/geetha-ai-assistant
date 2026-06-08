# Geetha App - Testing Guide

## 🚀 Quick Start

### 1. Build & Install
```bash
# Clean and build
./gradlew clean assembleDebug

# Install on connected device
./gradlew installDebug

# Or use ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 2. Launch App
```bash
adb shell am start -n com.geetha.geetha/.MainActivity
```

### 3. Monitor Logs
```bash
# Filter for Geetha logs
adb logcat | grep -E "com.geetha.geetha|ASR-DIAG|VoiceService|TapController|SearchClient|IntentRouterV2"

# Or use Android Studio Logcat with filter: "package:mine"
```

---

## ✅ Test Checklist

### Permissions & AppOps
- [ ] **On app launch**: Permission dialog appears
- [ ] **Tap "Grant All"**: All permissions granted
- [ ] **MIUI devices**: AppOps check passes (check logcat: `AppOps check: mode=0`)
- [ ] **If blocked**: Settings dialog appears with instructions

**Expected logcat:**
```
D/MainActivity: 🔐 Requesting ALL permissions
D/PermissionManager: All permissions granted
D/AppOpsUtils: AppOps check: mode=0 (ALLOWED)
```

---

### Speech-to-Text (STT)

#### Test 1: Basic STT
1. Tap microphone button
2. Speak: "What time is it?"
3. **Expected**: 
   - Logcat shows: `ASR-DIAG: onReadyForSpeech`, `onRmsChanged: X.X dB`, `onBeginningOfSpeech`, `onResults: text='what time is it'`
   - App responds with current time

**Expected logcat:**
```
D/ASR-DIAG: 🎤 Starting SpeechRecognizer
D/ASR-DIAG: ✅ onReadyForSpeech called
D/ASR-DIAG: onRmsChanged: -15.3 dB (audio detected)
D/ASR-DIAG: ✅ onBeginningOfSpeech - user started speaking
D/ASR-DIAG: ✅ onResults: text='what time is it' conf=0.92
```

#### Test 2: Error Handling
1. Tap microphone button
2. Stay silent (don't speak)
3. **Expected**: After 8 seconds, `ERROR_SPEECH_TIMEOUT` or `ERROR_NO_MATCH`
4. **After 3 consecutive failures**: Fallback dialog appears

**Expected logcat:**
```
W/ASR-DIAG: ⚠️ Watchdog: No results within 8000ms
W/ASR-DIAG: onError: code=7 (ERROR_NO_MATCH)
W/ASR-DIAG: ERROR_NO_MATCH count: 3/3
W/ASR-DIAG: ⚠️ Multiple consecutive ERROR_NO_MATCH - suggest fallback
```

---

### Web Search + Answer

#### Test 1: Basic Search
1. Tap microphone
2. Say: "Who is the Prime Minister of India?"
3. **Expected**:
   - SearchClient searches via Serper.dev
   - Returns concise answer (max 50 words)
   - App speaks answer via TTS

**Expected logcat:**
```
D/SearchClient: Searching and answering: 'Who is the Prime Minister of India?'
D/SerperSearchService: Searching for: 'Who is the Prime Minister of India?'
D/SearchClient: Found 3 search results
D/SearchClient: Generated answer: [concise answer text]
```

#### Test 2: Fallback (No API Key)
1. Remove `SERPER_API_KEY` from `local.properties`
2. Rebuild and test same query
3. **Expected**: Error message: "Search API key not configured"

---

### Weather Integration

#### Test 1: Current Weather
1. Grant location permission
2. Tap microphone
3. Say: "What's the weather today?"
4. **Expected**:
   - WeatherClient fetches from OpenWeatherMap
   - Returns weather summary
   - App speaks: "In [location], it's X degrees Celsius. [description]. Humidity is X percent."

**Expected logcat:**
```
D/WeatherClient: Fetching weather for lat=X, lon=Y
D/WeatherClient: Weather fetched: temperature=X, description=Y
```

#### Test 2: No API Key
1. Remove `OPENWEATHER_KEY` from `local.properties`
2. Rebuild and test
3. **Expected**: "Weather service not configured"

---

### App Launching

#### Test 1: Launch Installed App
1. Tap microphone
2. Say: "Open YouTube"
3. **Expected**: YouTube app opens

**Expected logcat:**
```
D/SystemActionHandler: Opened app: com.google.android.youtube
```

#### Test 2: App Not Installed
1. Say: "Open Calculator" (if not installed)
2. **Expected**: Play Store opens for calculator app

---

### Navigation

#### Test 1: Navigate to Address
1. Grant location permission
2. Tap microphone
3. Say: "Navigate to Taj Mahal"
4. **Expected**:
   - GeoNavManager geocodes address
   - Google Maps navigation opens

**Expected logcat:**
```
D/GeoNavManager: Geocoding address: Taj Mahal
D/GeoNavManager: Geocoded: lat=X, lng=Y
D/GeoNavManager: Opened Google Maps navigation to X,Y
```

---

### Diagnostics

#### Generate Diagnostics Report
1. In app, trigger diagnostics (if button/gesture added)
2. Or via code: `DiagnosticsHelper(context).saveDiagnosticsToFile()`
3. **Expected**: File saved to `getExternalFilesDir(null)/geetha_diagnostic.txt`

**Check file:**
```bash
adb shell run-as com.geetha.geetha cat /data/data/com.geetha.geetha/files/geetha_diagnostic.txt
```

**Expected content:**
```
═══════════════════════════════════════
Geetha Diagnostics Report
Generated: 2025-12-10 22:00:00
═══════════════════════════════════════

📱 Device Information:
  Manufacturer: Xiaomi
  Model: Redmi Note 10
  Android Version: 13 (API 33)

🔐 Permissions:
  CAMERA: ✅
  RECORD_AUDIO: ✅
  ACCESS_FINE_LOCATION: ✅
  ...
  AppOps: ✅

🔑 API Keys Status:
  OpenAI: ✅ Present
  Serper: ✅ Present
  ...
```

---

## 🐛 Troubleshooting

### Issue: "Microphone blocked by system"
**Solution:**
1. Check logcat: `AppOps check: mode=1` (IGNORED) or `mode=2` (ERRORED)
2. Open app settings: Settings → Apps → Geetha → Permissions → Microphone → Allow
3. Also check: App permissions → Permissions → Microphone → Enable
4. Return to app and try again

### Issue: "Search API key not configured"
**Solution:**
1. Add to `local.properties`:
   ```properties
   SERPER_API_KEY=your_key_here
   ```
2. Rebuild: `./gradlew clean assembleDebug`

### Issue: STT not working (no audio detected)
**Check logcat:**
- `onRmsChanged` values should be > -30 dB when speaking
- If always 0.0 or < -50 dB: microphone not receiving audio
- Check: Permissions, AppOps, audio focus conflicts

### Issue: Build fails with "Unable to strip libraries"
**Solution:**
Already fixed in `build.gradle.kts`:
- `jniLibs { useLegacyPackaging = true }`
- `pickFirsts` for ML Kit libraries
- `ndk { abiFilters }` configured

---

## 📊 Expected Logcat Patterns

### Successful STT Flow
```
D/ASR-DIAG: 🎤 Starting SpeechRecognizer
D/ASR-DIAG: ✅ onReadyForSpeech called
D/ASR-DIAG: onRmsChanged: -12.5 dB (audio detected)
D/ASR-DIAG: ✅ onBeginningOfSpeech
D/ASR-DIAG: ✅ onResults: text='...' conf=0.92
D/TapController: STT result: text='...' lang='en' conf=0.92
D/IntentRouterV2: 📥 Handling recognized text: '...'
D/IntentRouterV2: ✅ Response: '...'
```

### Web Search Flow
```
D/IntentRouterV2: Routing query: 'who is...' (lang: en)
D/SearchClient: Searching and answering: 'who is...'
D/SerperSearchService: Searching for: 'who is...'
D/SerperSearchService: Search successful: 3 results
D/SearchClient: Generated answer: [answer text]
D/IntentRouterV2: ✅ Response: '[answer text]'
```

---

## ✅ Success Criteria

- [ ] App builds without errors
- [ ] All permissions granted on first launch
- [ ] STT works (onReadyForSpeech → onRmsChanged → onResults)
- [ ] Web search returns answers
- [ ] Weather service works (if API key configured)
- [ ] App launching works
- [ ] Navigation opens Google Maps
- [ ] Diagnostics report generated successfully

---

**Last Updated**: 2025-12-10
**Build Status**: ✅ Successful

