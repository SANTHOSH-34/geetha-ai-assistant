import 'dart:io';
import 'dart:typed_data';
import 'package:flutter/services.dart';
import 'package:google_mlkit_text_recognition/google_mlkit_text_recognition.dart';
import 'package:image/image.dart' as img;
import 'package:flutter_tts/flutter_tts.dart';
import 'dart:math';

class SceneRecognitionService {
  final TextRecognizer _textRecognizer = TextRecognizer();
  final FlutterTts _flutterTts = FlutterTts();
  
  bool _isInitialized = false;
  String _currentLanguage = 'en-US';
  
  // Mock scene categories for demonstration
  final Map<String, List<String>> _sceneCategories = {
    'indoor': ['room', 'kitchen', 'bathroom', 'bedroom', 'living room', 'office', 'classroom'],
    'outdoor': ['street', 'road', 'park', 'garden', 'beach', 'mountain', 'forest'],
    'transportation': ['car', 'bus', 'train', 'bike', 'motorcycle', 'truck'],
    'people': ['person', 'people', 'man', 'woman', 'child', 'baby'],
    'furniture': ['chair', 'table', 'desk', 'bed', 'sofa', 'cabinet'],
    'objects': ['phone', 'laptop', 'book', 'bottle', 'cup', 'bag'],
  };

  // Mock object detection for demonstration
  final List<String> _mockObjects = [
    'person', 'chair', 'table', 'phone', 'laptop', 'book', 'bottle', 'cup',
    'car', 'bike', 'tree', 'building', 'window', 'door', 'light', 'computer'
  ];

  Future<void> initialize() async {
    if (_isInitialized) return;
    
    try {
      // Initialize TTS
      await _flutterTts.setLanguage(_currentLanguage);
      await _flutterTts.setSpeechRate(0.5);
      await _flutterTts.setVolume(1.0);
      await _flutterTts.setPitch(1.0);
      
      _isInitialized = true;
    } catch (e) {
      print('Error initializing SceneRecognitionService: $e');
    }
  }

  Future<SceneAnalysisResult> analyzeScene(Uint8List imageBytes) async {
    if (!_isInitialized) {
      await initialize();
    }

    try {
      // Run text recognition
      final textResults = await _recognizeText(imageBytes);
      
      // Mock object detection (simulate real detection)
      final objectResults = await _mockDetectObjects();
      
      // Analyze scene context
      final sceneDescription = _analyzeSceneContext(objectResults, textResults);
      
      // Generate spoken description
      final spokenDescription = _generateSpokenDescription(sceneDescription, objectResults, textResults);
      
      return SceneAnalysisResult(
        sceneDescription: sceneDescription,
        objects: objectResults,
        text: textResults,
        spokenDescription: spokenDescription,
      );
    } catch (e) {
      print('Error analyzing scene: $e');
      return SceneAnalysisResult(
        sceneDescription: "I couldn't detect anything clearly.",
        objects: [],
        text: [],
        spokenDescription: "I couldn't detect anything clearly.",
      );
    }
  }

  Future<List<DetectedObject>> _mockDetectObjects() async {
    // Simulate object detection with random objects
    final random = Random();
    final numObjects = random.nextInt(4) + 1; // 1-4 objects
    final objects = <DetectedObject>[];
    
    for (int i = 0; i < numObjects; i++) {
      final objectName = _mockObjects[random.nextInt(_mockObjects.length)];
      final confidence = 0.3 + random.nextDouble() * 0.6; // 0.3-0.9 confidence
      
      objects.add(DetectedObject(
        label: objectName,
        confidence: confidence,
        category: _categorizeObject(objectName),
      ));
    }
    
    // Sort by confidence
    objects.sort((a, b) => b.confidence.compareTo(a.confidence));
    return objects;
  }

  Future<List<String>> _recognizeText(Uint8List imageBytes) async {
    try {
      final inputImage = InputImage.fromBytes(
        bytes: imageBytes,
        metadata: InputImageMetadata(
          size: const Size(224, 224),
          rotation: InputImageRotation.rotation0deg,
          format: InputImageFormat.bgra8888,
          planeData: [],
        ),
      );
      
      final recognizedText = await _textRecognizer.processImage(inputImage);
      
      return recognizedText.blocks
          .map((block) => block.text.trim())
          .where((text) => text.isNotEmpty)
          .toList();
    } catch (e) {
      print('Error in text recognition: $e');
      return [];
    }
  }

  String _analyzeSceneContext(List<DetectedObject> objects, List<String> text) {
    if (objects.isEmpty && text.isEmpty) {
      return "I couldn't detect anything clearly.";
    }

    // Determine primary scene type
    String sceneType = "an area";
    if (objects.isNotEmpty) {
      final categories = objects.map((obj) => obj.category).toSet();
      
      if (categories.contains('indoor')) {
        sceneType = "a room";
      } else if (categories.contains('outdoor')) {
        sceneType = "an outdoor area";
      } else if (categories.contains('transportation')) {
        sceneType = "a road";
      }
    }

    // Get key objects
    final keyObjects = objects
        .where((obj) => obj.confidence > 0.3)
        .take(3)
        .map((obj) => obj.label)
        .toList();

    if (keyObjects.isEmpty) {
      return "I see $sceneType.";
    }

    final objectDescription = keyObjects.join(", ");
    return "I see $sceneType with $objectDescription.";
  }

  String _generateSpokenDescription(String sceneDescription, List<DetectedObject> objects, List<String> text) {
    final parts = <String>[];
    
    // Add scene description
    parts.add(sceneDescription);
    
    // Add object details if available
    if (objects.isNotEmpty) {
      final highConfidenceObjects = objects.where((obj) => obj.confidence > 0.5).toList();
      if (highConfidenceObjects.isNotEmpty) {
        final objectList = highConfidenceObjects.map((obj) => obj.label).join(", ");
        parts.add("There is $objectList.");
      }
    }
    
    // Add text if available
    if (text.isNotEmpty) {
      final textContent = text.join(", ");
      parts.add("The text says: $textContent.");
    }
    
    return parts.join(" ");
  }

  String _categorizeObject(String label) {
    for (final entry in _sceneCategories.entries) {
      if (entry.value.any((category) => label.toLowerCase().contains(category))) {
        return entry.key;
      }
    }
    return 'other';
  }

  Future<void> speakDescription(String description) async {
    try {
      await _flutterTts.speak(description);
    } catch (e) {
      print('Error speaking description: $e');
    }
  }

  Future<void> setLanguage(String languageCode) async {
    _currentLanguage = languageCode;
    await _flutterTts.setLanguage(languageCode);
  }

  void dispose() {
    _textRecognizer.close();
  }
}

class SceneAnalysisResult {
  final String sceneDescription;
  final List<DetectedObject> objects;
  final List<String> text;
  final String spokenDescription;

  SceneAnalysisResult({
    required this.sceneDescription,
    required this.objects,
    required this.text,
    required this.spokenDescription,
  });
}

class DetectedObject {
  final String label;
  final double confidence;
  final String category;

  DetectedObject({
    required this.label,
    required this.confidence,
    required this.category,
  });
} 