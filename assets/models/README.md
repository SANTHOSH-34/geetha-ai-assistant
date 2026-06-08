# Model Files for Scene Recognition

This directory should contain the following files for full scene recognition functionality:

## Required Files:

1. **mobilenet_v2_1.0_224.tflite** - TensorFlow Lite MobileNet model for object detection
2. **imagenet_labels.txt** - Labels file for the MobileNet model

## How to obtain these files:

### Option 1: Download from TensorFlow Hub
```bash
# Download MobileNet V2 model
wget https://storage.googleapis.com/download.tensorflow.org/models/mobilenet_v2_1.0_224.tflite

# Download ImageNet labels
wget https://storage.googleapis.com/download.tensorflow.org/models/imagenet_labels.txt
```

### Option 2: Use TensorFlow Lite Model Maker
```python
import tensorflow as tf
from tensorflow.keras.applications import MobileNetV2

# Load pre-trained MobileNetV2
model = MobileNetV2(weights='imagenet', input_shape=(224, 224, 3))

# Convert to TensorFlow Lite
converter = tf.lite.TFLiteConverter.from_keras_model(model)
tflite_model = converter.convert()

# Save the model
with open('mobilenet_v2_1.0_224.tflite', 'wb') as f:
    f.write(tflite_model)
```

## Current Status:
- The app currently uses mock object detection for demonstration
- Real TensorFlow Lite integration will be enabled once these files are added
- Text recognition (OCR) is fully functional using Google ML Kit

## Features Available:
✅ Text Recognition (OCR) using Google ML Kit  
✅ Text-to-Speech (TTS)  
✅ Voice Commands  
✅ Scene Analysis Logic  
✅ Mock Object Detection  
⏳ Real Object Detection (requires model files) 