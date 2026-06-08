# Geetha Flutter App - Setup Guide

## 🚀 Quick Start Guide

### Step 1: Install Flutter SDK

1. **Download Flutter SDK**
   - Go to: https://flutter.dev/docs/get-started/install/windows
   - Download the Flutter SDK zip file
   - Extract to `C:\flutter` (or your preferred location)

2. **Add Flutter to PATH**
   - Open System Properties → Environment Variables
   - Add `C:\flutter\bin` to your PATH variable
   - Restart your command prompt

3. **Verify Installation**
   ```bash
   flutter doctor
   ```

### Step 2: Install Android Studio (if not already installed)

1. Download from: https://developer.android.com/studio
2. Install Android SDK
3. Create an Android Virtual Device (AVD) or connect a physical device

### Step 3: Run the Geetha App

1. **Navigate to the project**
   ```bash
   cd geetha_flutter_app
   ```

2. **Install dependencies**
   ```bash
   flutter pub get
   ```

3. **Run the app**
   ```bash
   flutter run
   ```

## 📱 What You'll See

The app will display:
- **Full-screen camera preview** as background
- **"Geetha"** title in Sanskrit-style font with light grey background box
- **"Tree"** text with white background box (updates dynamically)
- **Passive Mode toggle** (gradient blue switch)
- **Three action buttons**:
  - Emergency (red rounded rectangle)
  - Voice Mic (black circle with white icon)
  - Settings (blue rounded rectangle)

## 🔧 Troubleshooting

### Flutter Not Found
```bash
# If you get "flutter: command not found"
# Make sure Flutter is in your PATH
echo $env:PATH
# Should include C:\flutter\bin
```

### Camera Permission Issues
- Grant camera permission when prompted
- If denied, go to Settings → Apps → Geetha AI Assistant → Permissions

### Build Errors
```bash
flutter clean
flutter pub get
flutter run
```

### Device Not Detected
```bash
flutter devices
# Make sure your device/emulator is listed
```

## 🎨 Customization

### Change Detected Object Text
Edit `lib/screens/geetha_screen.dart`:
```dart
String _detectedObject = "Your Custom Text";
```

### Modify Button Actions
Each button has an `onTap` callback:
```dart
onTap: () {
  // Add your custom logic here
  print("Button pressed!");
},
```

### Change Colors
Modify gradient colors in the button decorations:
```dart
gradient: const LinearGradient(
  colors: [Color(0xFFE53E3E), Color(0xFFFC8181)], // Red gradient
),
```

## 📁 Project Structure

```
geetha_flutter_app/
├── lib/
│   ├── main.dart              # App entry point
│   └── screens/
│       └── geetha_screen.dart # Main UI screen
├── android/                   # Android-specific config
├── pubspec.yaml              # Dependencies
├── README.md                 # Documentation
└── SETUP_GUIDE.md           # This file
```

## 🎯 Next Steps

1. **Test the app** on your device/emulator
2. **Customize the UI** as needed
3. **Add AI integration** for object detection
4. **Implement voice commands** for the mic button
5. **Add settings functionality** for the settings button

## 📞 Support

If you encounter issues:
1. Check the troubleshooting section above
2. Run `flutter doctor` to verify your setup
3. Check Flutter documentation: https://flutter.dev/docs
4. Create an issue in the project repository

---

**Happy coding! 🎉**
