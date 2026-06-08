# OpenAI API Setup Guide

## Overview
This guide will help you configure the OpenAI API key for the Geetha Android app and resolve common issues.

## Step 1: Get Your OpenAI API Key

1. **Visit OpenAI Platform**: Go to https://platform.openai.com/api-keys
2. **Sign In/Up**: Create an account or sign in to your existing account
3. **Create API Key**: Click "Create new secret key"
4. **Copy the Key**: Copy the generated API key (it starts with `sk-`)

⚠️ **Important**: Keep your API key secure and never share it publicly!

## Step 2: Configure the API Key

### Method 1: Using local.properties (Recommended)

1. **Open local.properties**: Located in your project root directory
2. **Replace the placeholder**: Find this line:
   ```properties
   OPENAI_API_KEY=your_openai_api_key_here
   ```
3. **Add your actual key**: Replace with your real API key:
   ```properties
   OPENAI_API_KEY=sk-your_actual_api_key_here
   ```
4. **Save the file**

### Method 2: Using Settings Activity

1. **Open the app**
2. **Go to Settings** (gear icon)
3. **Enter your API key** in the "OpenAI API Key" field
4. **Save Settings**

## Step 3: Verify Configuration

1. **Rebuild the project**:
   ```bash
   ./gradlew clean
   ./gradlew assembleRelease
   ```

2. **Test the app**:
   - Switch to Active Mode
   - Ask a question like "What time is it?"
   - If configured correctly, you should get an AI response

## Common Issues and Solutions

### Issue 1: "OpenAI API key is not configured"
**Solution**: Follow Step 2 above to add your API key to local.properties

### Issue 2: "Invalid API key"
**Solution**: 
- Check that your API key starts with `sk-`
- Verify the key is copied correctly (no extra spaces)
- Ensure your OpenAI account has credits

### Issue 3: "Rate limit exceeded"
**Solution**:
- Wait a few minutes before trying again
- Check your OpenAI usage limits
- Consider upgrading your OpenAI plan

### Issue 4: "Network error"
**Solution**:
- Check your internet connection
- Ensure the app has internet permissions
- Try again later

### Issue 5: Build errors
**Solution**:
- Clean and rebuild: `./gradlew clean assembleRelease`
- Check that local.properties is in the project root
- Ensure the API key format is correct

## Testing Your Setup

### Test 1: Basic Question
- **Mode**: Active
- **Question**: "What time is it?"
- **Expected**: Current time response

### Test 2: Weather Question
- **Mode**: Active
- **Question**: "How's the weather?"
- **Expected**: Weather information

### Test 3: Joke Request
- **Mode**: Active
- **Question**: "Tell me a joke"
- **Expected**: A joke response

### Test 4: Vision Question
- **Mode**: Active
- **Question**: "What do you see?"
- **Expected**: Description of camera view

## API Usage and Costs

### Token Usage
- The app tracks token usage in Settings
- Default limit: 100,000 tokens
- You can reset usage in Settings

### Cost Estimation
- GPT-3.5-turbo: ~$0.002 per 1K tokens
- Typical conversation: 100-500 tokens
- 100K tokens ≈ $0.20

### Monitoring Usage
1. **In App**: Check Settings → Token Usage
2. **OpenAI Dashboard**: https://platform.openai.com/usage

## Security Best Practices

1. **Never commit API keys** to version control
2. **Use local.properties** for local development
3. **Rotate keys** periodically
4. **Monitor usage** for unexpected charges
5. **Set usage limits** in OpenAI dashboard

## Troubleshooting

### If the app still shows "API key not configured":
1. Check local.properties file location
2. Verify the key format
3. Clean and rebuild the project
4. Check for typos in the key

### If you get "Network error":
1. Check internet connection
2. Verify app permissions
3. Try using mobile data vs WiFi
4. Check if OpenAI service is down

### If responses are slow:
1. Check your internet speed
2. Consider using a different network
3. This is normal for AI responses

## Support

If you continue to have issues:
1. Check the error messages carefully
2. Verify your OpenAI account status
3. Ensure you have sufficient credits
4. Try the offline mode for basic functionality

## Offline Mode

The app works in offline mode for:
- Object detection
- Text recognition
- Scene recognition
- Basic voice commands

Only ChatGPT features require internet and API key. 