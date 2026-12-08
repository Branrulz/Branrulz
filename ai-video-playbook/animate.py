"""Turn approved stills into short video clips with Wan 2.2 14B image-to-video (GGUF) on the local ComfyUI.

Start ComfyUI first (start-comfy.ps1), then run with ComfyUI's own Python:
  & "$env:LOCALAPPDATA\\Comfy-Desktop\\ComfyUI-Installs\\ComfyUI\\ComfyUI\\.venv\\Scripts\\python.exe" animate.py clips.json

clips.json:
  {
    "folder": "recipebox-video",          # subfolder of ComfyUI-Shared\\output
    "seeds": [20261207, 777],             # one take per seed
    "width": 832, "height": 480,          # Wan 2.2 14B sweet spot; multiples of 16
    "frames": 81,                         # 81 frames at 16 fps = about 5 s (must be 4n+1)
    "clips": {
      "shot5": {"image": "shot5.png",     # a file in ComfyUI-Shared\\input
                "motion": "they knead the dough together and laugh, ..."}
    }
  }
Each take's frames are saved as <folder>/<clip>_s<seed>_000NN_.png and joined into <folder>/<clip>_s<seed>.mp4
(16 fps; needs ffmpeg on PATH).
Add "only": ["shot5"] to render just some clips.

Needs: the ComfyUI-GGUF add-on, Wan2.2-I2V-A14B High/LowNoise GGUF, umt5_xxl_fp8_e4m3fn_scaled,
wan_2.1_vae and the lightx2v 4-step i2v LoRAs (see README section 2).
"""
import json, os, subprocess, sys, time, urllib.request

URL = "http://127.0.0.1:8199"
OUTPUT = os.path.join(os.environ["LOCALAPPDATA"], "Comfy-Desktop", "ComfyUI-Shared", "output")
NEGATIVE = ("blurry, distorted face, extra fingers, deformed hands, warped phone, text, watermark, logo, "
            "cartoon, CGI, plastic skin, flicker, jump cut, static image, morphing")


def graph(image, motion, seed, prefix, w, h, frames, steps=4, switch=2):
    return {
        "1": {"class_type": "UnetLoaderGGUF", "inputs": {"unet_name": "Wan2.2-I2V-A14B-HighNoise-Q4_K_M.gguf"}},
        "2": {"class_type": "UnetLoaderGGUF", "inputs": {"unet_name": "Wan2.2-I2V-A14B-LowNoise-Q4_K_M.gguf"}},
        "3": {"class_type": "LoraLoaderModelOnly", "inputs": {"model": ["1", 0], "strength_model": 1.0,
              "lora_name": "wan2.2_i2v_lightx2v_4steps_lora_v1_high_noise.safetensors"}},
        "4": {"class_type": "LoraLoaderModelOnly", "inputs": {"model": ["2", 0], "strength_model": 1.0,
              "lora_name": "wan2.2_i2v_lightx2v_4steps_lora_v1_low_noise.safetensors"}},
        "5": {"class_type": "ModelSamplingSD3", "inputs": {"model": ["3", 0], "shift": 5.0}},
        "6": {"class_type": "ModelSamplingSD3", "inputs": {"model": ["4", 0], "shift": 5.0}},
        "7": {"class_type": "CLIPLoader", "inputs": {"clip_name": "umt5_xxl_fp8_e4m3fn_scaled.safetensors",
              "type": "wan", "device": "default"}},
        "8": {"class_type": "CLIPTextEncode", "inputs": {"clip": ["7", 0], "text": motion}},
        "9": {"class_type": "CLIPTextEncode", "inputs": {"clip": ["7", 0], "text": NEGATIVE}},
        "10": {"class_type": "VAELoader", "inputs": {"vae_name": "wan_2.1_vae.safetensors"}},
        "11": {"class_type": "LoadImage", "inputs": {"image": image}},
        "12": {"class_type": "ImageScale", "inputs": {"image": ["11", 0], "upscale_method": "lanczos",
               "width": w, "height": h, "crop": "center"}},
        "13": {"class_type": "WanImageToVideo", "inputs": {"positive": ["8", 0], "negative": ["9", 0], "vae": ["10", 0],
               "start_image": ["12", 0], "width": w, "height": h, "length": frames, "batch_size": 1}},
        "14": {"class_type": "KSamplerAdvanced", "inputs": {"model": ["5", 0], "positive": ["13", 0], "negative": ["13", 1],
               "latent_image": ["13", 2], "add_noise": "enable", "noise_seed": seed, "steps": steps, "cfg": 1.0,
               "sampler_name": "euler", "scheduler": "simple", "start_at_step": 0, "end_at_step": switch,
               "return_with_leftover_noise": "enable"}},
        "15": {"class_type": "KSamplerAdvanced", "inputs": {"model": ["6", 0], "positive": ["13", 0], "negative": ["13", 1],
               "latent_image": ["14", 0], "add_noise": "disable", "noise_seed": seed, "steps": steps, "cfg": 1.0,
               "sampler_name": "euler", "scheduler": "simple", "start_at_step": switch, "end_at_step": 10000,
               "return_with_leftover_noise": "disable"}},
        "16": {"class_type": "VAEDecode", "inputs": {"samples": ["15", 0], "vae": ["10", 0]}},
        # Frames are saved as PNGs (lossless, ready for upscaling); mp4() joins them afterwards.
        "17": {"class_type": "SaveImage", "inputs": {"images": ["16", 0], "filename_prefix": prefix}},
    }


def mp4(files, folder, out_name, fps=16):
    """Join the saved frames into an MP4 next to them (needs ffmpeg on PATH)."""
    base = os.path.join(OUTPUT, folder)
    lst = os.path.join(base, out_name + ".txt")
    with open(lst, "w", encoding="utf-8") as f:
        for name in sorted(files):
            f.write(f"file '{os.path.join(base, name)}'\nduration {1 / fps}\n")
    out = os.path.join(base, out_name + ".mp4")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", lst,
                    "-r", str(fps), "-c:v", "libx264", "-crf", "16", "-pix_fmt", "yuv420p", out], check=True)
    os.remove(lst)
    return out


def call(path, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(URL + path, data=data, headers={"Content-Type": "application/json"})
    return json.load(urllib.request.urlopen(req, timeout=30))


def main(cfg_path):
    cfg = json.load(open(cfg_path, encoding="utf-8"))
    folder, seeds = cfg.get("folder", "video"), cfg["seeds"]
    w, h, frames = cfg.get("width", 832), cfg.get("height", 480), cfg.get("frames", 81)
    clips = {k: v for k, v in cfg["clips"].items() if not cfg.get("only") or k in cfg["only"]}

    pending, started = {}, time.time()
    for name, c in clips.items():
        for seed in seeds:
            r = call("/prompt", {"prompt": graph(c["image"], c["motion"], seed, f"{folder}/{name}_s{seed}", w, h, frames)})
            if r.get("node_errors"):
                print("rejected:", json.dumps(r["node_errors"])[:2000]); sys.exit(1)
            pending[r["prompt_id"]] = (f"{name} seed {seed}", f"{name}_s{seed}")
    print(f"queued {len(pending)}", flush=True)

    while pending:
        time.sleep(5)
        for pid in list(pending):
            try:
                hist = call(f"/history/{pid}")
            except Exception as e:
                print("ComfyUI stopped answering (crash?):", e, flush=True)
                sys.exit(1)
            if pid in hist:
                outs = hist[pid].get("outputs", {}).values()
                files = [i["filename"] for o in outs for i in o.get("images", [])]
                st = hist[pid]["status"]
                label, stem = pending.pop(pid)
                mins = f"{(time.time() - started) / 60:.1f} min"
                if st["status_str"] == "success" and files:
                    print(label, "success", len(files), "frames ->", mp4(files, folder, stem), mins, flush=True)
                else:
                    print(label, st["status_str"], mins, json.dumps(st.get("messages", []))[-1500:], flush=True)
    print("DONE")


if __name__ == "__main__":
    main(sys.argv[1])
