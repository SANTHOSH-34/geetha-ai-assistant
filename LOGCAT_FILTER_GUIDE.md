# How to See App Logs in Logcat 🔍

## The Problem
The logcat you shared only shows **system errors**, not **app logs**. This is because Logcat needs to be filtered to show your app's logs.

## Solution: Filter Logcat

### Step 1: Open Logcat in Android Studio
1. Open Android Studio
2. Click **View** → **Tool Windows** → **Logcat** (or bottom panel)

### Step 2: Filter by Package Name
In the Logcat filter box, type:
```
package:com.geetha.geetha
```

### Step 3: Filter by Log Tags (Better)
For more specific logs, use these filters:

**To see API key loading:**
```
tag:ApiKeyHelper
```

**To see LLM processing:**
```
tag:LLMService
```

**To see Google Search:**
```
tag:WebSearchService
```

**To see query routing:**
```
tag:IntentRouter
```

**To see voice recognition:**
```
tag:VoiceService
```

**To see main activity:**
```
tag:MainActivity
```

### Step 4: See ALL App Logs
To see everything from your app:
```
package:com.geetha.geetha | tag:ApiKeyHelper | tag:LLMService | tag:WebSearchService | tag:IntentRouter | tag:VoiceService | tag:MainActivity
```

## What to Look For

### ✅ Good Signs (Working):
```
MainActivity: 🎤 TAP TO SPEAK - Starting...
MainActivity: ✅ Speech recognized: 'who is the prime minister'
IntentRouter: Routing query: 'who is the prime minister'
ApiKeyHelper: ✅ Using OpenAI key from Settings (length: 51)
LLMService: ✅ SUCCESS! Got answer from OpenAI
MainActivity: ✅ Complete! Response spoken to user
```

### ❌ Bad Signs (Not Working):
```
MainActivity: ❌ No speech detected
ApiKeyHelper: ❌ No OpenAI key found
LLMService: OpenAI API ERROR: Code: 401
WebSearchService: ❌ Google Search API ERROR: Code: 403
```

## Quick Test

1. **Open Logcat** in Android Studio
2. **Set filter**: `package:com.geetha.geetha`
3. **Clear logcat** (trash icon)
4. **Tap "Tap to Speak"** button in app
5. **Ask a question**: "Who is the Prime Minister of India?"
6. **Watch Logcat** - you should see logs like:
   - `MainActivity: 🎤 TAP TO SPEAK - Starting...`
   - `MainActivity: ✅ Speech recognized: ...`
   - `IntentRouter: Routing query: ...`
   - `LLMService: === askWithSearch CALLED ===`
   - etc.

## If You Don't See Any Logs

1. **Make sure app is running** - Check device/emulator
2. **Check log level** - Should be "Verbose" or "Debug"
3. **Check filter** - Make sure it's not too restrictive
4. **Restart Logcat** - Sometimes it needs a refresh

## Share the Right Logs

When asking for help, share logs that show:
- `MainActivity` logs (shows if speech recognition works)
- `IntentRouter` logs (shows if query is routed)
- `ApiKeyHelper` logs (shows if keys are loaded)
- `LLMService` logs (shows if API is called)
- `WebSearchService` logs (shows if search works)

**Don't share**: System errors (VerityUtils, NotificationService, etc.) - those are normal and not related to your app.

## Example: What Good Logs Look Like

```
2025-12-09 18:42:45.123  MainActivity: 🎤 TAP TO SPEAK - Starting...
2025-12-09 18:42:45.234  MainActivity: Calling voiceService.listenOnce()...
2025-12-09 18:42:48.456  MainActivity: ✅ Speech recognized: 'who is the prime minister' (lang: en, confidence: 0.95)
2025-12-09 18:42:48.457  IntentRouter: Routing query: 'who is the prime minister'
2025-12-09 18:42:48.458  IntentRouter: Detected WEB_QUERY, routing to LLMService
2025-12-09 18:42:48.459  LLMService: === askWithSearch CALLED ===
2025-12-09 18:42:48.460  ApiKeyHelper: ✅ Using OpenAI key from Settings (length: 51, starts: sk-proj)
2025-12-09 18:42:48.461  LLMService: API Keys Status:
2025-12-09 18:42:48.462  LLMService:   OpenAI: ✅ Present (length: 51, starts: sk-proj)
2025-12-09 18:42:48.463  WebSearchService: ✅ Using Google Search API...
2025-12-09 18:42:49.123  WebSearchService: ✅ Google search completed in 234ms
2025-12-09 18:42:49.124  LLMService: Calling OpenAI API with model: gpt-4o-mini
2025-12-09 18:42:50.456  LLMService: ✅ SUCCESS! Got answer from OpenAI
2025-12-09 18:42:50.457  MainActivity: ✅ Complete! Response spoken to user
```

**This shows the complete flow working!** ✅

