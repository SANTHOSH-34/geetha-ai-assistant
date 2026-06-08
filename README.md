# Geetha - Voice-First Smart Assistant for Visually Impaired Users

Geetha is a production-grade Android voice assistant designed to help visually impaired users navigate the world independently. It combines on-device ML, cloud AI, and comprehensive device control in a voice-first interface.

## Features

### Core Capabilities
- **Multilingual Voice I/O**: Supports English, Hindi, Telugu, Tamil, Kannada, Malayalam, and more
- **Smart Intent Routing**: Automatically routes queries to appropriate services
- **Vision Awareness**: On-device OCR and object detection using ML Kit
- **Web Search & LLM**: Real-time web search with OpenAI GPT-4o-mini for intelligent answers
- **Device Control**: Make calls, send SMS, launch apps, play media
- **Location Services**: Get current location and weather information
- **Privacy-First**: Cloud features opt-in by default, all data stays local unless explicitly enabled

### Voice Commands Examples
- "What time is it?" → Local query
- "What's my battery percentage?" → Device status
- "Who is the Prime Minister of India?" → Web search + LLM
- "What do you see?" → Vision analysis
- "Call John" → Contact lookup + phone call
- "Open WhatsApp" → App launch
- "Play song XYZ on YouTube" → Media playback
- "What's the weather?" → Weather service
- "Navigate to Central Park" → Maps integration

## Setup Instructions

### Prerequisites
- Android Studio Arctic Fox or later
- Android SDK 24+ (Android 7.0+)
- Gradle 7.0+
- Kotlin 1.7+

### API Keys Configuration

1. Create `local.properties` in the project root:
```properties
# Required for cloud features (optional - app works offline)
OPENAI_API_KEY=sk-...
SERPER_API_KEY=your_serper_key_here

# Optional services
OPENWEATHER_KEY=your_openweather_key_here
GOOGLE_GEOCODE_KEY=your_google_geocode_key_here
YOUTUBE_API_KEY=your_youtube_api_key_here

# Demo mode (for testing without API keys)
DEMO_MODE=false
```

2. Get API Keys:
   - **OpenAI**: https://platform.openai.com/api-keys
   - **Serper.dev**: https://serper.dev (free tier available)
   - **OpenWeather**: https://openweathermap.org/api
   - **Google Geocoding**: https://console.cloud.google.com/apis/library/geocoding-backend.googleapis.com
   - **YouTube Data API**: https://console.cloud.google.com/apis/library/youtube.googleapis.com

### Build Configuration

The app reads API keys from `local.properties` and injects them as `BuildConfig` fields at build time. No secrets are committed to the repository.

### Permissions

The app requests the following permissions at runtime:
- `RECORD_AUDIO` - For voice input
- `CAMERA` - For vision features
- `ACCESS_FINE_LOCATION` - For location and weather
- `READ_CONTACTS` - For contact-based calling
- `CALL_PHONE` - For making calls
- `SEND_SMS` - For emergency messages
- `WRITE_EXTERNAL_STORAGE` - For history and logs

All permissions are requested with voice-guided explanations during first launch.

### First Launch Setup

On first launch, Geetha will:
1. Guide you through permission requests with spoken explanations
2. Ask for cloud feature consent (opt-in)
3. Download offline ML models (if cloud disabled)
4. Complete setup and be ready to use

## Architecture

### Service-Oriented Design

```
MainActivity
├── VoiceService (STT/TTS)
├── IntentRouterV2 (Query routing)
├── LLMServiceV2 (OpenAI + Serper)
├── VisionService (ML Kit OCR + Object Detection)
├── LocalQueryService (Time, Battery, Device Status)
├── LocationService (Fused Location + Geocoding)
├── ContactService (Fuzzy matching)
├── PhoneService (Calls + SMS)
├── AppLaunchService (App discovery + launch)
├── YouTubeService (Media playback)
├── WeatherService (OpenWeather API)
├── HistoryService (Snapshots + playback)
├── SetupService (One-tap setup flow)
└── PermissionHelper (Voice-guided permissions)
```

### Key Components

- **VoiceService**: Handles speech recognition (Whisper cloud + Android STT fallback) and TTS
- **IntentRouterV2**: Routes queries to appropriate services based on intent detection
- **LLMServiceV2**: Orchestrates web search and OpenAI ChatCompletion with context
- **VisionService**: On-device OCR and object detection using ML Kit
- **HistoryService**: Stores query/answer snapshots with images and metadata

## Development

### Running the App

```bash
# Clone repository
git clone <repository-url>
cd Geetha34

# Add API keys to local.properties
# (see Setup Instructions above)

# Build and run
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Running Tests

```bash
# Unit tests
./gradlew test

# Instrumented tests (requires device/emulator)
./gradlew connectedAndroidTest
```

### Model Downloads

```bash
# Download ML models (if not using cloud)
chmod +x download-models.sh
./download-models.sh
```

## Privacy & Security

- **Default Privacy**: Cloud features (OpenAI, Serper, image uploads) are OFF by default
- **Explicit Consent**: Users must verbally opt-in to cloud features
- **Local-First**: All ML processing happens on-device when possible
- **No Auto-Upload**: Logs and history stay on device (export option available)
- **API Key Security**: Keys injected at build time, never committed to repository

## Error Handling

The app includes comprehensive error handling:
- **Network Failures**: Graceful fallback to offline mode
- **API Errors**: Specific error messages with resolution steps
- **Permission Denials**: Voice-guided instructions to enable manually
- **STT Failures**: Automatic fallback to Android SpeechRecognizer
- **Vision Errors**: Graceful degradation with helpful messages

## Performance

- **Off-UI Thread**: All heavy ML/IO operations run on background threads
- **Coroutines**: Kotlin Coroutines for async operations
- **Caching**: LLM responses cached for 6 hours
- **Rate Limiting**: API calls limited to prevent quota exhaustion
- **Timeouts**: All network calls have 10s connect, 15s read timeouts

## Testing

### Unit Tests
- `IntentRouterV2Test.kt` - Intent detection and routing
- `LocalQueryServiceTest.kt` - Local query handlers
- `FuzzyMatchTest.kt` - Contact/app name matching
- `LLMServiceV2Test.kt` - LLM integration (mocked)
- `ScenePromptBuilderTest.kt` - Scene prompt building

### Integration Tests
- `VoiceServiceTest.kt` - STT/TTS functionality
- `PermissionHelperTest.kt` - Permission flow
- `SetupServiceTest.kt` - First launch setup

### Manual Testing Checklist
- [ ] Local queries work offline
- [ ] Cloud features work with valid keys
- [ ] Vision queries provide scene descriptions
- [ ] **"What is in front of me?" returns object-level description**
- [ ] **"Read this text" reads OCR text aloud**
- [ ] **"Where am I?" returns human-readable address + scene**
- [ ] **Multilingual STT detects Telugu, Hindi, English correctly**
- [ ] **TTS speaks in detected language**
- [ ] **Tap-to-speak interrupts TTS when speaking**
- [ ] Contact/call features work
- [ ] App launch/YouTube work
- [ ] Permissions are handled gracefully
- [ ] Privacy respected (cloud opt-in)
- [ ] No unhandled exceptions

### Vision Testing
```bash
# Run demo vision tests (DEBUG builds only)
# The app will automatically run DemoVisionRunner on first launch in DEBUG mode
# Or call DemoVisionRunner.runDemoTests(visionService) manually
```

### Logcat Monitoring
```bash
# Monitor vision detection
adb logcat -d | grep -E "VisionService|Detected:"

# Monitor STT language detection
adb logcat -d | grep -E "VoiceService|Detected language:"

# Monitor LLM prompts and responses
adb logcat -d | grep -E "LLMService|askWithPrompt|OpenAI response"

# Monitor intent routing
adb logcat -d | grep -E "IntentRouter|Routing query:"

# Full debug log
adb logcat -d | grep -E "VisionService|VoiceService|IntentRouter|LLMService"
```

### Sample Test Queries

**Telugu:**
- Input: "నేను ఎదుట ఉన్నది ఏమిటి?"
- Expected: Natural Telugu description of scene

**Hindi:**
- Input: "मेरे सामने क्या है?"
- Expected: Natural Hindi description

**English:**
- Input: "What is in front of me?"
- Expected: "There is a tree in front of you, slightly to your left, about 2 meters away."

**Location:**
- Input: "Where am I?"
- Expected: Human-readable address + scene description

**Read Text:**
- Input: "Read this text" (while pointing at text)
- Expected: OCR text read aloud naturally

## CI/CD

GitHub Actions workflow (`.github/workflows/android.yml`):
- Runs on every push/PR
- Builds release APK
- Runs unit tests (skips cloud tests if keys absent)
- Uploads artifacts

## Troubleshooting

### "API key error"
- Check `local.properties` has correct keys
- Verify keys are valid and have quota
- Rebuild app after adding keys

### "Permission denied"
- Go to Settings → Apps → Geetha → Permissions
- Enable required permissions manually
- Or run setup flow again

### "Model download failed"
- Check internet connection
- Verify model URLs are accessible
- Run `download-models.sh` manually

### "Speech recognition not working"
- Check microphone permission
- Try Android STT fallback (disable cloud)
- Check device supports speech recognition

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make changes with tests
4. Submit a pull request

## License

[Your License Here]

## Acknowledgments

- ML Kit for on-device vision processing
- OpenAI for LLM capabilities
- Serper.dev for web search
- Android Speech Recognition API
