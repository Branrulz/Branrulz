# Recipe Box commercial

## Draft 2 (Dec 7, 2026): real motion

**Watch:** `recipe-box-commercial-draft2.mp4` (30.5 s, 1280×720, 30 fps, with voice). Cut: `edit-draft2.json`.

The five AI scenes are now 5-second motion clips made with Wan 2.2 14B image-to-video from the approved stills (`ai-video-playbook/animate.py`, prompts in `ai-video-playbook/examples/recipe-box-clips.json`). The picked takes are in `clips/`:

| Shot | Clip | What moves |
|---|---|---|
| 1 | `shot1_s20261207` | The card rises out of the tin, writing stays sharp |
| 2 | `shot2_s777` | Grandma points at the card, they lean in and laugh |
| 3 | `shot3_s777` (from 0.8 s) | Her thumb taps the shutter |
| 5 | `shot5_s20261207` | Kneading together, laughing |
| 6 | `shot6_s20261207` | They bring their phones together and hold them (the tap) |
| 7 | `shot7_s20261207` | She stirs, glances at the phone and smiles |

**The tap comes first (Dec 8).** Sharing by tapping phones is the main feature, so it now plays at 0:07, right after "…until you pass them on": Grandma and her granddaughter bring their phones together back to back (`clips/shot6_s20261207`, a Wan 2.2 clip from the still `stills/shot6m_side_s777.png`), then the real "Got it! From Grandma Jo" screen. The snap and the scanned card follow at 0:11. The script table in `../promo-video.md` has the new order. Up close the phones touch at the top and lean slightly instead of pressing flat; at normal size it reads as a tap. The earlier phones-only tap animation (make-film's `tap` clip) is no longer in the cut. The end card no longer has the "Scenes created with AI" line, and it uses the background-free box picture (`../images/recipe-box-cutout.png`, the same one on the app's Welcome screen).

The voice is still the draft 1 recording, with the lines moved to the new order. Draft-quality items 2, 3 and 5 below still apply. The clips are 832×480, scaled up to 720p, so a 1080p final needs an AI upscale first.

Rebuild: `python ..\..\..\ai-video-playbook\make-film.py edit-draft2.json`

**1080p:** `recipe-box-commercial-draft2-1080p.mp4` (1920×1080, about 30 MB), cut `edit-draft2-1080p.json`. The clips were upscaled with Real-ESRGAN x4plus, blended 80/20 with a plain resize to keep skin natural (`ai-video-playbook/upscale.py`, about 1.5 minutes per clip). The upscaled clips are in `clips/1080/`.

---

## Draft 1 (Dec 7, 2026)

**Watch:** `recipe-box-commercial-draft.mp4` (30.5 s, 1280×720, 30 fps, with voice)

Built overnight from the approved stills, without filming. Rebuild it at any time after changing `edit.json`:
```
python ..\..\..\ai-video-playbook\make-film.py edit.json
```
(Use ComfyUI's Python, with ffmpeg on PATH: see `ai-video-playbook/README.md`.)

## What's in it

| Time | Shot | Picture | Voice |
|---|---|---|---|
| 0:00 | 1 | Grandma's hands lift "Grandma Jo's Biscuits" from the tin (`shot1v4_s777`) | "Some recipes only live in one place…" |
| 0:04 | 2 | Grandma and granddaughter with the card (`shot2_test`, the approved look) | "…until you pass them on." |
| 0:08 | 3 | Top-down: she snaps the card, phone and card both upright (`shot3v5_s777`) | "Snap a photo, and Recipe Box turns it into a card." |
| 0:11 | 4 | **Real app screen:** the scanned card, "Grandma Jo's Biscuits" | |
| 0:13 | 5 | Baking together, Grandma in her glasses (`shot5v3_s20261207`) | "Keep every recipe, and every story behind it." |
| 0:17 | 6 | **Real app screen:** "Got it! Grandma Jo's Biscuits, From Grandma Jo", pushing in | "Share one by tapping phones." |
| 0:20 | 7 | Years later, her own kitchen (`shot7_s777`) | "So it's always there when you need it." |
| 0:25 | 8 | End card: icon, "Keep the recipes. Keep the stories.", "Free on Google Play" | "Recipe Box. Free on Google Play." |

The app screens are real: they're rendered from the app's own code by the screenshot tests (`app/src/test/.../PromoScreens.kt`), with the same recipe as the AI card.

## Draft-quality parts (decide in the morning)

1. **Motion.** The stills move with slow camera pushes and pans, not real motion. For real movement (hands moving, flour drifting, steam), I can install **Wan 2.2 14B image-to-video (GGUF)**. It's a large download (roughly 10–20 GB of model files from Hugging Face), so it needs your OK first.
2. **Voice.** This is Windows' built-in "Zira" voice as a placeholder. Better options: a family member reading the 7 lines (best), or the free **Kokoro** voice (a small download, needs your OK).
3. **Music.** None yet. Options: the free **ACE-Step** music model (needs a download), or a free-licensed track that allows use in ads.
4. **Shot 6 shows the app, not the tap.** AI couldn't draw a correct phone-to-phone tap, and you chose not to film it. So the voice says "share one by tapping phones" over the real "Got it!" screen. If you change your mind, a 2-second real clip of the tap would slot in right before the screen.
5. **End card.** Text only, with no official Google Play badge. The badge is a download from Google with its own usage rules, so add it when we pick the final layout.
6. **Resolution.** 720p. Final export should be 1080p (upscale the stills first).

## Files
- `stills/`: the exact images used (copies from `ComfyUI-Shared\output\recipebox`).
- `vo/`: the placeholder voice lines.
- `edit.json`: the cut (timings, camera moves, voice placement).
