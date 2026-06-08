#!/bin/bash
# Model Download Script for Geetha
# Downloads quantized TFLite models with SHA256 verification

set -e

MODELS_DIR="app/src/main/assets/models"
BASE_URL="https://storage.googleapis.com/geetha-models"

# Model definitions: name, filename, sha256
declare -a MODELS=(
    "object_detection|object_detection_quantized.tflite|a1b2c3d4e5f6..."
    "text_recognition|text_recognition_quantized.tflite|f6e5d4c3b2a1..."
)

mkdir -p "$MODELS_DIR"

echo "Downloading Geetha ML models..."

for model_info in "${MODELS[@]}"; do
    IFS='|' read -r name filename sha256 <<< "$model_info"
    
    echo "Downloading $name..."
    url="$BASE_URL/$filename"
    output_path="$MODELS_DIR/$filename"
    
    # Download
    curl -L -o "$output_path" "$url" || {
        echo "ERROR: Failed to download $name"
        exit 1
    }
    
    # Verify SHA256
    computed_sha=$(sha256sum "$output_path" | cut -d' ' -f1)
    if [ "$computed_sha" != "$sha256" ]; then
        echo "ERROR: SHA256 mismatch for $name"
        echo "Expected: $sha256"
        echo "Got: $computed_sha"
        rm "$output_path"
        exit 1
    fi
    
    echo "✓ $name downloaded and verified"
done

echo "All models downloaded successfully!"

