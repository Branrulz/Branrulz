"""Render a batch of Z-Image-Turbo stills on the local ComfyUI (start-comfy.ps1 first).

Run it with ComfyUI's own Python, which has everything it needs:
  & "$env:LOCALAPPDATA\\Comfy-Desktop\\ComfyUI-Installs\\ComfyUI\\ComfyUI\\.venv\\Scripts\\python.exe" render.py shots.json

shots.json:
  {
    "folder": "recipebox",                 # subfolder of ComfyUI-Shared\\output
    "seeds": [20261207, 777, 4242, 9001],  # one take per seed
    "width": 1280, "height": 720,          # optional
    "shots": { "shot1": "prompt...", "shot2": "prompt..." }
  }
Each take is saved as <folder>/<shot>_s<seed>_00001_.png.
Add "only": ["shot3"] to render just some shots.
"""
import json, sys, time, urllib.request

URL = "http://127.0.0.1:8199"


def graph(text, seed, prefix, w, h):
    return {
        "1": {"class_type": "UNETLoader", "inputs": {"unet_name": "z_image_turbo_bf16.safetensors", "weight_dtype": "default"}},
        "2": {"class_type": "CLIPLoader", "inputs": {"clip_name": "qwen_3_4b.safetensors", "type": "lumina2", "device": "default"}},
        "3": {"class_type": "VAELoader", "inputs": {"vae_name": "ae.safetensors"}},
        "4": {"class_type": "ModelSamplingAuraFlow", "inputs": {"model": ["1", 0], "shift": 3}},
        "5": {"class_type": "CLIPTextEncode", "inputs": {"clip": ["2", 0], "text": text}},
        "6": {"class_type": "ConditioningZeroOut", "inputs": {"conditioning": ["5", 0]}},
        "7": {"class_type": "EmptySD3LatentImage", "inputs": {"width": w, "height": h, "batch_size": 1}},
        "8": {"class_type": "KSampler", "inputs": {"model": ["4", 0], "positive": ["5", 0], "negative": ["6", 0],
              "latent_image": ["7", 0], "seed": seed, "steps": 8, "cfg": 1.0,
              "sampler_name": "res_multistep", "scheduler": "simple", "denoise": 1.0}},
        "9": {"class_type": "VAEDecode", "inputs": {"samples": ["8", 0], "vae": ["3", 0]}},
        "10": {"class_type": "SaveImage", "inputs": {"images": ["9", 0], "filename_prefix": prefix}},
    }


def call(path, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(URL + path, data=data, headers={"Content-Type": "application/json"})
    return json.load(urllib.request.urlopen(req, timeout=30))


def main(cfg_path):
    cfg = json.load(open(cfg_path, encoding="utf-8"))
    folder, seeds = cfg.get("folder", "renders"), cfg["seeds"]
    w, h = cfg.get("width", 1280), cfg.get("height", 720)
    shots = {k: v for k, v in cfg["shots"].items() if not cfg.get("only") or k in cfg["only"]}

    pending = {}
    for name, text in shots.items():
        for seed in seeds:
            r = call("/prompt", {"prompt": graph(text, seed, f"{folder}/{name}_s{seed}", w, h)})
            pending[r["prompt_id"]] = f"{name} seed {seed}"
    print(f"queued {len(pending)}", flush=True)

    while pending:
        time.sleep(3)
        for pid in list(pending):
            try:
                hist = call(f"/history/{pid}")
            except Exception as e:
                print("ComfyUI stopped answering (crash?):", e, flush=True)
                sys.exit(1)
            if pid in hist:
                files = [i["filename"] for o in hist[pid].get("outputs", {}).values() for i in o.get("images", [])]
                print(pending.pop(pid), hist[pid]["status"]["status_str"], files, flush=True)
    print("DONE")


if __name__ == "__main__":
    main(sys.argv[1])
