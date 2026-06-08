# ChatGPT API Setup Guide

## Issue Fixed: Call Caretaker Permission

The `CALL_PHONE` permission has been added to the app. The app will now request this permission when you first run it. If you get a "permission denied" error when trying to call the caretaker:

1. Go to your device's **Settings**
2. Navigate to **Apps** → **Geetha** → **Permissions**
3. Enable **Phone** permission
4. Try the "call caretaker" command again

## Issue Fixed: ChatGPT API Not Working

The ChatGPT API requires a valid API key to work. Here's how to set it up:

### Step 1: Get an OpenAI API Key

1. Go to [OpenAI API Platform](https://platform.openai.com/)
2. Sign up or log in to your account
3. Go to **API Keys** section
4. Click **Create new secret key**
5. Copy the API key (it starts with `sk-`)

### Step 2: Add API Key to Geetha App

1. Open the **Geetha** app
2. Tap the **Settings** button (gear icon)
3. In the **OpenAI API Key** field, paste your API key
4. Tap **Save Settings**

### Step 3: Test the API

1. Switch to **Active Mode** (toggle the switch)
2. Tap the **microphone** button
3. Ask any question like "Hello" or "What's the weather?"
4. The app should respond using ChatGPT

### Troubleshooting

**If you get "API key not configured" error:**
- Make sure you've added the API key in Settings
- The key should start with `sk-`
- Check your internet connection

**If you get "Invalid API key" error:**
- Verify the API key is correct
- Make sure there are no extra spaces
- Check if your OpenAI account has credits

**If you get "Rate limit exceeded" error:**
- Wait a few seconds before asking another question
- The app has built-in rate limiting to prevent excessive API usage

### Supported Languages

The ChatGPT integration works with all supported languages:
- English
- Hindi (हिंदी)
- Telugu (తెలుగు)
- Tamil (தமிழ்)

The app will automatically detect your language and respond in the same language.

### Commands That Use ChatGPT

In Active Mode, these commands use ChatGPT for responses:
- General conversation
- Weather information
- Jokes and entertainment
- Questions and answers
- Any command not specifically handled by other features

### Note

The ChatGPT API has usage limits and costs. The app is configured to use a reasonable rate limit to prevent excessive charges. You can monitor your usage in the OpenAI dashboard. 