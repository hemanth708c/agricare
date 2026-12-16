# AgriCare Plant Disease ONNX Model

## Source & Attribution
- **ONNX Repository**: `onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX` (Hugging Face)
- **Fine-Tuned Model**: `linkanjarad/mobilenet_v2_1.0_224-plant-disease-identification`
- **Base Architecture**: `google/mobilenet_v2_1.0_224` (MobileNetV2)
- **Reference Dataset**: PlantVillage Dataset (`spMohanty/PlantVillage-Dataset` / Kaggle New Plant Diseases Dataset, 38 classes)
- **Reported Evaluation Accuracy (by upstream author)**: 95.41% on PlantVillage validation split (note: lab/controlled background dataset; real field lighting varies).
- **License**: See upstream Hugging Face model card (`license: other`).

> **Note**: AgriCare uses this pretrained model strictly for inference via ONNX Runtime Java and does **not** claim to have trained the model from scratch.

## Tensor & Preprocessing Contract
Verified directly from `models/config.json`, `models/preprocessor_config.json`, and ONNX graph inspection:
- **Input tensor**: `pixel_values`, shape `[batch_size, 3, 224, 224]`, type `float32` (RGB, NCHW)
- **Resize**: Shortest edge resized to `256` (bilinear/bicubic), then center-cropped to `224 x 224`
- **Normalization**: `rescale = 1/255.0`, `mean = [0.5, 0.5, 0.5]`, `std = [0.5, 0.5, 0.5]` -> `(pixel / 255.0 - 0.5) / 0.5` in `[-1.0, 1.0]`
- **Output tensor**: `logits`, shape `[batch_size, 38]`, type `float32`

## Setup
Run `scripts/download-model.ps1` (or download `onnx/model.onnx` from the Hugging Face repo above) to place `plant_disease_mobilenetv2.onnx` inside `models/`.
If the `.onnx` file is not present at runtime, `DiseaseDetectionService` enters an explicit **Demonstration Fallback Mode** (`demoMode = true`) and clearly warns the user that genuine AI inference is unavailable until the model file is configured.
