# Starts ComfyUI without a window on http://127.0.0.1:8199, with the AMD crash fix.
# Close the Comfy Desktop app first: two copies fight over the GPU.
# Stop it with Ctrl+C (or close this window).

$ErrorActionPreference = "Stop"
if (Get-Process | Where-Object { $_.Path -like "*Comfy Desktop*" }) {
    Write-Host "Comfy Desktop is open. Close it first, then run this again."; exit 1
}

# Both must be 0 on the RX 9070 XT, or float32 matmuls crash in libhipblaslt.dll.
$env:TORCH_BLAS_PREFER_HIPBLASLT = "0"
$env:ROCBLAS_USE_HIPBLASLT = "0"

$install = "$env:LOCALAPPDATA\Comfy-Desktop\ComfyUI-Installs\ComfyUI\ComfyUI"
$shared  = "$env:LOCALAPPDATA\Comfy-Desktop\ComfyUI-Shared"
$paths   = Get-ChildItem "$env:APPDATA\Comfy Desktop\instance-model-paths\*.yaml" | Select-Object -First 1

Set-Location $install
& "$install\.venv\Scripts\python.exe" main.py --listen 127.0.0.1 --port 8199 `
    --extra-model-paths-config $paths.FullName `
    --output-directory "$shared\output" --input-directory "$shared\input"
