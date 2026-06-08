# Geetha Flutter App

This is a Flutter implementation of the Geetha app UI, recreating the exact layout and visual style from the reference image.

## Features

- **Camera Preview**: Full-screen camera background with fallback gradient
- **Object Detection Display**: White pill-shaped bar showing detection status
- **Passive Mode Toggle**: Switch to control passive mode functionality
- **Control Buttons**: Emergency (red), Microphone (black circle), and Settings (blue) buttons
- **Responsive Design**: Adapts to different screen sizes
- **Enhanced Styling**: Gradients, shadows, and modern UI elements

## UI Components

### Top Section
- **App Title**: "Geetha" in elegant serif font
- **Detection Bar**: White rounded rectangle showing detection status (e.g., "Car Detected")

### Middle Section
- **Camera Preview Area**: Main content area with camera feed or placeholder

### Bottom Section
- **Passive Mode**: Label with toggle switch
- **Button Row**: Three buttons in horizontal layout
  - Emergency (red gradient)
  - Microphone (black circle with blue icon)
  - Settings (blue gradient)

## Setup Instructions

### Prerequisites
- Flutter SDK (3.0.0 or higher)
- Android Studio / VS Code
- Android device or emulator

### Installation

1. **Install Dependencies**
   ```bash
   flutter pub get
   ```

2. **Run the App**
   ```bash
   flutter run
   ```

### Permissions

The app requires camera permission. The permission request is handled automatically on app startup.

## Dependencies

- `camera: ^0.10.5+5` - Camera functionality
- `permission_handler: ^11.0.1` - Permission management
- `cupertino_icons: ^1.0.2` - UI icons

## File Structure

```
lib/
├── main.dart                    # App entry point
└── screens/
    ├── geetha_screen.dart       # Basic implementation
    └── geetha_screen_enhanced.dart  # Enhanced version with better styling
```

## Customization

### Colors
- Primary Blue: `#3B82F6`
- Emergency Red: `#DC2626`
- Background Gradients: Various blue shades

### Styling
- Rounded corners for buttons and containers
- Drop shadows for depth
- Gradient backgrounds for buttons
- Times New Roman font for app title

## Notes

- The app uses a `Stack` widget to overlay UI elements on the camera preview
- Fallback background is shown when camera is not available
- All buttons are fully functional and ready for action handlers
- The design is responsive and works on different screen sizes

## Troubleshooting

1. **Camera not working**: Ensure camera permissions are granted
2. **UI not displaying correctly**: Check if all dependencies are installed
3. **Build errors**: Run `flutter clean` and `flutter pub get`

## Future Enhancements

- Real object detection integration
- Voice recognition for microphone button
- Settings screen implementation
- Emergency functionality
- Camera filters and effects 