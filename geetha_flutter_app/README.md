# Geetha AI Assistant - Flutter App

A Flutter application that creates an AI assistant interface with live camera preview and object detection capabilities.

## Features

- **Live Camera Preview**: Full-screen camera feed as background
- **Sanskrit-style Typography**: Uses Google Fonts for authentic "Geetha" branding
- **Object Detection Display**: Shows detected objects/scenes dynamically
- **Passive Mode Toggle**: Gradient blue switch for passive monitoring
- **Three Action Buttons**: Emergency (red), Voice Mic (black), Settings (blue)
- **Responsive Design**: Optimized for mobile devices

## Screenshots

The app features:
- Full-screen camera preview background
- "Geetha" title in Sanskrit-style font with light grey background box
- Dynamic object detection text (e.g., "Tree") with white background box
- Passive mode toggle with gradient styling
- Three action buttons: Emergency (red rounded rectangle), Voice Mic (black circle), Settings (blue rounded rectangle)

## Setup Instructions

### Prerequisites

- Flutter SDK (3.0.0 or higher)
- Dart SDK
- Android Studio / VS Code
- Android device or emulator with camera

### Installation

1. **Install Flutter SDK**
   ```bash
   # Download Flutter from https://flutter.dev/docs/get-started/install
   # Add Flutter to your PATH
   flutter doctor
   ```

2. **Clone or navigate to the project**
   ```bash
   cd geetha_flutter_app
   ```

3. **Install dependencies**
   ```bash
   flutter pub get
   ```

4. **Run the app**
   ```bash
   flutter run
   ```

### Permissions

The app requires camera permission. The permission will be requested automatically when the app starts.

### Dependencies

- `camera: ^0.10.5+5` - Camera functionality
- `google_fonts: ^6.1.0` - Sanskrit-style typography
- `permission_handler: ^11.0.1` - Camera permissions
- `provider: ^6.1.1` - State management (optional)

## Project Structure

```
geetha_flutter_app/
├── lib/
│   ├── main.dart              # App entry point
│   └── screens/
│       └── geetha_screen.dart # Main Geetha UI screen
├── pubspec.yaml               # Dependencies and configuration
└── README.md                  # This file
```

## Customization

### Changing the Detected Object Text

In `lib/screens/geetha_screen.dart`, modify the `_detectedObject` variable:

```dart
String _detectedObject = "Your Detection Text";
```

### Modifying Button Actions

Each button has an `onTap` callback that you can customize:

```dart
onTap: () {
  // Your custom action here
},
```

### Styling Adjustments

- **Font**: Change the Google Font in the "Geetha" text
- **Colors**: Modify gradient colors in button decorations
- **Sizes**: Adjust button sizes and spacing

## Troubleshooting

### Camera Issues
- Ensure camera permission is granted
- Check if device has a camera
- Restart the app if camera doesn't initialize

### Build Issues
- Run `flutter clean` and `flutter pub get`
- Ensure all dependencies are compatible
- Check Flutter version compatibility

### Flutter Not Found
If you get "flutter: command not found":
1. Download Flutter SDK from https://flutter.dev/docs/get-started/install
2. Extract to a location (e.g., `C:\flutter`)
3. Add `C:\flutter\bin` to your PATH environment variable
4. Restart your terminal/command prompt
5. Run `flutter doctor` to verify installation

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Test thoroughly
5. Submit a pull request

## License

This project is licensed under the MIT License - see the LICENSE file for details.
