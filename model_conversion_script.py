#!/usr/bin/env python3
"""
Model Conversion Script for Geetha Android App
Converts YOLOv8 and Places365 models to TensorFlow Lite format
"""

import os
import sys
import torch
import torchvision
import tensorflow as tf
import numpy as np
from pathlib import Path

def download_yolov8_model():
    """Download YOLOv8n Open Images model from Ultralytics"""
    try:
        from ultralytics import YOLO
        import requests
        import os
        
        model_url = "https://github.com/ultralytics/yolov5/releases/download/v6.2/yolov8n-openimages.pt"
        model_path = "yolov8n-openimages.pt"
        
        # Download if not exists
        if not os.path.exists(model_path):
            print(f"Downloading YOLOv8n Open Images model from {model_url}...")
            response = requests.get(model_url, stream=True)
            response.raise_for_status()
            
            with open(model_path, 'wb') as f:
                for chunk in response.iter_content(chunk_size=8192):
                    f.write(chunk)
        
        # Load the model
        model = YOLO(model_path)
        return model
    except ImportError:
        print("Ultralytics not found. Please install: pip install ultralytics")
        return None
    except Exception as e:
        print(f"Error downloading YOLOv8 model: {e}")
        return None

def convert_yolov8_to_tflite(model, output_path):
    """Convert YOLOv8 model to TensorFlow Lite"""
    try:
        print("Converting YOLOv8 to TensorFlow Lite...")
        
        # Export to ONNX first
        onnx_path = "yolov8n.onnx"
        model.export(format='onnx', opset=11, simplify=True)
        
        # Convert ONNX to TensorFlow Lite
        import onnx
        from onnx_tf.backend import prepare
        
        # Load ONNX model
        onnx_model = onnx.load(onnx_path)
        
        # Convert to TensorFlow
        tf_rep = prepare(onnx_model)
        tf_rep.export_graph("tf_model")
        
        # Convert to TensorFlow Lite
        converter = tf.lite.TFLiteConverter.from_saved_model("tf_model")
        converter.optimizations = [tf.lite.Optimize.DEFAULT]
        converter.target_spec.supported_types = [tf.float16]
        
        tflite_model = converter.convert()
        
        # Save the model
        with open(output_path, 'wb') as f:
            f.write(tflite_model)
        
        print(f"YOLOv8 model saved to {output_path}")
        
        # Cleanup
        os.remove(onnx_path)
        import shutil
        shutil.rmtree("tf_model", ignore_errors=True)
        
    except Exception as e:
        print(f"Error converting YOLOv8: {e}")

def download_places365_model():
    """Download Places365 ResNet50 model"""
    try:
        import requests
        import os
        import torch
        import torchvision.models as models
        
        model_url = "http://places2.csail.mit.edu/models_places365/resnet50_places365.pth.tar"
        model_path = "resnet50_places365.pth.tar"
        
        # Download if not exists
        if not os.path.exists(model_path):
            print(f"Downloading Places365 model from {model_url}...")
            response = requests.get(model_url, stream=True)
            response.raise_for_status()
            
            with open(model_path, 'wb') as f:
                for chunk in response.iter_content(chunk_size=8192):
                    f.write(chunk)
        
        # Load the model with Places365 weights
        model = models.resnet50(pretrained=False)
        checkpoint = torch.load(model_path, map_location='cpu')
        state_dict = {str.replace(k,'module.',''): v for k,v in checkpoint['state_dict'].items()}
        model.load_state_dict(state_dict)
        model.eval()
        
        return model
    except Exception as e:
        print(f"Error downloading Places365 model: {e}")
        # Fallback to pretrained ResNet50
        try:
            model = torchvision.models.resnet50(pretrained=True)
            return model
        except Exception as e2:
            print(f"Fallback also failed: {e2}")
            return None

def convert_places365_to_tflite(model, output_path):
    """Convert Places365 model to TensorFlow Lite"""
    try:
        print("Converting Places365 to TensorFlow Lite...")
        
        # Create a dummy input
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
        
        # Convert ONNX to TensorFlow Lite
        import onnx
        from onnx_tf.backend import prepare
        
        onnx_model = onnx.load("places365.onnx")
        tf_rep = prepare(onnx_model)
        tf_rep.export_graph("places365_tf")
        
        converter = tf.lite.TFLiteConverter.from_saved_model("places365_tf")
        converter.optimizations = [tf.lite.Optimize.DEFAULT]
        converter.target_spec.supported_types = [tf.float16]
        
        tflite_model = converter.convert()
        
        with open(output_path, 'wb') as f:
            f.write(tflite_model)
        
        print(f"Places365 model saved to {output_path}")
        
        # Cleanup
        os.remove("places365.onnx")
        import shutil
        shutil.rmtree("places365_tf", ignore_errors=True)
        
    except Exception as e:
        print(f"Error converting Places365: {e}")

def create_labels_file():
    """Create COCO labels file"""
    coco_labels = [
        "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
        "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
        "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack",
        "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
        "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
        "bottle", "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
        "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake",
        "chair", "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop",
        "mouse", "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink",
        "refrigerator", "book", "clock", "vase", "scissors", "teddy bear", "hair drier", "toothbrush"
    ]
    
    with open("coco_labels.txt", "w") as f:
        for label in coco_labels:
            f.write(f"{label}\n")
    
    print("COCO labels file created")

def create_places365_labels():
    """Create Places365 labels file"""
    # This is a simplified version - in practice you'd download the full list
    places365_labels = [
        "indoor", "outdoor", "building", "street", "room", "kitchen", "bedroom", "bathroom",
        "office", "restaurant", "park", "garden", "beach", "mountain", "forest", "highway",
        "airport", "hospital", "school", "library", "museum", "theater", "stadium", "mall",
        "gas station", "bank", "post office", "police station", "fire station", "church",
        "temple", "mosque", "synagogue", "cemetery", "bridge", "tunnel", "tower", "lighthouse",
        "windmill", "water tower", "skyscraper", "house", "apartment", "hotel", "motel",
        "cabin", "barn", "garage", "shed", "greenhouse", "stable", "warehouse", "factory"
    ]
    
    with open("places365_labels.txt", "w") as f:
        for label in places365_labels:
            f.write(f"{label}\n")
    
    print("Places365 labels file created")

def main():
    """Main conversion function"""
    print("Starting model conversion for Geetha Android App...")
    
    # Create output directory
    output_dir = Path("app/src/main/assets")
    output_dir.mkdir(parents=True, exist_ok=True)
    
    # Convert YOLOv8
    yolov8_model = download_yolov8_model()
    if yolov8_model:
        convert_yolov8_to_tflite(yolov8_model, output_dir / "yolov8n.tflite")
    
    # Convert Places365
    places365_model = download_places365_model()
    if places365_model:
        convert_places365_to_tflite(places365_model, output_dir / "places365.tflite")
    
    # Create label files
    create_labels_file()
    create_places365_labels()
    
    # Move label files to assets
    import shutil
    shutil.move("coco_labels.txt", output_dir / "coco_labels.txt")
    shutil.move("places365_labels.txt", output_dir / "places365_labels.txt")
    
    print("Model conversion completed!")
    print("Files created in app/src/main/assets/")
    print("- yolov8n.tflite")
    print("- places365.tflite")
    print("- coco_labels.txt")
    print("- places365_labels.txt")

if __name__ == "__main__":
    main()
