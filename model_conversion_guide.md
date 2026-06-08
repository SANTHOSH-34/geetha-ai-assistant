# Model Conversion Guide for Geetha

This guide explains how to convert YOLOv8 and Places365 models to TensorFlow Lite format for use in the Geetha Android app.

## Prerequisites

Install the required Python packages:

```bash
pip install ultralytics torch torchvision tensorflow onnx onnx-tf pillow numpy
```

## YOLOv8 Model Conversion

### 1. Download YOLOv8n Model

```python
from ultralytics import YOLO

# Download and load YOLOv8n model
model = YOLO('yolov8n.pt')
```

### 2. Convert to ONNX

```python
# Export to ONNX format
model.export(format='onnx', opset=11, simplify=True)
```

### 3. Convert ONNX to TensorFlow Lite

```python
import onnx
from onnx_tf.backend import prepare
import tensorflow as tf

# Load ONNX model
onnx_model = onnx.load('yolov8n.onnx')

# Convert to TensorFlow
tf_rep = prepare(onnx_model)
tf_rep.export_graph("tf_model")

# Convert to TensorFlow Lite
converter = tf.lite.TFLiteConverter.from_saved_model("tf_model")
converter.optimizations = [tf.lite.Optimize.DEFAULT]
converter.target_spec.supported_types = [tf.float16]

tflite_model = converter.convert()

# Save the model
with open('yolov8n.tflite', 'wb') as f:
    f.write(tflite_model)
```

## Places365 Model Conversion

### 1. Download Places365 Model

```python
import torch
import torchvision.models as models

# Load ResNet50 model (you can replace with actual Places365 weights)
model = models.resnet50(pretrained=True)
model.eval()
```

### 2. Convert to ONNX

```python
import torch

# Create dummy input
dummy_input = torch.randn(1, 3, 224, 224)

# Export to ONNX
torch.onnx.export(
    model,
    dummy_input,
    "places365.onnx",
    export_params=True,
    opset_version=11,
    do_constant_folding=True,
    input_names=['input'],
    output_names=['output'],
    dynamic_axes={'input': {0: 'batch_size'},
                 'output': {0: 'batch_size'}}
)
```

### 3. Convert ONNX to TensorFlow Lite

```python
import onnx
from onnx_tf.backend import prepare
import tensorflow as tf

# Load ONNX model
onnx_model = onnx.load("places365.onnx")

# Convert to TensorFlow
tf_rep = prepare(onnx_model)
tf_rep.export_graph("places365_tf")

# Convert to TensorFlow Lite
converter = tf.lite.TFLiteConverter.from_saved_model("places365_tf")
converter.optimizations = [tf.lite.Optimize.DEFAULT]
converter.target_spec.supported_types = [tf.float16]

tflite_model = converter.convert()

# Save the model
with open('places365.tflite', 'wb') as f:
    f.write(tflite_model)
```

## Label Files

### COCO Labels (for YOLOv8)

Create `coco_labels.txt` with the 80 COCO class names:

```
person
bicycle
car
motorcycle
airplane
bus
train
truck
boat
...
```

### Places365 Labels

Create `places365_labels.txt` with Places365 class names:

```
indoor
outdoor
building
street
room
kitchen
bedroom
...
```

## File Placement

Place the converted files in the Android project:

```
app/src/main/assets/
├── yolov8n.tflite
├── places365.tflite
├── coco_labels.txt
└── places365_labels.txt
```

## Optimization Tips

### 1. Quantization

For smaller model size and faster inference:

```python
converter.optimizations = [tf.lite.Optimize.DEFAULT]
converter.target_spec.supported_types = [tf.float16]
```

### 2. GPU Delegate

Enable GPU acceleration in Android:

```kotlin
val options = Interpreter.Options()
options.addDelegate(GpuDelegate())
interpreter = Interpreter(modelFile, options)
```

### 3. Model Size Optimization

- Use smaller models (YOLOv8n instead of YOLOv8l)
- Enable quantization
- Remove unnecessary layers
- Use model pruning

## Troubleshooting

### Common Issues

1. **ONNX Conversion Errors**
   - Check PyTorch and ONNX versions compatibility
   - Simplify model architecture
   - Use supported operations

2. **TensorFlow Lite Conversion Errors**
   - Verify ONNX model is valid
   - Check input/output shapes
   - Use compatible opset version

3. **Android Loading Errors**
   - Verify file paths
   - Check model file integrity
   - Ensure proper permissions

### Performance Optimization

1. **Model Size**: Smaller models load faster
2. **Quantization**: Reduces memory usage
3. **GPU Delegate**: Faster inference on supported devices
4. **Threading**: Use multiple threads for inference

## Alternative Models

### Object Detection
- YOLOv8s, YOLOv8m (larger, more accurate)
- EfficientDet (mobile-optimized)
- MobileNet SSD (lightweight)

### Scene Recognition
- MobileNet (faster inference)
- EfficientNet (better accuracy)
- Custom trained models

## Testing

Test the converted models:

```python
import tensorflow as tf
import numpy as np

# Load and test model
interpreter = tf.lite.Interpreter(model_path="yolov8n.tflite")
interpreter.allocate_tensors()

# Test with dummy input
input_data = np.random.random((1, 640, 640, 3)).astype(np.float32)
interpreter.set_tensor(interpreter.get_input_details()[0]['index'], input_data)
interpreter.invoke()

# Get output
output_data = interpreter.get_tensor(interpreter.get_output_details()[0]['index'])
print("Model test successful!")
```

## Resources

- [TensorFlow Lite Guide](https://www.tensorflow.org/lite)
- [ONNX Documentation](https://onnx.ai/)
- [Ultralytics YOLOv8](https://github.com/ultralytics/ultralytics)
- [Places365 Dataset](http://places2.csail.mit.edu/)

---

This guide provides the essential steps for converting models for the Geetha app. For production use, consider additional optimization and testing.
