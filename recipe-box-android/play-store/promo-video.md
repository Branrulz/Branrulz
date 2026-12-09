# Recipe Box: 30-second commercial

**Title:** "Grandma's Recipe"
**Length:** 30 seconds
**Format:** 16:9 landscape, 1280×720 or larger. This is the main version, for the Google Play promo video (posted on YouTube). Make a 9:16 crop later for social media.
**Look:** warm, natural window light, soft film-photo color, shallow focus. Real, lived-in kitchens, not glossy.
**Cast (all AI-generated, not real people):**
- **Grandma:** late 70s, soft silver-blonde curly hair, bright blue eyes, reading glasses on a beaded chain, cream cardigan over a blue floral blouse.
- **Granddaughter:** a teenager, about 16, long blonde hair in a loose ponytail, bright blue eyes, oatmeal-colored oversized knit sweater. In Shot 7 she's grown up: same hair and eyes, early 20s.

Keep the clothes exactly the same in every prompt. That's what makes them look like the same people from shot to shot.

**Reference still:** `ComfyUI-Shared/output/recipebox/shot2_test_00001_.png` (Z-Image-Turbo, seed 20261207, 8 steps, cfg 1, res_multistep, 1280×720) is the approved look for both of them. Use it as Shot 2, and match the other shots to it.

---

## The script

(Shot numbers are kept from the first script; the tap, shot 6, moved up to 0:07 on Dec 8 because it is the main feature.)

| # | Time | Picture | Voiceover (warm, unhurried) |
|---|---|---|---|
| 1 | 0:00–0:04 | Grandma's hands open an old tin recipe box and lift out a stained, handwritten card. | *"Some recipes only live in one place…"* |
| 2 | 0:04–0:07 | Wide shot: Grandma and her granddaughter at the kitchen counter, both smiling at the card. | *"…until you pass them on."* |
| 6 | 0:07–0:11 | **The main feature, shown first:** side view, Grandma and her granddaughter bring their phones together back to back. **Real app screen:** "Got it!" card, "From Grandma Jo". | *"Share one by tapping phones."* |
| 3 | 0:11–0:14 | The granddaughter holds her phone over the card and takes a picture. | *"Snap a photo, and Recipe Box turns it into a card."* |
| 4 | 0:14–0:16 | **Real app screen:** the scanned recipe appears as a card. | *(continues)* |
| 5 | 0:16–0:20 | They bake together: flour on the counter, laughing, Grandma guiding her hands. | *"Keep every recipe, and every story behind it."* |
| 7 | 0:20–0:24 | Years later: the granddaughter, now grown up, alone in her own small apartment kitchen, phone propped up showing the recipe, stirring a pot, smiling. | *"So it's always there when you need it."* |
| 8 | 0:24–0:30 | **End card:** Recipe Box icon, "Keep the recipes. Keep the stories.", Google Play badge. | *"Recipe Box. Free on Google Play."* |

---

## Shot list with prompts

Each shot takes two steps:
1. **Make a still picture** with the Z-Image-Turbo template, at **1280×720** (8 steps, cfg 1, res_multistep, simple).
2. **Turn it into video** with Wan 2.2 14B image-to-video (GGUF version): **832×480**, **81 frames** (about 5 seconds at 16 fps). Upscale to 720p or 1080p afterwards.

Use this **negative prompt** for every video clip:
```
blurry, distorted face, extra fingers, deformed hands, warped phone, text, watermark, logo, cartoon, CGI, plastic skin, flicker, jump cut
```

### Shot 1: the recipe box (close-up, about 4 s)
**Still:**
```
Close-up photo of an elderly woman's hands with a simple gold wedding ring opening a dented vintage floral tin recipe box on a wooden kitchen counter, lifting out a stained handwritten index card with faded blue ink, soft morning window light, shallow depth of field, 35mm film photo, realistic skin texture
```
**Motion:**
```
the hands slowly lift the recipe card out of the tin box, gentle natural movement, soft light, slight camera push in
```

### Shot 2: the two of them (wide, about 4 s)
**Still:**
```
Candid photo of a smiling grandmother in her late 70s with soft silver-blonde curly hair and bright blue eyes, reading glasses on a beaded chain, cream cardigan over a blue floral blouse, standing beside her teenage granddaughter, about 16, with long blonde hair in a loose ponytail and bright blue eyes, oatmeal oversized knit sweater, both looking at a handwritten recipe card at a cozy sunlit farmhouse kitchen counter, warm natural window light, 35mm film photo, realistic skin texture
```
**Motion:**
```
the grandmother points at the recipe card and laughs, the granddaughter leans in and smiles, natural relaxed movement, static camera
```

### Shot 3: taking the photo (medium, about 3 s)
**Still:**
```
Candid photo of a teenage girl, about 16, with long blonde hair in a loose ponytail and bright blue eyes, oatmeal oversized knit sweater, holding a smartphone flat above a handwritten recipe card on a wooden kitchen counter to take a picture, phone screen facing away from camera, grandmother's hands resting nearby, warm window light, shallow depth of field, 35mm film photo
```
**Motion:**
```
she steadies the phone above the card and taps the screen to take a photo, small natural hand movement, static camera
```

### Shot 4: app screen (about 2 s)
**No AI.** Use a real screen recording of the app: scanning a card, then the finished card appearing. *(Claude can make this.)*

### Shot 5: baking together (medium, about 4 s)
**Still:**
```
Candid photo of a grandmother in her late 70s with soft silver-blonde curly hair, cream cardigan over a blue floral blouse, and her teenage granddaughter, about 16, with long blonde hair in a loose ponytail, oatmeal knit sweater, kneading dough together on a floured wooden counter in a sunlit farmhouse kitchen, both laughing, flour on their hands, warm natural light, 35mm film photo, realistic skin texture
```
**Motion:**
```
they knead the dough together and laugh, flour drifts in the sunlight, gentle natural movement, slow camera drift
```

### Shot 6: tapping phones (close-up, about 4 s): **filmed for real, no AI**
AI couldn't get this right. In 21 takes the phones came out leaning together at the corners, screen to screen, or with deformed hands. A real tap is also more honest, because it shows exactly how trading works. Your reference photo (`ComfyUI-Shared/input/shot6-pose-ref.jpg`) is the framing to copy: side view, phones upright, parallel, back to back.

**Before filming**
- Both phones on **Recipe Box 1.2**. 1.1 still says "tap Receive", but 1.2 listens on its own. (A phone with the Play version can't be updated by a sideloaded APK. Use the internal testing track, or a phone without the Play version.)
- Sending phone: profile name **Grandma Jo**, with the **Grandma Jo's Biscuits** recipe from the card (2 cups flour, 1 egg, 1 cup buttermilk, 4 Tbsp cold butter, bake 450 for 12 min).
- Receiving phone: Recipe Box open on screen, so it's listening.
- Phone cases off, or plain black cases on both.

**Setting**
- Clean counter, nothing behind the phones but a soft, tidy kitchen (move the toaster and clutter out of frame).
- Daylight from a window, beside or behind the camera. Overhead lights off, or warm only. No mixed colors.
- Camera at counter height, **landscape (16:9)**, 1080p or 4K at 30 fps, on a tripod or propped steady. Lock focus and exposure on the phones (long-press on most phone cameras).

**Hands and wardrobe**
- Left (sending, Grandma): **cream cardigan sleeve**, simple gold wedding ring. An older family member's hands if possible.
- Right (receiving, granddaughter): **oatmeal knit sweater cuff**, no rings.
- Clean hands, short natural nails.

**The action (film 5–10 takes)**
1. Start with the phones about 6 inches apart, screens facing outward.
2. Slowly bring them together until the backs are about **half an inch apart**, upright and parallel, centred on the camera.
3. Hold still for about 2 seconds, until the phones buzz.
4. The receiving hand turns its phone toward the camera so the **"Got it!" card, "From Grandma Jo"** is readable. Hold 2 seconds.

**Also record**
- A screen recording on the receiving phone of the same trade (Android quick settings → Screen recorder) for a clean full-screen insert.
- 5 seconds of the empty counter in the same light, which helps the edit.

Copy the clips to the PC (USB or Google Photos) and tell Claude the folder. Claude will pick and trim the best take.

### Shot 7: years later, her own kitchen (medium-wide, about 5 s)
**Still:**
```
Candid photo of a young woman in her early 20s with long blonde hair in a loose ponytail and bright blue eyes, cozy oatmeal knit sweater, stirring a pot on the stove in a small cozy apartment kitchen at golden hour, a smartphone propped up against a jar on the counter beside her, phone screen facing away, she smiles to herself, warm light, 35mm film photo, realistic skin texture
```
**Motion:**
```
she stirs the pot, glances at the phone and smiles, steam rises, gentle natural movement, slow camera push in
```

### Shot 8: end card (about 4 s)
**No AI.** The app icon on a warm cream background. Text: **"Keep the recipes. Keep the stories."** Google Play badge underneath. *(Claude can make this.)*

---

## Sound
- **Voiceover:** a warm, older female voice works best, maybe someone in the family. If you use AI, try **Kokoro** (open source, Apache 2.0).
- **Music:** soft acoustic guitar or piano, gentle and nostalgic. Use **ACE-Step** (Apache 2.0) or a free-licensed track. Check that the license allows use in ads.
- **Small sound effects:** the tin lid, a phone camera shutter, the tap "buzz", a pot simmering.

## Putting it together
Edit in **Kdenlive** or **Shotcut** (both free and open source), or DaVinci Resolve (free).
1. Put the clips in order, trimmed to the times in the script.
2. Place the real app screens over the phones (shots 4 and 6) or as full-screen inserts.
3. Add the voiceover, music and sound effects, with the music quieter under the voice.
4. Add the end card.
5. Export 1080p MP4 and upload to YouTube (Unlisted is fine). Then paste the link into Play Console → Store listing → Video.
