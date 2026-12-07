# Recipe Box commercial: draft 1 (Dec 7, 2026)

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
| 0:25 | 8 | End card: icon, "Keep the recipes. Keep the stories.", "Free on Google Play", "Scenes created with AI." | "Recipe Box. Free on Google Play." |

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
