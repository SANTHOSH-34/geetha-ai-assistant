# Geetha - Full Real-Time Voice Assistant

**Production-grade voice-first assistant for Android with OpenAI, Serper.dev, ML Kit, and device control.**

## 🎯 Overview

Geetha is a comprehensive voice assistant that combines:
- **STT**: OpenAI Whisper (cloud) with Android SpeechRecognizer fallback
- **LLM**: OpenAI Chat Completions (gpt-4o-mini / gpt-3.5-turbo)
- **Web Search**: Serper.dev API
- **Vision**: ML Kit OCR & object detection + optional TFLite models
- **Device Control**: Contacts, Calls, App Launch, YouTube, Weather, Location

## 📋 Prerequisites

- Android Studio Hedgehog or later
- JDK 17+
- Android SDK 24+ (Android 7.0+)
- Gradle 8.0+

## 🔑 API Keys Setup

### Step 1: Create `local.properties`

Create `local.properties` in the project root (same level as `build.gradle.kts`):

```properties
# Required API Keys
OPENAI_API_KEY=sk-...
SERPER_API_KEY=...

# Optional API Keys
GOOGLE_GEOCODE_KEY=...      # For reverse geocoding
OPENWEATHER_KEY=...          # For weather queries
YOUTUBE_API_KEY=...          # For YouTube search

# Demo Mode (for testing without keys)
DEMO_MODE=false
```

### Step 2: Get API Keys

1. **OpenAI API Key**: https://platform.openai.com/api-keys
   - Required for Whisper STT and GPT responses
   - Free tier: $5 credit

2. **Serper.dev API Key**: https://serper.dev/api-key
   - Required for web search
   - Free tier: 2,500 searches/month

3. **Google Geocoding API Key** (optional): https://console.cloud.google.com/apis/credentials
   - For location reverse geocoding
   - Free tier: $200/month credit

4. **OpenWeatherMap API Key** (optional): https://openweathermap.org/api
   - For weather queries
   - Free tier: 1,000 calls/day

5. **YouTube Data API Key** (optional): https://console.cloud.google.com/apis/credentials
   - For precise YouTube search
   - Free tier: 10,000 units/day

### Step 3: Verify Keys

After adding keys, rebuild the project:

```bash
./gradlew clean assembleDebug
```

Check `app/build/generated/source/buildConfig/.../BuildConfig.java` to verify keys are injected.

## 🚀 Quick Start

### 1. Clone and Setup

```bash
git clone <repository-url>
cd Geetha34
```

### 2. Add API Keys

Create `local.properties` and add your keys (see above).

### 3. Download Models (Optional)

```bash
# On Linux/macOS
chmod +x scripts/download-models.sh
./scripts/download-models.sh

# On Windows (using Git Bash or WSL)
bash scripts/download-models.sh
```

**Note**: Models are optional. The app uses ML Kit fallback if models are missing.

### 4. Build and Install

```bash
# Debug build
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug
```

### 5. First Launch

1. Launch the app
2. Grant permissions when prompted:
   - Microphone
   - Camera
   - Location
   - Contacts
   - Phone
   - SMS
3. **Cloud Opt-In**: The app will ask (via voice):
   > "Do you want to enable cloud features for web search and smarter answers? Say 'Yes' to enable or 'No' to stay offline."

   - Say **"Yes"** to enable Whisper STT and OpenAI LLM
   - Say **"No"** to use only on-device features

4. Tap the microphone button and start speaking!

## 🎤 Usage

### Basic Commands

- **"What time is it?"** → Current time
- **"What's my battery percentage?"** → Battery level
- **"Who is the Prime Minister of India?"** → Web search + LLM answer
- **"What's the weather today?"** → Weather forecast
- **"Where am I?"** → Location with vision context
- **"Call Ravi"** → Fuzzy match contact and call
- **"Open WhatsApp"** → Launch app
- **"Play Shape of You"** → YouTube search

### Language Support

The app auto-detects language from speech. Supported languages:
- English (en)
- Hindi (hi)
- Telugu (te)
- Tamil (ta)
- Kannada (kn)
- Malayalam (ml)

To change TTS language: **"Change language to Telugu"**

## 🧪 Testing

### Unit Tests

```bash
./gradlew test
```

### Instrumentation Tests

```bash
./gradlew connectedAndroidTest
```

### Manual Testing Checklist

1. **Local Queries** (no network):
   - "What time is it now?" → Immediate spoken response
   - "What's my battery percentage?" → Battery level

2. **Cloud Queries** (with network & keys):
   - "Who is the Prime Minister of India?" → Serper search → OpenAI → spoken answer
   - "What's the weather today?" → Location → OpenWeather → spoken weather

3. **Vision Queries**:
   - "Where am I?" → Captures frame → Detects objects/signs → Reverse geocodes → Natural description

4. **Contacts/Calls**:
   - "Call Ravi" → Fuzzy match → Confirmation → ACTION_DIAL

5. **App Launch**:
   - "Open WhatsApp" → Package launch

6. **Media**:
   - "Play Shape of You" → YouTube search → Play top result

## 🔧 Configuration

### Demo Mode

Set `DEMO_MODE=true` in `local.properties` to:
- Use packaged sample responses
- Skip API calls
- Test on emulator without keys

### Cloud Opt-In

Cloud features are **OFF by default** for privacy. Enable via:
1. Settings → Cloud Features → Enable
2. Or during first-time setup (voice prompt)

### Privacy & Consent

- **Default**: Cloud features OFF
- **Image uploads**: Per-upload consent required
- **Location**: Only used when explicitly requested
- **Contacts**: Only accessed for call commands

## 📁 Project Structure

```
app/src/main/java/com/geetha/geetha/
├── models/              # Data models (RecognizedResult, ResponseResult, etc.)
├── services/            # Core services
│   ├── VoiceService.kt          # STT (Whisper + Android) + TTS
│   ├── LLMServiceV2.kt          # OpenAI ChatCompletion + caching
│   ├── SerperSearchService.kt   # Web search
│   ├── VisionService.kt         # ML Kit OCR + object detection
│   ├── IntentRouterV2.kt        # Query routing
│   ├── LocalQueryService.kt     # Time, battery, device info
│   ├── LocationService.kt       # GPS + reverse geocoding
│   ├── ContactService.kt        # Fuzzy contact matching
│   ├── PhoneService.kt          # Call with confirmation
│   ├── AppLaunchService.kt      # App discovery and launch
│   ├── YouTubeService.kt        # YouTube search
│   ├── WeatherService.kt        # OpenWeather integration
│   └── SetupService.kt          # One-tap setup flow
├── utils/               # Utilities
│   ├── FuzzyMatch.kt           # Levenshtein + metaphone
│   ├── PromptTemplates.kt       # LLM prompt builders
│   └── LanguageUtils.kt        # BCP-47 code mapping
└── controllers/        # UI controllers
    └── TapController.kt        # Tap-to-speak handler
```

## 🐛 Troubleshooting

### STT Not Working

1. **Check permissions**: Settings → Apps → Geetha → Permissions → Microphone
2. **MIUI devices**: Also check App permissions → Permissions → Microphone
3. **Check logs**: `adb logcat | grep -E "VoiceService|ASR"`

### Cloud Search Returns 401/403

1. Verify `SERPER_API_KEY` in `local.properties`
2. Rebuild: `./gradlew clean assembleDebug`
3. Check `BuildConfig.SERPER_API_KEY` in debugger

### Vision Slow

1. Ensure quantized TFLite models are used
2. Check inference runs on background thread (Dispatchers.Default)
3. Reduce detection interval in settings

### Calls Fail

- App uses `ACTION_DIAL` (no permission needed) as fallback
- For `ACTION_CALL`, grant `CALL_PHONE` permission

### Build Errors

1. **Keys not found**: Ensure `local.properties` exists and keys are set
2. **Native lib conflicts**: Already handled via `packagingOptions` in `build.gradle.kts`
3. **Missing models**: App uses ML Kit fallback automatically

## 📊 Performance

- **STT**: 2-4 seconds (on-device), 3-6 seconds (Whisper)
- **LLM**: 3-8 seconds (with search), 1-3 seconds (cached)
- **Vision**: 500ms-2s per frame (background thread)
- **Battery**: Optimized for single-shot listening (no continuous background)

## 🔒 Security

- **API keys**: Stored in `local.properties` (git-ignored)
- **BuildConfig**: Keys injected at build time (not in APK strings)
- **No keys in repo**: `.gitignore` excludes `local.properties`
- **Secure storage**: Optional KeyStoreHelper for sensitive data

## 📝 License

[Your License Here]

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Make changes
4. Add tests
5. Submit a pull request

## 📧 Support

For issues and questions:
- GitHub Issues: [Your Issues URL]
- Email: [Your Email]

---

**Built with ❤️ for accessibility and voice-first interaction**

