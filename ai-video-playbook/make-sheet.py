"""Put every take of one or more shots side by side, one row per shot.

  python make-sheet.py <output folder> <shot prefix> [<shot prefix> ...]
  e.g. python make-sheet.py "%LOCALAPPDATA%\\Comfy-Desktop\\ComfyUI-Shared\\output\\recipebox" shot3v4 shot6v4

Writes contact_sheet.jpg in that folder. Run it with ComfyUI's Python (it has Pillow).
"""
import glob, os, re, sys
from PIL import Image, ImageDraw, ImageFont

folder, prefixes = sys.argv[1], sys.argv[2:]
rows = []
for p in prefixes:
    files = sorted(glob.glob(os.path.join(folder, f"{p}_s*_00001_.png")))
    if files:
        rows.append((p, files))
if not rows:
    sys.exit("no matching images")

W, H, pad, lab = 480, 270, 14, 30
cols = max(len(f) for _, f in rows)
sheet = Image.new("RGB", (pad + cols * (W + pad), pad + len(rows) * (H + lab + pad)), (250, 246, 238))
draw = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("arialbd.ttf", 18)
except OSError:
    font = ImageFont.load_default()

for r, (name, files) in enumerate(rows):
    for c, f in enumerate(files):
        x, y = pad + c * (W + pad), pad + r * (H + lab + pad)
        seed = re.search(r"_s(\d+)_", os.path.basename(f)).group(1)
        draw.text((x, y), f"{name}  take {chr(65 + c)}  (seed {seed})", fill=(60, 40, 20), font=font)
        sheet.paste(Image.open(f).convert("RGB").resize((W, H)), (x, y + lab))

out = os.path.join(folder, "contact_sheet.jpg")
sheet.save(out, quality=88)
print(out)
