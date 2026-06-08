# Geetha - Enhanced AI Vision Assistant

A comprehensive Android application that provides real-time object detection, scene recognition, OCR, and AI-powered assistance with multilingual support.

## 🚀 Features

### Core Vision Capabilities
- **Object Detection**: YOLOv8n model trained on Open Images dataset
- **Scene Recognition**: Places365 ResNet50 model for environment understanding
- **OCR**: Google ML Kit Text Recognition with multilingual support
- **Obstacle Detection**: Real-time obstacle detection with vibration alerts

### AI Integration
- **OpenAI GPT-4 Integration**: Context-aware responses using vision data
- **Voice Commands**: Natural language processing for hands-free operation
- **Multilingual Support**: English, Hindi, Telugu, Kannada, Tamil, Malayalam

### Operating Modes
- **Passive Mode**: Continuous detection and narration
- **Active Mode**: Voice command-driven interactions
- **Emergency Mode**: Quick access to emergency contacts and services

## 📱 UI Components

### Camera Interface
- Live camera preview with bounding boxes
- Scene label overlay
- OCR text highlighting
- Mode indicator

### Controls
- Microphone button for voice input
- Mode toggle (Passive/Active)
- Emergency button
- Settings access

### Settings Panel
- Language selection (6 languages)
- Vibration toggle for obstacles
- OpenAI API key configuration
- Emergency contact management
- Detection interval controls

## 🔧 Technical Architecture

### Models Used
1. **YOLOv8n**: Object detection (COCO classes)
2. **Places365 ResNet50**: Scene recognition
3. **ML Kit Text Recognition**: OCR capabilities

### Key Components
- `VisionPipeline`: Coordinates all vision operations
- `GeethaAnalyzer`: Main analysis engine
- `EnhancedCommandHandler`: Voice command processing
- `ChatGPTHelper`: OpenAI API integration
- `LanguageManager`: Multilingual support

### Performance Optimizations
- TensorFlow Lite GPU delegate
- Model quantization
- Async processing
- Smart caching to avoid repetition

## 🛠️ Setup Instructions

### Prerequisites
- Android Studio Arctic Fox or later
- Android SDK 24+
- OpenAI API key

### Installation
1. Clone the repository
2. Open in Android Studio
3. Add your OpenAI API key in Settings
4. Build and run

### Model Conversion
Follow the `model_conversion_guide.md` to convert:
- YOLOv8n Open Images model
- Places365 scene recognition model

## 📋 Voice Commands

### Fixed Commands
- "Describe scene" → Full vision analysis
- "Detect objects" → Object detection only
- "Read text" → OCR analysis
- "Emergency" → Emergency mode

### AI-Powered Commands
- Any other question → Vision context + OpenAI analysis
- Natural language queries about the environment
- Context-aware responses

## 🌐 Language Support

### Supported Languages
- **English** (en)
- **Hindi** (hi)
- **Telugu** (te)
- **Kannada** (kn)
- **Tamil** (ta)
- **Malayalam** (ml)

### Translation Features
- Real-time translation of detected objects
- Scene descriptions in selected language
- OCR text translation
- AI responses in user's language

## 🔒 Security & Privacy

- OpenAI API key stored securely
- On-device processing where possible
- Optional cloud fallback for translations
- Local emergency contact storage

## 📊 Performance Metrics

- Object detection: ~200ms per frame
- Scene recognition: ~150ms per frame
- OCR processing: ~100ms per frame
- Voice response: ~500ms average

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Implement your changes
4. Add tests
5. Submit a pull request

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 🙏 Acknowledgments

- Ultralytics for YOLOv8
- MIT CSAIL for Places365 dataset
- Google ML Kit team
- OpenAI for GPT-4 API
- TensorFlow Lite team

## 📞 Support

For issues and questions:
- Create an issue on GitHub
- Check the documentation
- Review the troubleshooting guide
