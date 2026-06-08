import 'package:flutter/material.dart';
import 'package:permission_handler/permission_handler.dart';
import 'screens/geetha_screen.dart';

void main() {
  runApp(const GeethaApp());
}

class GeethaApp extends StatelessWidget {
  const GeethaApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Geetha AI Assistant',
      theme: ThemeData(
        primarySwatch: Colors.blue,
        useMaterial3: true,
        brightness: Brightness.light,
      ),
      home: const GeethaScreen(),
      debugShowCheckedModeBanner: false,
    );
  }
}

// Permission handler for camera access
class PermissionHandler {
  static Future<bool> requestCameraPermission() async {
    final status = await Permission.camera.request();
    return status.isGranted;
  }
} 