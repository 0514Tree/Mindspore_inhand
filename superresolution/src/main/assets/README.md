# Super Resolution Model Placeholder

This directory should contain the quantized super resolution model file.

## Required File

**File Name**: `super_resolution_quantized.ms`

## How to Get the Model

### Option 1: Use Pre-trained Model (Recommended)

1. Download ESRGAN model from MindSpore Model Zoo:
   ```
   https://gitee.com/mindspore/models/tree/master/research/cv/ESRGAN
   ```

2. Convert to MindSpore Lite format:
   ```bash
   ./converter_lite \
       --fmk=MINDIR \
       --modelFile=esrgan.mindir \
       --outputFile=super_resolution_quantized.ms \
       --quantType=PostTraining
   ```

### Option 2: Train Your Own Model

1. Train ESRGAN model using MindSpore
2. Apply INT8 quantization
3. Export to .ms format

See `SUPER_RESOLUTION_GUIDE.md` for detailed instructions.

## Model Specifications

- **Input**: 128x128 RGB image
- **Output**: 256x256 RGB image (2x upscaling)
- **Format**: MindSpore Lite (.ms)
- **Quantization**: INT8
- **Size**: < 10MB (target)

## Note

The app will fail to load the model if this file is missing.
Please ensure the model file is present before running the app.
