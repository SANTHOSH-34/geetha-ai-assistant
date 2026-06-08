import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'dart:typed_data';
import 'dart:async';
import '../services/scene_recognition_service.dart';
import '../services/voice_command_service.dart';

class GeethaScreenEnhanced extends StatefulWidget {
  const GeethaScreenEnhanced({super.key});

  @override
  State<GeethaScreenEnhanced> createState() => _GeethaScreenEnhancedState();
}

class _GeethaScreenEnhancedState extends State<GeethaScreenEnhanced> {
  CameraController? _cameraController;
  final SceneRecognitionService _sceneService = SceneRecognitionService();
  final VoiceCommandService _voiceService = VoiceCommandService();
  
  bool _isPassiveMode = true;
  bool _isInitialized = false;
  bool _isAnalyzing = false;
  bool _isListening = false;
  
  String _currentDescription = "Ready to analyze scene";
  String _spokenDescription = "";
  List<DetectedObject> _detectedObjects = [];
  List<String> _detectedText = [];
  
  Timer? _analysisTimer;
  Timer? _passiveModeTimer;

  @override
  void initState() {
    super.initState();
    _initializeServices();
  }

  Future<void> _initializeServices() async {
    try {
      // Initialize camera
      final cameras = await availableCameras();
      if (cameras.isNotEmpty) {
        _cameraController = CameraController(
          cameras[0],
          ResolutionPreset.high,
          enableAudio: false,
        );
        
        await _cameraController!.initialize();
        
        // Initialize scene recognition service
        await _sceneService.initialize();
        
        // Initialize voice command service
        await _voiceService.initialize();
        
        if (mounted) {
          setState(() {
            _isInitialized = true;
          });
          
          // Start passive mode analysis
          _startPassiveModeAnalysis();
        }
      }
    } catch (e) {
      print('Error initializing services: $e');
    }
  }

  void _startPassiveModeAnalysis() {
    if (_isPassiveMode) {
      _passiveModeTimer = Timer.periodic(const Duration(seconds: 3), (timer) {
        if (_isPassiveMode && !_isAnalyzing) {
          _analyzeScene();
        }
      });
    }
  }

  void _stopPassiveModeAnalysis() {
    _passiveModeTimer?.cancel();
  }

  Future<void> _analyzeScene() async {
    if (_isAnalyzing || _cameraController == null) return;
    
    setState(() {
      _isAnalyzing = true;
      _currentDescription = "Analyzing scene...";
    });
    
    try {
      // Capture image from camera
      final image = await _cameraController!.takePicture();
      final imageBytes = await image.readAsBytes();
      
      // Analyze scene
      final result = await _sceneService.analyzeScene(imageBytes);
      
      if (mounted) {
        setState(() {
          _currentDescription = result.sceneDescription;
          _spokenDescription = result.spokenDescription;
          _detectedObjects = result.objects;
          _detectedText = result.text;
          _isAnalyzing = false;
        });
        
        // Speak the description
        await _sceneService.speakDescription(result.spokenDescription);
      }
    } catch (e) {
      print('Error analyzing scene: $e');
      if (mounted) {
        setState(() {
          _currentDescription = "Analysis failed. Please try again.";
          _isAnalyzing = false;
        });
      }
    }
  }

  Future<void> _handleVoiceCommand(String command) async {
    switch (command) {
      case 'analyze_scene':
        await _analyzeScene();
        break;
      case 'emergency':
        _handleEmergency();
        break;
      case 'settings':
        _handleSettings();
        break;
      case 'stop':
        _stopListening();
        break;
    }
  }

  void _handleEmergency() {
    // Emergency functionality
    _sceneService.speakDescription("Emergency mode activated. Help is on the way.");
  }

  void _handleSettings() {
    // Settings functionality
    _sceneService.speakDescription("Opening settings.");
  }

  Future<void> _startListening() async {
    if (_isListening) return;
    
    setState(() {
      _isListening = true;
    });
    
    await _voiceService.startListening(_handleVoiceCommand);
    await _voiceService.speakListeningPrompt();
  }

  Future<void> _stopListening() async {
    if (!_isListening) return;
    
    await _voiceService.stopListening();
    
    setState(() {
      _isListening = false;
    });
  }

  void _togglePassiveMode(bool value) {
    setState(() {
      _isPassiveMode = value;
    });
    
    if (_isPassiveMode) {
      _startPassiveModeAnalysis();
    } else {
      _stopPassiveModeAnalysis();
    }
  }

  @override
  void dispose() {
    _cameraController?.dispose();
    _sceneService.dispose();
    _voiceService.dispose();
    _analysisTimer?.cancel();
    _passiveModeTimer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Stack(
        children: [
          // Full Camera Preview
          _buildCameraPreview(),
          
          // UI Overlay
          _buildUIOverlay(),
        ],
      ),
    );
  }

  Widget _buildCameraPreview() {
    if (!_isInitialized || _cameraController == null) {
      return Container(
        decoration: const BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [
              Color(0xFF1E3A8A),
              Color(0xFF3B82F6),
              Color(0xFF60A5FA),
            ],
          ),
        ),
        child: const Center(
          child: CircularProgressIndicator(
            color: Colors.white,
          ),
        ),
      );
    }

    return SizedBox.expand(
      child: CameraPreview(_cameraController!),
    );
  }

  Widget _buildUIOverlay() {
    return SafeArea(
      child: Column(
        children: [
          // Top Section - App Title and Description
          _buildTopSection(),
          
          // Middle Section - Analysis Results
          Expanded(
            child: _buildMiddleSection(),
          ),
          
          // Bottom Section - Controls
          _buildBottomSection(),
        ],
      ),
    );
  }

  Widget _buildTopSection() {
    return Container(
      padding: const EdgeInsets.all(20.0),
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [
            Colors.black.withOpacity(0.7),
            Colors.black.withOpacity(0.3),
            Colors.transparent,
          ],
        ),
      ),
      child: Column(
        children: [
          // App Title
          Text(
            'Geetha',
            style: TextStyle(
              fontSize: 36,
              fontWeight: FontWeight.bold,
              color: Colors.white,
              fontFamily: 'Times New Roman',
              shadows: [
                Shadow(
                  color: Colors.black.withOpacity(0.8),
                  blurRadius: 4,
                  offset: const Offset(0, 2),
                ),
              ],
            ),
          ),
          const SizedBox(height: 16),
          
          // Scene Description
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 16),
            decoration: BoxDecoration(
              color: Colors.white.withOpacity(0.9),
              borderRadius: BorderRadius.circular(20),
              boxShadow: [
                BoxShadow(
                  color: Colors.black.withOpacity(0.2),
                  blurRadius: 10,
                  offset: const Offset(0, 4),
                ),
              ],
            ),
            child: Text(
              _currentDescription,
              style: const TextStyle(
                fontSize: 16,
                fontWeight: FontWeight.w600,
                color: Colors.black,
              ),
              textAlign: TextAlign.center,
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildMiddleSection() {
    return Container(
      margin: const EdgeInsets.symmetric(horizontal: 20, vertical: 10),
      child: Column(
        children: [
          // Analysis Status
          if (_isAnalyzing)
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
              decoration: BoxDecoration(
                color: Colors.blue.withOpacity(0.9),
                borderRadius: BorderRadius.circular(25),
              ),
              child: const Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  SizedBox(
                    width: 20,
                    height: 20,
                    child: CircularProgressIndicator(
                      strokeWidth: 2,
                      valueColor: AlwaysStoppedAnimation<Color>(Colors.white),
                    ),
                  ),
                  SizedBox(width: 12),
                  Text(
                    'Analyzing...',
                    style: TextStyle(
                      color: Colors.white,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                ],
              ),
            ),
          
          const SizedBox(height: 20),
          
          // Detected Objects
          if (_detectedObjects.isNotEmpty)
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: Colors.white.withOpacity(0.9),
                borderRadius: BorderRadius.circular(16),
                boxShadow: [
                  BoxShadow(
                    color: Colors.black.withOpacity(0.1),
                    blurRadius: 8,
                    offset: const Offset(0, 2),
                  ),
                ],
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'Detected Objects:',
                    style: TextStyle(
                      fontWeight: FontWeight.bold,
                      fontSize: 16,
                    ),
                  ),
                  const SizedBox(height: 8),
                  Wrap(
                    spacing: 8,
                    runSpacing: 4,
                    children: _detectedObjects
                        .where((obj) => obj.confidence > 0.3)
                        .map((obj) => Chip(
                              label: Text(
                                '${obj.label} (${(obj.confidence * 100).toInt()}%)',
                                style: const TextStyle(fontSize: 12),
                              ),
                              backgroundColor: Colors.blue.withOpacity(0.2),
                            ))
                        .toList(),
                  ),
                ],
              ),
            ),
          
          const SizedBox(height: 10),
          
          // Detected Text
          if (_detectedText.isNotEmpty)
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: Colors.white.withOpacity(0.9),
                borderRadius: BorderRadius.circular(16),
                boxShadow: [
                  BoxShadow(
                    color: Colors.black.withOpacity(0.1),
                    blurRadius: 8,
                    offset: const Offset(0, 2),
                  ),
                ],
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'Detected Text:',
                    style: TextStyle(
                      fontWeight: FontWeight.bold,
                      fontSize: 16,
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    _detectedText.join(', '),
                    style: const TextStyle(fontSize: 14),
                  ),
                ],
              ),
            ),
        ],
      ),
    );
  }

  Widget _buildBottomSection() {
    return Container(
      padding: const EdgeInsets.all(20.0),
      decoration: BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [
            Colors.transparent,
            Colors.black.withOpacity(0.3),
            Colors.black.withOpacity(0.7),
          ],
        ),
      ),
      child: Column(
        children: [
          // Passive Mode Toggle
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
            decoration: BoxDecoration(
              color: Colors.white.withOpacity(0.9),
              borderRadius: BorderRadius.circular(25),
              boxShadow: [
                BoxShadow(
                  color: Colors.black.withOpacity(0.1),
                  blurRadius: 8,
                  offset: const Offset(0, 2),
                ),
              ],
            ),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Text(
                  'Passive Mode',
                  style: TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w600,
                    color: Colors.black,
                  ),
                ),
                const SizedBox(width: 16),
                Switch(
                  value: _isPassiveMode,
                  onChanged: _togglePassiveMode,
                  activeColor: Colors.blue,
                  activeTrackColor: Colors.blue.withOpacity(0.3),
                ),
              ],
            ),
          ),
          
          const SizedBox(height: 30),
          
          // Control Buttons
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceEvenly,
            children: [
              // Emergency Button
              Expanded(
                child: Container(
                  height: 56,
                  margin: const EdgeInsets.only(right: 12),
                  decoration: BoxDecoration(
                    gradient: const LinearGradient(
                      begin: Alignment.topCenter,
                      end: Alignment.bottomCenter,
                      colors: [
                        Color(0xFFEF4444),
                        Color(0xFFDC2626),
                      ],
                    ),
                    borderRadius: BorderRadius.circular(28),
                    boxShadow: [
                      BoxShadow(
                        color: Colors.red.withOpacity(0.3),
                        blurRadius: 8,
                        offset: const Offset(0, 4),
                      ),
                    ],
                  ),
                  child: ElevatedButton(
                    onPressed: _handleEmergency,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.transparent,
                      foregroundColor: Colors.white,
                      shadowColor: Colors.transparent,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(28),
                      ),
                    ),
                    child: const Text(
                      'Emergency',
                      style: TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                ),
              ),
              
              // Voice Command Button
              Container(
                width: 80,
                height: 80,
                margin: const EdgeInsets.symmetric(horizontal: 12),
                decoration: BoxDecoration(
                  color: _isListening ? Colors.red : Colors.black,
                  shape: BoxShape.circle,
                  boxShadow: [
                    BoxShadow(
                      color: Colors.black.withOpacity(0.3),
                      blurRadius: 12,
                      offset: const Offset(0, 6),
                    ),
                  ],
                ),
                child: Material(
                  color: Colors.transparent,
                  child: InkWell(
                    onTap: _isListening ? _stopListening : _startListening,
                    borderRadius: BorderRadius.circular(40),
                    child: Center(
                      child: Icon(
                        _isListening ? Icons.stop : Icons.mic,
                        size: 36,
                        color: Colors.white,
                      ),
                    ),
                  ),
                ),
              ),
              
              // Manual Analysis Button
              Expanded(
                child: Container(
                  height: 56,
                  margin: const EdgeInsets.only(left: 12),
                  decoration: BoxDecoration(
                    gradient: const LinearGradient(
                      begin: Alignment.topCenter,
                      end: Alignment.bottomCenter,
                      colors: [
                        Color(0xFF3B82F6),
                        Color(0xFF2563EB),
                      ],
                    ),
                    borderRadius: BorderRadius.circular(28),
                    boxShadow: [
                      BoxShadow(
                        color: Colors.blue.withOpacity(0.3),
                        blurRadius: 8,
                        offset: const Offset(0, 4),
                      ),
                    ],
                  ),
                  child: ElevatedButton(
                    onPressed: _isAnalyzing ? null : _analyzeScene,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: Colors.transparent,
                      foregroundColor: Colors.white,
                      shadowColor: Colors.transparent,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(28),
                      ),
                    ),
                    child: Text(
                      _isAnalyzing ? 'Analyzing...' : 'Analyze',
                      style: const TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
} 