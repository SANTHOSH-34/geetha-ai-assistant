import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'package:google_fonts/google_fonts.dart';

class GeethaScreen extends StatefulWidget {
  const GeethaScreen({super.key});

  @override
  State<GeethaScreen> createState() => _GeethaScreenState();
}

class _GeethaScreenState extends State<GeethaScreen> {
  CameraController? _cameraController;
  bool _isPassiveMode = false;
  String _detectedObject = "Tree";

  @override
  void initState() {
    super.initState();
    _initializeCamera();
  }

  Future<void> _initializeCamera() async {
    final cameras = await availableCameras();
    if (cameras.isNotEmpty) {
      _cameraController = CameraController(
        cameras[0],
        ResolutionPreset.high,
        enableAudio: false,
      );
      await _cameraController!.initialize();
      if (mounted) {
        setState(() {});
      }
    }
  }

  @override
  void dispose() {
    _cameraController?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Stack(
        children: [
          // Full-screen camera preview
          if (_cameraController != null && _cameraController!.value.isInitialized)
            CameraPreview(_cameraController!)
          else
            Container(
              color: Colors.black,
              child: const Center(
                child: CircularProgressIndicator(color: Colors.white),
              ),
            ),
          
          // UI Overlay
          Column(
            children: [
              // Top Section
              Expanded(
                flex: 1,
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                                         // App Name - Geetha with background box
                     Container(
                       padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                       decoration: BoxDecoration(
                         color: Colors.grey.withOpacity(0.3),
                         borderRadius: BorderRadius.circular(8),
                       ),
                       child: Text(
                         "Geetha",
                         style: GoogleFonts.notoSansDevanagari(
                           fontSize: 32,
                           fontWeight: FontWeight.bold,
                           color: Colors.black,
                         ),
                       ),
                     ),
                     const SizedBox(height: 16),
                     
                     // Detected Object Text with background box
                     Container(
                       padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                       decoration: BoxDecoration(
                         color: Colors.white.withOpacity(0.8),
                         borderRadius: BorderRadius.circular(8),
                       ),
                       child: Text(
                         _detectedObject,
                         style: const TextStyle(
                           fontSize: 18,
                           fontWeight: FontWeight.w500,
                           color: Colors.black,
                         ),
                       ),
                     ),
                  ],
                ),
              ),
              
              // Middle Section - Camera preview continues
              const Expanded(flex: 2, child: SizedBox()),
              
              // Bottom Section
              Expanded(
                flex: 1,
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    // Passive Mode Toggle
                    const Text(
                      "Passive Mode",
                      style: TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w500,
                        color: Colors.black,
                        shadows: [
                          Shadow(
                            offset: Offset(1, 1),
                            blurRadius: 2,
                            color: Colors.white,
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(height: 8),
                    
                    // Toggle Switch
                    Container(
                      width: 60,
                      height: 30,
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(15),
                        gradient: LinearGradient(
                          colors: _isPassiveMode 
                            ? [Colors.blue.shade600, Colors.blue.shade400]
                            : [Colors.grey.shade400, Colors.grey.shade300],
                        ),
                      ),
                      child: Switch(
                        value: _isPassiveMode,
                        onChanged: (value) {
                          setState(() {
                            _isPassiveMode = value;
                          });
                        },
                        activeColor: Colors.white,
                        inactiveThumbColor: Colors.white,
                        inactiveTrackColor: Colors.transparent,
                      ),
                    ),
                    
                    const SizedBox(height: 24),
                    
                                         // Three Action Buttons
                     Row(
                       mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                       children: [
                         // Emergency Button (rounded rectangle)
                         Container(
                           width: 80,
                           height: 50,
                           decoration: BoxDecoration(
                             borderRadius: BorderRadius.circular(25),
                             gradient: const LinearGradient(
                               begin: Alignment.topLeft,
                               end: Alignment.bottomRight,
                               colors: [Color(0xFFE53E3E), Color(0xFFFC8181)],
                             ),
                             boxShadow: [
                               BoxShadow(
                                 color: Colors.black.withOpacity(0.3),
                                 blurRadius: 8,
                                 offset: const Offset(0, 4),
                               ),
                             ],
                           ),
                           child: Material(
                             color: Colors.transparent,
                             child: InkWell(
                               borderRadius: BorderRadius.circular(25),
                               onTap: () {
                                 // Handle emergency action
                               },
                               child: const Center(
                                 child: Text(
                                   "Emergency",
                                   style: TextStyle(
                                     color: Colors.white,
                                     fontSize: 14,
                                     fontWeight: FontWeight.bold,
                                   ),
                                   textAlign: TextAlign.center,
                                 ),
                               ),
                             ),
                           ),
                         ),
                         
                         // Voice Mic Button (circle)
                         Container(
                           width: 80,
                           height: 80,
                           decoration: BoxDecoration(
                             shape: BoxShape.circle,
                             color: Colors.black,
                             boxShadow: [
                               BoxShadow(
                                 color: Colors.black.withOpacity(0.3),
                                 blurRadius: 8,
                                 offset: const Offset(0, 4),
                               ),
                             ],
                           ),
                           child: Material(
                             color: Colors.transparent,
                             child: InkWell(
                               borderRadius: BorderRadius.circular(40),
                               onTap: () {
                                 // Handle voice mic action
                               },
                               child: const Center(
                                 child: Icon(
                                   Icons.mic,
                                   color: Colors.white,
                                   size: 32,
                                 ),
                               ),
                             ),
                           ),
                         ),
                         
                         // Settings Button (rounded rectangle)
                         Container(
                           width: 80,
                           height: 50,
                           decoration: BoxDecoration(
                             borderRadius: BorderRadius.circular(25),
                             gradient: const LinearGradient(
                               begin: Alignment.topLeft,
                               end: Alignment.bottomRight,
                               colors: [Color(0xFF3182CE), Color(0xFF63B3ED)],
                             ),
                             boxShadow: [
                               BoxShadow(
                                 color: Colors.black.withOpacity(0.3),
                                 blurRadius: 8,
                                 offset: const Offset(0, 4),
                               ),
                             ],
                           ),
                           child: Material(
                             color: Colors.transparent,
                             child: InkWell(
                               borderRadius: BorderRadius.circular(25),
                               onTap: () {
                                 // Handle settings action
                               },
                               child: const Center(
                                 child: Text(
                                   "Settings",
                                   style: TextStyle(
                                     color: Colors.white,
                                     fontSize: 14,
                                     fontWeight: FontWeight.bold,
                                   ),
                                   textAlign: TextAlign.center,
                                 ),
                               ),
                             ),
                           ),
                         ),
                       ],
                     ),
                  ],
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}
