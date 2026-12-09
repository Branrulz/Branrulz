# AI video playbook

How we make realistic AI stills and clips for app commercials on this PC, and the rules we learned the hard way. It was written during the Recipe Box commercial (Dec 2026), but none of it is specific to that app: start any new video idea here.

- `start-comfy.ps1`: starts ComfyUI without a window, with the crash fix applied.
- `render.py`: queues a batch of shots × seeds, waits, and reports each result.
- `animate.py`: turns approved stills into 5-second video clips with Wan 2.2 (image-to-video).
- `upscale.py`: sharpens motion clips to 1920×1080 with Real-ESRGAN x4plus (`models\upscale_models\RealESRGAN_x4plus.safetensors`, 67 MB, from Comfy-Org/Real-ESRGAN_repackaged). Stop the headless ComfyUI first. About 1.5 minutes per 5-second clip. A blend of 80% AI and 20% plain resize keeps skin from looking waxy. Then run `make-film.py` with width 1920 and height 1080.
- `make-sheet.py`: puts every take side by side so you can pick the best one.
- `make-film.py`: cuts motion clips, stills, app screenshots, a phone-to-phone tap animation (from real app screens) and an end card into an MP4, with camera moves on stills, crossfades and voice lines (example: `recipe-box-android/play-store/film/edit-draft2.json`).
- `examples/recipe-box-shots.json`: the Recipe Box shot list, as a working example.

---

## 1. The machine

| Part | What we have |
|---|---|
| GPU | AMD Radeon RX 9070 XT, 16 GB (driver 32.0.32029.2010) |
| CPU / RAM | Ryzen 9 5950X, 64 GB |
| ComfyUI | Comfy Desktop, standalone **win-amd** build, ComfyUI 0.47.3, torch 2.12.0+rocm7.14.0 |
| Install | `%LOCALAPPDATA%\Comfy-Desktop\ComfyUI-Installs\ComfyUI` |
| Models | `%LOCALAPPDATA%\Comfy-Desktop\ComfyUI-Shared\models` |
| Output | `%LOCALAPPDATA%\Comfy-Desktop\ComfyUI-Shared\output` (the app's history shows these too) |

Everything renders locally on the GPU. Nothing goes to the cloud.

### The crash fix (required on this card)
ComfyUI crashed with `0xC0000005` in `libhipblaslt.dll`. Half-precision math was fine; **float32 matrix math crashed**. Setting one switch wasn't enough, because rocBLAS calls hipBLASLt itself. **Both** of these user environment variables must be `0`:

```
TORCH_BLAS_PREFER_HIPBLASLT=0
ROCBLAS_USE_HIPBLASLT=0
```

They're set on this PC. On a new PC, set them, then fully quit and reopen Comfy Desktop. If a crash comes back after a driver or ComfyUI update, check these first.

### Running it
- **Comfy Desktop app**: the normal window. Fine for trying things by hand.
- **Headless** (`start-comfy.ps1`, port 8199): the same install with no window. Claude uses this to queue batches with `render.py`.
- Never run both at once: they fight over the GPU.

---

## 2. Models

| Job | Model | Notes |
|---|---|---|
| Stills | **Z-Image-Turbo** bf16 (`z_image_turbo_bf16.safetensors`) + `qwen_3_4b` text encoder (type `lumina2`) + `ae` VAE | Photoreal, fast, and it **can write real text** when you quote it. |
| Video | **Wan 2.2 14B image-to-video, GGUF** | 832×480, 81 frames (~5 s at 16 fps), upscale afterwards. |
| Avoid | Wan 2.2 **5B** | Corrupts output on this card. |
| Voice | Kokoro (Apache 2.0) | |
| Music | ACE-Step (Apache 2.0), or a track whose license allows ads | |
| Edit | Kdenlive or Shotcut (free), or DaVinci Resolve | |

### Still settings that work (Z-Image-Turbo)
`ModelSamplingAuraFlow` shift **3** → `KSampler` **8 steps, cfg 1.0, res_multistep, simple**, `EmptySD3LatentImage` **1280×720**, negative = `ConditioningZeroOut` of the positive. About 15–20 s per image here. `render.py` builds exactly this graph.

### Video settings that work (Wan 2.2 14B image-to-video, tested Dec 2026)
`animate.py` builds this graph. Files (about 29 GB, in `ComfyUI-Shared\models`):
- `diffusion_models\Wan2.2-I2V-A14B-HighNoise-Q4_K_M.gguf` and `...-LowNoise-Q4_K_M.gguf` (QuantStack on Hugging Face, 9.65 GB each)
- `text_encoders\umt5_xxl_fp8_e4m3fn_scaled.safetensors`, `vae\wan_2.1_vae.safetensors`
- `loras\wan2.2_i2v_lightx2v_4steps_lora_v1_high_noise.safetensors` and `..._low_noise` (repo `Comfy-Org/Wan-2.2`, formerly `Wan_2.2_ComfyUI_Repackaged`)
- Add-on: `custom_nodes\ComfyUI-GGUF` (city96), plus `pip install gguf` in ComfyUI's venv.

Graph: UnetLoaderGGUF → 4-step LoRA (1.0) → ModelSamplingSD3 shift **5**, for both halves. WanImageToVideo **832×480, 81 frames** (16 fps, about 5 s). KSamplerAdvanced high-noise steps 0–2, then low-noise steps 2–4: **4 steps, cfg 1, euler, simple**. Frames are saved as PNGs and joined with ffmpeg.

**Time on the RX 9070 XT: about 18 minutes per clip** (about 3½ minutes per step), plus about 13 minutes to load the models for the first clip. Queue a batch overnight.

Motion prompt: repeat the cast description (hair, glasses, clothes) and describe one small action plus the camera ("steady camera with a very slow push in"). Gentle actions keep faces and hands intact. On Shot 5, seed 20261207 was natural, while seed 777 had both people lift their hands at the same moment, which looked staged. Render 2+ seeds per shot: across 10 Recipe Box takes, every shot had one usable take, but only 6 of 10 were clean. Problems to check frame by frame: handwriting stays sharp when the card moves gently, but **writing on a phone screen garbles** as the camera pushes in; stray marks can appear on paper; a person may **look into the camera** (add "she does not look at the camera" if it matters); printed patterns (a floral tin) can fade. Faces, clothes, glasses and hands held up well when the action was small. **Poses a still can't do can work as motion:** two phones back to back failed in 7 stills, but a clip that starts with the phones a hand's width apart (easy for a still) and prompts "they slowly bring their phones together until the backs touch" got a believable tap on both seeds (they still lean slightly at the top).

If a Hugging Face download crawls (about 1 MB/s), stop it and resume with `curl -C -`. It usually comes back at full speed.

### Video negative prompt
```
blurry, distorted face, extra fingers, deformed hands, warped phone, text, watermark, logo, cartoon, CGI, plastic skin, flicker, jump cut
```

---

## 3. Prompt rules (learned on real takes)

**Characters stay the same person**
1. Write each character once (age, hair, eyes, glasses, exact clothes) and paste that **same wording** into every prompt. Clothes do most of the work.
2. Approve one still as the **reference look** (Recipe Box: Shot 2, seed 20261207) and judge every other shot against it.
3. Ages drift. "Early 20s" came out as a teen, and "late 70s" sometimes came out 60. Pick the take that matches and say the age plainly ("about 16", "around 70").

**Hands and skin**
4. "Elderly hands" came out looking about 100 years old. Write **"softly aged hands of a healthy woman around 70, a few light wrinkles"**. Never use "elderly" alone on a close-up of hands.
4b. Best fix for hands (Dec 2026): **"smooth well-kept hands of a healthy woman in her early 60s, natural proportions, slender fingers, five fingers on each hand, neat short natural nails"**. On a person whose face is older, say "smooth well-kept hands that look younger than her age". All 8 takes came out with natural hands.
5. Say who wears rings ("simple gold wedding ring") and who doesn't ("no rings"), or rings show up on the wrong person.

**Text in the picture**
6. Z-Image writes whatever text you quote. To get a real recipe, quote **every line** exactly: `reading exactly: "Grandma Jo's Biscuits", then "2 cups flour", …`. Keep it short: 5–7 lines.
7. **Never put sizes, numbers or labels in a prompt unless you want them written.** "4x6 index card" came out with "4x6" written on the card. Say "small recipe index card" instead.
8. Say the paper's orientation ("held the wide way, landscape") and that the writing runs along it. It's still often ignored when the card is held in a hand. Lying flat on a counter works better.
9. **Avoid fractions and symbols in written text.** "1/2 cup" came out as "1 2 cup", and "3/4" came out garbled. Write "half cup butter" or use whole numbers ("2 cups flour", "1 egg").

**Composition and props**
10. Name the camera angle first: "top-down overhead", "over-the-shoulder", "eye-level side view".
11. Line props up with each other in words: "phone held sideways in landscape, lined up with the card's long edge". Phones in hands drift back to upright, so check every take.
12. Phone screens: say "screen facing away" or say what's on screen. Otherwise you get random fake UI.
13. Put real app screens in afterwards (screen recording or composite). Don't let AI draw the app.

**Know when AI can't do it**
14. Some poses are baked in from stock photos. "Two phones back to back" always came out as phones leaning together, touching only at the top corners. Seven takes and three rewrites didn't fix it. **If 2–3 rewrites don't fix a pose, film it for real** (or try a completely different staging, such as stacking the phones flat).
14b. **Reference photo (img2img)**: put a real photo of the pose in `ComfyUI-Shared\input` and set `init_image` + `denoise` in the shots file. At denoise **0.5** the pose stays, but so does the real room. At **0.65** you get the commercial look and upright parallel phones, but hands come out deformed and the gap widens. Above 0.8 the pose is lost. Shoot the reference in landscape (16:9) so the centre crop doesn't cut it off. For hands holding products it still wasn't good enough: film it.
15. Anything that shows how the product works (a tap-to-trade, a scan) should be real footage or an animation built from the real app screens (make-film's `tap` clip), so the ad is honest.

**Process**
16. Render **3–4 seeds per shot**, look at them side by side (`make-sheet.py`), and pick one. Write down the winning seed.
17. One change at a time. When a take is close, keep the seed and change only the wording.
18. An on-screen "created with AI" line is optional (Recipe Box dropped it). If the video goes on YouTube (a Play Store promo video is a YouTube link), tick YouTube's "altered or synthetic content" box when uploading, since the people are AI-made and look real.

---

## 4. Step by step for a new video

1. Write the script and shot list (template: `recipe-box-android/play-store/promo-video.md`).
2. Write the cast block (rules 1–5) and every shot's still prompt (rules 6–13).
3. Put the shots in a JSON file like `examples/recipe-box-shots.json`.
4. Close Comfy Desktop, then: `powershell -File start-comfy.ps1` (leave it running).
5. `python render.py examples\my-shots.json` (use ComfyUI's Python: see the top of `render.py`).
6. `python make-sheet.py <output folder> <prefix>`: pick winners, then rewrite the losers and repeat.
7. Turn the winning stills into clips with Wan 2.2 14B GGUF: copy each still into `ComfyUI-Shared\input`, list it in a clips file like `examples/recipe-box-clips.json`, and run `python animate.py <clips file>`. Or, for a quick draft, cut the stills straight into a film with `make-film.py` (camera moves only).
8. Film the real-product shots (rules 14–15) and record the real app screens.
9. Voice, music, sound effects, edit, end card, export 1080p.
