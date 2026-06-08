# Enhanced Passive and Active Mode Functionality

## Overview
The Geetha app now features two distinct modes with enhanced functionality for better user experience and more intelligent responses.

## Passive Mode - Automatic Vision Description

### What it does:
- **Continuous Detection**: Automatically detects objects, scenes, and text every 5 seconds
- **Smart Speech**: Speaks only meaningful detections without excessive talking
- **Priority System**: Text > Objects > Scene (speaks the most relevant information first)
- **Natural Language**: Uses natural descriptions like "I see a car" or "I see a room"

### Speech Logic:
1. **Text Detection**: If text is found, speaks only the actual text content (e.g., "EXIT", "STOP")
2. **Object Detection**: If objects are detected, speaks only object names (e.g., "car", "chair", "person")
3. **Scene Detection**: If scene is recognized, speaks only scene name (e.g., "room", "kitchen", "office")
4. **Anti-Spam**: Waits 5 seconds between speech to prevent excessive talking
5. **Change Detection**: Only speaks when something new is detected
6. **Minimal Speech**: No unnecessary words like "I see" or "I can see"

### Examples:
- Camera sees text "EXIT" → Speaks "EXIT"
- Camera sees a car → Speaks "car"
- Camera sees a room → Speaks "room"
- Camera sees stairs → Speaks "stairs"
- Camera sees multiple objects → Speaks "car, chair, person"

### Voice Commands in Passive Mode:
- Only responds to vision-related questions
- "What do you see?" → Lists objects, scenes, text (minimal format)
- "Read text" → Reads only the text content
- "Detect objects" → Lists only object names
- "Is there a person?" → "Person" or "No person"
- General questions → Redirects to switch to active mode

## Active Mode - Full AI Assistant

### What it does:
- **ChatGPT Integration**: Uses OpenAI API for all questions
- **Multi-Language Support**: Answers in user's selected language
- **Comprehensive Responses**: Handles any type of question
- **Vision Context**: Enhances responses with current camera view

### Supported Question Types:

#### Time & Date
- "What time is it?"
- "What's today's date?"
- "What day is it?"

#### Weather & Location
- "What's the weather like?"
- "Where am I?"
- "What's the temperature?"

#### Navigation & Travel
- "Navigate to [destination]"
- "How do I get to [place]?"
- "Directions to [location]"

#### Communication
- "Call [contact]"
- "Call caretaker"
- "Make a phone call"

#### Entertainment
- "Tell me a joke"
- "Play music"
- "Play [song name]"

#### System Information
- "What's my battery level?"
- "Battery status"
- "Is my phone charging?"

#### News & Sports
- "What's the latest news?"
- "Cricket score"
- "Football updates"

#### General Knowledge
- Any general question
- Educational queries
- Factual information

### Vision-Enhanced Responses:
- Combines camera view with AI responses
- "What's around me?" → Describes current environment + AI insights
- "What should I do?" → Considers current situation + provides advice

## Language Support

### Supported Languages:
- English
- Hindi
- Telugu
- Kannada
- Tamil
- Malayalam

### Language Features:
- **Auto-Detection**: Automatically detects user's input language
- **Consistent Output**: Responds in user's preferred language
- **Translation**: Translates between languages seamlessly

## Technical Implementation

### Passive Mode Logic:
```kotlin
// Priority-based detection
val currentDescription = when {
    lastTextBlocks.isNotEmpty() -> texts // Speak actual text
    lastDetectionResults.isNotEmpty() -> "I see $objects" // Natural object description
    lastSceneResult != null -> "I see a $scene" // Scene description
    else -> null // Don't speak if nothing meaningful
}
```

### Active Mode Logic:
```kotlin
// ChatGPT integration with vision context
val visionContext = buildVisionContext(objects, scene, text)
val response = chatGPTHelper.getResponse(visionContext, question, apiKey, true)
val translated = translationHelper.translateText(response, userLanguage)
ttsHelper.speakText(translated, userLanguage)
```

### Anti-Spam Protection:
- 5-second minimum interval between speech
- Change detection to avoid repeating same information
- Higher confidence thresholds (0.4f for objects, 0.5f for scenes)
- Minimal speech format to reduce unnecessary words

## User Experience

### Mode Switching:
- **Passive → Active**: Toggle switch, immediate transition
- **Active → Passive**: Toggle switch, starts automatic detection
- **Visual Feedback**: Toast messages explain current mode
- **Button States**: Microphone button behavior changes per mode

### Voice Feedback:
- **Passive Mode**: "Passive Mode: I'll speak what I see automatically"
- **Active Mode**: "Active Mode: Ask me anything - time, weather, jokes, etc."

### Error Handling:
- **Network Issues**: Graceful fallback to offline responses
- **API Limits**: Token usage tracking and limits
- **Permission Issues**: Clear guidance for required permissions

## Configuration

### Settings:
- **Language Selection**: Choose preferred language
- **Detection Interval**: Adjust passive mode detection frequency
- **Speech Rate**: Control TTS speed
- **Vibration**: Enable/disable obstacle alerts
- **API Key**: Configure OpenAI API key

### Performance:
- **Efficient Detection**: Parallel processing of objects, scenes, and text
- **Memory Management**: Proper cleanup of resources
- **Battery Optimization**: Smart detection intervals

## Best Practices

### For Users:
1. **Passive Mode**: Use for continuous awareness of surroundings
2. **Active Mode**: Use for questions and assistance
3. **Language**: Set preferred language in settings
4. **Permissions**: Grant all required permissions for full functionality

### For Developers:
1. **API Key**: Store OpenAI API key securely
2. **Error Handling**: Implement proper fallbacks
3. **Performance**: Monitor token usage and API limits
4. **Testing**: Test with various languages and scenarios

## Future Enhancements

### Planned Features:
- **Custom Voice**: Personalized TTS voice
- **Gesture Control**: Hand gesture recognition
- **Offline Mode**: Enhanced offline capabilities
- **Multi-Modal**: Image and voice input combination
- **Context Memory**: Remember previous interactions

### Integration Possibilities:
- **Smart Home**: Control IoT devices
- **Calendar**: Schedule management
- **Reminders**: Voice-activated reminders
- **Emergency**: Enhanced emergency features
