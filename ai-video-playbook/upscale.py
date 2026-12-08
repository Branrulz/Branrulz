"""Upscale motion clips (from animate.py) to 1080p with Real-ESRGAN x4plus, frame by frame on the GPU.

Stop the headless ComfyUI first (it holds the GPU), then run with ComfyUI's own Python:
  $env:TORCH_BLAS_PREFER_HIPBLASLT="0"; $env:ROCBLAS_USE_HIPBLASLT="0"
  & "$env:LOCALAPPDATA\\Comfy-Desktop\\ComfyUI-Installs\\ComfyUI\\ComfyUI\\.venv\\Scripts\\python.exe" upscale.py out_dir clip1.mp4 clip2.mp4 ...

Each clip.mp4 becomes out_dir/clip.mp4 at 1920x1080 (16 fps, same length). The model's 4x output is scaled
down to cover 1920x1080 and centre-cropped. "--mix 0.8" blends 80% AI upscale with 20% plain Lanczos,
which keeps some natural skin and film grain (Real-ESRGAN alone can look waxy). Needs ffmpeg on PATH.

Model: models/upscale_models/RealESRGAN_x4plus.safetensors (Comfy-Org/Real-ESRGAN_repackaged, 67 MB).
"""
import argparse, os, subprocess
import numpy as np
import torch
from PIL import Image
from safetensors.torch import load_file
from spandrel import ModelLoader

MODEL = os.path.join(os.environ["LOCALAPPDATA"], "Comfy-Desktop", "ComfyUI-Shared", "models", "upscale_models",
                     "RealESRGAN_x4plus.safetensors")
W, H = 1920, 1080


def read_frames(path):
    probe = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height",
                            "-of", "csv=p=0", path], capture_output=True, text=True, check=True).stdout.strip()
    w, h = map(int, probe.split(","))
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", path, "-f", "rawvideo", "-pix_fmt", "rgb24", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.uint8).reshape(-1, h, w, 3)


def cover(img):
    s = max(W / img.width, H / img.height)
    img = img.resize((round(img.width * s), round(img.height * s)), Image.LANCZOS)
    x, y = (img.width - W) // 2, (img.height - H) // 2
    return img.crop((x, y, x + W, y + H))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("out_dir")
    ap.add_argument("clips", nargs="+")
    ap.add_argument("--mix", type=float, default=0.8)
    a = ap.parse_args()
    os.makedirs(a.out_dir, exist_ok=True)

    dev = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    model = ModelLoader().load_from_state_dict(load_file(MODEL)).to(dev).eval().half()

    for clip in a.clips:
        frames = read_frames(clip)
        out = os.path.join(a.out_dir, os.path.basename(clip))
        ff = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24",
                               "-s", f"{W}x{H}", "-r", "16", "-i", "-", "-c:v", "libx264", "-preset", "slow",
                               "-crf", "15", "-pix_fmt", "yuv420p", out], stdin=subprocess.PIPE)
        for i, f in enumerate(frames):
            t = torch.from_numpy(f.copy()).permute(2, 0, 1)[None].to(dev).half() / 255
            with torch.no_grad():
                up = model(t).clamp(0, 1)[0].permute(1, 2, 0).float().cpu().numpy()
            ai = cover(Image.fromarray((up * 255).round().astype(np.uint8)))
            plain = cover(Image.fromarray(f))
            mixed = Image.blend(plain, ai, a.mix)
            ff.stdin.write(np.asarray(mixed).tobytes())
            if i % 20 == 0:
                print(f"{os.path.basename(clip)}: frame {i + 1}/{len(frames)}", flush=True)
        ff.stdin.close()
        ff.wait()
        print("wrote", out, flush=True)


if __name__ == "__main__":
    main()
