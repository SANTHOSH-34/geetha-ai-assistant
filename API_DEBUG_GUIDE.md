# API Keys Debugging Guide 🔍

## What I Fixed

### 1. ✅ Enhanced API Key Validation
- **Better key checking**: Now trims whitespace and checks for placeholder values
- **Detailed logging**: Shows exactly what keys are being loaded
- **Clear error messages**: Shows first few characters of keys for debugging

### 2. ✅ Comprehensive Logging
Added detailed logging at every step:
- **API Key Loading**: Shows which keys are found and their lengths
- **API Calls**: Logs request URLs, response codes, and timing
- **Success/Failure**: Clear indicators (✅/❌) for easy scanning
- **Error Details**: Full error messages with context

### 3. ✅ Better Error Handling
- **Specific error codes**: 400, 401, 403, 429 are handled separately
- **Clear messages**: Tells you exactly what's wrong
- **Fallback logic**: Always provides an answer even when APIs fail

## How to Debug

### Step 1: Check Logcat
Open **Logcat** in Android Studio and filter by:
- `ApiKeyHelper` - See API key loading
- `LLMService` - See LLM processing
- `WebSearchService` - See search API calls

### Step 2: Look for These Logs

#### ✅ Good Signs (APIs Working):
```
ApiKeyHelper: ✅ Using OpenAI key from Settings (length: 51, starts: sk-proj)
ApiKeyHelper: ✅ Using Google Search key from Settings (length: 39)
ApiKeyHelper: ✅ Using Google CSE ID from Settings (length: 18)
LLMService: ✅ SUCCESS! Got answer from OpenAI
WebSearchService: ✅ Google search completed in 234ms
```

#### ❌ Bad Signs (APIs Not Working):
```
ApiKeyHelper: ❌ No OpenAI key found - Settings: 'your_openai'..., BuildConfig: 'your_openai'...
WebSearchService: ❌ Google Search API ERROR: Code: 401
LLMService: OpenAI API ERROR: Code: 401
```

### Step 3: Common Issues

#### Issue 1: Keys Not Being Saved
**Symptom**: Logs show "❌ No OpenAI key found"
**Solution**:
1. Go to Settings → Enter API keys
2. Tap "Save" button
3. Check Logcat for "✅ Using OpenAI key from Settings"
4. If still not working, restart the app

#### Issue 2: Invalid API Key Format
**Symptom**: Logs show "Code: 401" or "Unauthorized"
**Solution**:
1. Check OpenAI key starts with `sk-`
2. Check Google key is correct format
3. Verify CSE ID is correct
4. Make sure keys don't have extra spaces

#### Issue 3: Rate Limited
**Symptom**: Logs show "Code: 429" or "Rate limited"
**Solution**:
- App will automatically retry 3 times
- Wait a few minutes and try again
- Check your API quota/limits

#### Issue 4: Google Search Not Working
**Symptom**: Logs show "Google search returned empty results"
**Solution**:
1. Verify Google API key is correct
2. Verify CSE ID is correct
3. Check Google Cloud Console for quota
4. Make sure Custom Search Engine is enabled

## Testing Your Setup

### Test 1: Check API Keys Are Loaded
1. Open app → Ask any question
2. Check Logcat for `ApiKeyHelper` logs
3. Should see: `✅ Using OpenAI key from Settings`

### Test 2: Test Google Search
1. Ask: "What is the weather today?"
2. Check Logcat for `WebSearchService` logs
3. Should see: `✅ Google search completed` with results

### Test 3: Test OpenAI LLM
1. Ask: "Tell me a joke"
2. Check Logcat for `LLMService` logs
3. Should see: `✅ SUCCESS! Got answer from OpenAI`

## What the Logs Tell You

### API Key Status
```
LLMService: API Keys Status:
LLMService:   OpenAI: ✅ Present (length: 51, starts: sk-proj)
LLMService:   Google Key: ✅ Present (length: 39)
LLMService:   Google CSE ID: ✅ Present (length: 18)
```
**Meaning**: All keys are loaded correctly ✅

### API Call Success
```
LLMService: ✅ SUCCESS! Got answer from OpenAI
LLMService:   Answer length: 234
LLMService:   Answer preview: The weather today is...
```
**Meaning**: API call succeeded and got answer ✅

### API Call Failure
```
LLMService: OpenAI API ERROR:
LLMService:   Code: 401
LLMService:   Body: {"error":{"message":"Invalid API key"}}
```
**Meaning**: API key is invalid ❌ - Check your key

## Quick Fixes

### If Keys Not Loading:
1. **Restart the app** after saving keys
2. **Check Settings** - Make sure keys are saved (not just typed)
3. **Check Logcat** - Look for "Using ... key from Settings"

### If APIs Not Responding:
1. **Check internet connection**
2. **Check API quotas** in OpenAI/Google Cloud Console
3. **Verify keys are correct** - No extra spaces, correct format
4. **Check Logcat** - Look for specific error codes

### If Getting Rate Limited:
1. **Wait a few minutes** - App will retry automatically
2. **Check your API plan** - Free tier has limits
3. **Reduce usage** - Space out your requests

## Status Indicators

The app now shows clear status in logs:
- ✅ = Working correctly
- ❌ = Error/problem
- ⚠️ = Warning (might still work)

## Next Steps

1. **Run the app** and ask a question
2. **Check Logcat** with filters: `ApiKeyHelper`, `LLMService`, `WebSearchService`
3. **Look for ✅ or ❌** indicators
4. **Share the logs** if you need help debugging

The enhanced logging will show you exactly what's happening with your API keys and calls! 🔍

