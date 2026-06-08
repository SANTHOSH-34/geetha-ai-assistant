# Geetha Expo Demo Script

**10 Sample Utterances to Demonstrate Full Capabilities**

## Setup Before Demo

1. **Ensure API keys are configured** in `local.properties`
2. **Enable cloud features** (Settings → Cloud Features → Enable)
3. **Grant all permissions** (Microphone, Camera, Location, Contacts, Phone)
4. **Test on real device** (not emulator) for best experience

---

## Demo Flow (10 Utterances)

### 1. Local Query - Time
**Say**: *"What time is it now?"*

**Expected**: Immediate spoken response with current time (e.g., "It's 3:45 PM")

**Demonstrates**: LocalQueryService, instant response, no network needed

---

### 2. Local Query - Battery
**Say**: *"What's my battery percentage?"*

**Expected**: Spoken battery level (e.g., "Your battery is at 78 percent")

**Demonstrates**: Device status queries, local processing

---

### 3. Cloud Query - Factual Question
**Say**: *"Who is the Prime Minister of India?"*

**Expected**: 
- "Listening..." (STT processing)
- "Working on it..." (Search + LLM processing)
- Spoken answer with source (e.g., "Narendra Modi is the Prime Minister of India. Source: [URL]")

**Demonstrates**: 
- Whisper STT (if cloud enabled) or Android STT
- Serper.dev web search
- OpenAI LLM with search context
- Source attribution

---

### 4. Weather Query
**Say**: *"What's the weather today?"*

**Expected**: 
- Location detection
- Weather API call
- Spoken weather summary (e.g., "It's 25 degrees Celsius, partly cloudy in [Location]")

**Demonstrates**: 
- LocationService (GPS)
- OpenWeatherMap integration
- Context-aware responses

---

### 5. Vision Query - Location
**Say**: *"Where am I?"*

**Expected**: 
- Camera frame capture
- Object detection + OCR
- Reverse geocoding
- Natural description (e.g., "You're at [Address]. I can see a door, a chair, and text that says 'Exit'")

**Demonstrates**: 
- VisionService (ML Kit OCR + object detection)
- LocationService (reverse geocoding)
- Multi-modal context integration

---

### 6. Vision Query - Scene Description
**Say**: *"What is in front of me?"*

**Expected**: 
- Camera frame capture
- Object detection
- Spoken description with positions (e.g., "I can see a person about 2 meters ahead, a chair to the left, and a table in the center")

**Demonstrates**: 
- VisionService object detection
- Relative position estimation
- Natural language scene description

---

### 7. Contact Query - Call
**Say**: *"Call Ravi"*

**Expected**: 
- Contact fuzzy matching
- Confirmation prompt (e.g., "Call Ravi at +91-98765-43210? Say Yes to call.")
- On "Yes": ACTION_DIAL opens dialer

**Demonstrates**: 
- ContactService (fuzzy matching with Levenshtein)
- PhoneService (confirmation before calling)
- Safety confirmation for calls

---

### 8. App Launch Query
**Say**: *"Open WhatsApp"*

**Expected**: 
- PackageManager app discovery
- App launch (or Play Store if not installed)

**Demonstrates**: 
- AppLaunchService
- PackageManager integration
- Fallback to Play Store

---

### 9. Media Query - YouTube
**Say**: *"Play Shape of You"*

**Expected**: 
- YouTube search
- Intent to YouTube app (or browser)
- Top result plays

**Demonstrates**: 
- YouTubeService
- YouTube Data API (if key provided) or intent fallback
- Media playback integration

---

### 10. Complex Query - Multi-Modal
**Say**: *"What's the weather and what can I see around me?"*

**Expected**: 
- Weather query + Vision query
- Combined response (e.g., "It's sunny, 28 degrees. You're at [Location]. I can see a park bench and trees nearby.")

**Demonstrates**: 
- Multi-intent handling
- Context aggregation
- Natural language response generation

---

## Bonus Demonstrations

### Language Switching
**Say**: *"Change language to Telugu"*

**Expected**: Subsequent TTS in Telugu

**Demonstrates**: Multi-language support, language switching

---

### Emergency Feature
**Say**: *"Emergency"* or *"Help"*

**Expected**: 
- Calls emergency contact
- Sends SMS with location
- Spoken confirmation

**Demonstrates**: Emergency handling, location sharing

---

## Demo Tips

1. **Speak clearly** and wait for "Listening..." confirmation
2. **Allow processing time** (2-8 seconds for cloud queries)
3. **Check permissions** if features don't work
4. **Use real device** for camera and location features
5. **Have contacts** in phone for call demo
6. **Ensure network** for cloud queries

---

## Troubleshooting During Demo

- **STT not working**: Check microphone permission, AppOps (MIUI)
- **No cloud responses**: Verify API keys, check network, enable cloud opt-in
- **Vision slow**: Normal (500ms-2s), runs on background thread
- **Calls fail**: Use ACTION_DIAL fallback (no permission needed)

---

**Total Demo Time**: ~5-7 minutes for all 10 utterances

