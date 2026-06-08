import 'package:speech_to_text/speech_to_text.dart';
import 'package:flutter_tts/flutter_tts.dart';

class VoiceCommandService {
  final SpeechToText _speechToText = SpeechToText();
  final FlutterTts _flutterTts = FlutterTts();
  
  bool _isListening = false;
  bool _isInitialized = false;
  
  // Voice commands that trigger scene analysis
  final List<String> _sceneCommands = [
    'describe this',
    'what is here',
    'what do you see',
    'describe the scene',
    'what is around me',
    'tell me what you see',
    'analyze this',
    'what is in front of me',
  ];

  Future<void> initialize() async {
    if (_isInitialized) return;
    
    try {
      // Initialize speech recognition
      final available = await _speechToText.initialize(
        onError: (error) => print('Speech recognition error: $error'),
        onStatus: (status) => print('Speech recognition status: $status'),
      );
      
      if (!available) {
        throw Exception('Speech recognition not available');
      }
      
      // Initialize TTS
      await _flutterTts.setLanguage('en-US');
      await _flutterTts.setSpeechRate(0.5);
      await _flutterTts.setVolume(1.0);
      
      _isInitialized = true;
    } catch (e) {
      print('Error initializing VoiceCommandService: $e');
    }
  }

  Future<void> startListening(Function(String) onCommandDetected) async {
    if (!_isInitialized) {
      await initialize();
    }
    
    if (_isListening) return;
    
    try {
      _isListening = true;
      
      await _speechToText.listen(
        onResult: (result) {
          if (result.finalResult) {
            final command = result.recognizedWords.toLowerCase().trim();
            _processCommand(command, onCommandDetected);
          }
        },
        listenFor: const Duration(seconds: 10),
        pauseFor: const Duration(seconds: 3),
        partialResults: false,
        cancelOnError: true,
        listenMode: ListenMode.confirmation,
      );
    } catch (e) {
      print('Error starting speech recognition: $e');
      _isListening = false;
    }
  }

  Future<void> stopListening() async {
    if (!_isListening) return;
    
    try {
      await _speechToText.stop();
      _isListening = false;
    } catch (e) {
      print('Error stopping speech recognition: $e');
    }
  }

  void _processCommand(String command, Function(String) onCommandDetected) {
    // Check if command matches any scene analysis triggers
    for (final sceneCommand in _sceneCommands) {
      if (command.contains(sceneCommand)) {
        onCommandDetected('analyze_scene');
        return;
      }
    }
    
    // Check for other commands
    if (command.contains('emergency') || command.contains('help')) {
      onCommandDetected('emergency');
    } else if (command.contains('settings') || command.contains('configure')) {
      onCommandDetected('settings');
    } else if (command.contains('stop') || command.contains('quit')) {
      onCommandDetected('stop');
    }
  }

  Future<void> speakFeedback(String message) async {
    try {
      await _flutterTts.speak(message);
    } catch (e) {
      print('Error speaking feedback: $e');
    }
  }

  Future<void> speakListeningPrompt() async {
    await speakFeedback("Listening for commands. Say 'describe this' or 'what's here' to analyze the scene.");
  }

  bool get isListening => _isListening;
  bool get isInitialized => _isInitialized;

  void dispose() {
    _speechToText.cancel();
  }
} 