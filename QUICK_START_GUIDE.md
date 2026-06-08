# Geetha Quick Start Guide

## 🚀 Get Started in 5 Minutes

### Step 1: Add API Keys (2 minutes)

Create `local.properties` in project root:

```properties
OPENAI_API_KEY=sk-your-key-here
SERPER_API_KEY=your-serper-key-here
```

**Get keys:**
- OpenAI: https://platform.openai.com/api-keys (Free: $5 credit)
- Serper: https://serper.dev/api-key (Free: 2,500 searches/month)

### Step 2: Build (1 minute)

```bash
./gradlew assembleDebug
```

### Step 3: Install (1 minute)

```bash
./gradlew installDebug
```

### Step 4: Launch & Setup (1 minute)

1. Open app
2. Grant permissions (microphone, camera, location, contacts)
3. Say **"Yes"** when asked about cloud features
4. Tap microphone button and speak!

---

## 🎤 Try These Commands

- **"What time is it?"** → Time
- **"What's my battery?"** → Battery level
- **"Who is the Prime Minister of India?"** → Web search + AI answer
- **"What's the weather?"** → Weather forecast
- **"Where am I?"** → Location with vision
- **"Call [Name]"** → Fuzzy match and call
- **"Open WhatsApp"** → Launch app
- **"Play [Song]"** → YouTube search

---

## 📖 Full Documentation

- **README_MASTER.md** - Complete setup and configuration
- **EXPO_DEMO_SCRIPT.md** - 10 demo utterances
- **MASTER_IMPLEMENTATION_COMPLETE.md** - Implementation details

---

## ⚡ Troubleshooting

**STT not working?**
- Check microphone permission
- MIUI: Also check App permissions → Permissions → Microphone

**No cloud responses?**
- Verify API keys in `local.properties`
- Rebuild: `./gradlew clean assembleDebug`
- Enable cloud features in Settings

**Build errors?**
- Ensure `local.properties` exists
- Check JDK 17+ installed

---

**That's it! You're ready to use Geetha! 🎉**

