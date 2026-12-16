# Downloads the pretrained PlantVillage MobileNetV2 ONNX model from Hugging Face
$ErrorActionPreference = "Stop"

$ModelDir = Join-Path $PSScriptRoot "..\models"
New-Item -ItemType Directory -Force -Path $ModelDir | Out-Null

$BaseUrl = "https://huggingface.co/onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX/resolve/main"
$Files = @{
    "plant_disease_mobilenetv2.onnx" = "$BaseUrl/onnx/model.onnx"
    "config.json" = "$BaseUrl/config.json"
    "preprocessor_config.json" = "$BaseUrl/preprocessor_config.json"
}

foreach ($Name in $Files.Keys) {
    $Target = Join-Path $ModelDir $Name
    Write-Host "Downloading $Name..."
    Invoke-WebRequest -Uri $Files[$Name] -OutFile $Target -UseBasicParsing
    Write-Host "Saved $Target ($((Get-Item $Target).Length) bytes)"
}
Write-Host "Model setup complete."
