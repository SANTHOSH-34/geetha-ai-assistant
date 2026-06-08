# Verification Steps - Geetha App

## Quick Verification

### 1. Build Verification
```bash
./gradlew clean assembleDebug --no-daemon
```
**Expected**: BUILD SUCCESS with no compilation errors

### 2. Runtime Log Verification

After installing and running the app, check logs:
```bash
adb logcat -d | grep -E "TapController|VoiceService|IntentRouter|VisionStream"
```

**Expected Log Sequence** (when tapping mic):
```
TapController: 🎤 Mic tapped - isSpeaking=false
TapController: Starting listenOnce()
VoiceService: 🎤 Starting listenOnce() preferredLang=null cloudOptIn=true
VoiceService: ✅ SpeechRecognizer result: text='what is the time' lang='en' conf=0.95
TapController: STT result: text='what is the time' lang='en' conf=0.95
TapController: Routing to IntentRouter: 'what is the time'
IntentRouterV2: 📥 Handling recognized text: 'what is the time'
IntentRouterV2: Routing query: 'what is the time' (lang: en)
IntentRouterV2: ✅ Response: 'The current time is...'
TapController: ✅ IntentRouter completed - speaking response
VoiceService: 🔊 TTS speak start locale=en_US langTag=en
VoiceService: TTS speak completed, state=IDLE
```

### 3. Vision Detection Verification

**Expected Logs**:
```
VisionStreamService: Vision stream started
VisionStreamService: VisionStream: objects=[person:0.88, tree:0.46] ocr=[EXIT, STOP]
IntentRouterV2: Using VisionStreamService for vision context
```

### 4. TTS Interrupt Verification

1. Ask a question that triggers long TTS response
2. While TTS is speaking, tap mic button
3. **Expected**: TTS stops immediately, listening starts

**Expected Logs**:
```
TapController: 🎤 Mic tapped - isSpeaking=true
TapController: Interrupting TTS
VoiceService: Stopping TTS: state=SPEAKING
VoiceService: TTS stopped and job cancelled
TapController: Starting listenOnce()
```

## Feature Checklist

- [ ] Tap mic button → STT starts within 500ms
- [ ] Speak command → Recognized correctly
- [ ] Response spoken via TTS
- [ ] Tap during TTS → Interrupts and starts listening
- [ ] Vision queries work ("What is in front of me?")
- [ ] OCR queries work ("Read this text")
- [ ] Location queries work ("Where am I?")
- [ ] Local queries work (time, battery, weather)
- [ ] LLM queries work (general questions)

## Troubleshooting

### If STT doesn't start:
- Check microphone permission: `adb shell dumpsys package com.geetha.geetha | grep permission`
- Check logs for permission errors

### If TTS doesn't interrupt:
- Check `isSpeaking` flag in logs
- Verify `voiceService.stopSpeaking()` is called

### If Vision doesn't work:
- Check camera permission
- Verify VisionStreamService started: Look for "Vision stream started" log
- Check if ImageAnalysis is bound to camera

### If responses aren't spoken:
- Check IntentRouter logs for response
- Verify TapController speaks response after IntentRouter completes

