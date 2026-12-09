"""Captioned Google Play screenshots (1080 x 1920): a short caption above a real app screen in a phone frame.

  1. Render the raw screens:  ./gradlew testDebugUnitTest --tests "com.branrulz.recipebox.StoreAssets"
     (writes app/build/store-assets/)
  2. python play-store/make-store-screens.py      (needs Pillow, and ffmpeg on PATH for the tap scene)

Writes play-store/images/store-1-tap.png ... store-6-styles.png. Screenshot 1 uses a frame of the commercial's
tap scene (play-store/film/clips/1080/shot6_s20261207.mp4), with the real "Got it!" screen in front.
"""
import os, subprocess, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(HERE, "..", "app", "build", "store-assets")
OUT = os.path.join(HERE, "images")
W, H = 1080, 1920
CREAM_TOP, CREAM_BOTTOM = (250, 244, 232), (238, 226, 204)
INK, INK_SOFT = (58, 42, 28), (110, 88, 66)

SHOTS = [
    ("store-1-tap", "Share with a tap", "Touch phones, and the recipe card arrives.", "raw-got-it.png", "tap"),
    ("store-2-scan", "Snap a recipe card", "Recipe Box reads it and makes a card for you.", "raw-scanned.png", None),
    ("store-3-cards", "Recipes on index cards", "Search by title or ingredient.", "screenshot-1-home.png", None),
    ("store-4-card", "Front and back", "Ingredients, directions and a photo of the dish.", "screenshot-2-card.png", None),
    ("store-5-cookbooks", "Your own cookbooks", "Grandma's recipes, holiday baking and more.", "screenshot-4-books.png", None),
    ("store-6-styles", "Make it yours", "Modern, classic wood, Christmas and more.", "raw-modern-home.png", None),
]


def font(size, bold=False):
    for name in (["georgiab.ttf"] if bold else ["georgia.ttf"]):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def background():
    bg = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(bg)
    for y in range(H):
        t = y / (H - 1)
        d.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(CREAM_TOP, CREAM_BOTTOM)))
    return bg.convert("RGBA")


def centered(d, text, y, f, fill):
    w = d.textlength(text, font=f)
    d.text(((W - w) / 2, y), text, font=f, fill=fill)


def wrap(d, text, f, width):
    words, lines, line = text.split(), [], ""
    for w in words:
        test = (line + " " + w).strip()
        if d.textlength(test, font=f) <= width:
            line = test
        else:
            lines.append(line)
            line = w
    return lines + [line]


def phone(screen, height):
    """The screenshot inside a dark phone body with rounded corners, plus its soft shadow."""
    sh = height
    sw = round(screen.width * sh / screen.height)
    screen = screen.convert("RGB").resize((sw, sh), Image.LANCZOS)
    b, r_out, r_in = 22, 70, 52
    body = Image.new("RGBA", (sw + 2 * b, sh + 2 * b), (0, 0, 0, 0))
    ImageDraw.Draw(body).rounded_rectangle((0, 0, body.width - 1, body.height - 1), radius=r_out, fill=(24, 22, 22, 255))
    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, sw - 1, sh - 1), radius=r_in, fill=255)
    body.paste(screen, (b, b), mask)
    pad = 60
    shadow = Image.new("RGBA", (body.width + 2 * pad, body.height + 2 * pad), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((pad, pad + 18, pad + body.width, pad + body.height + 18), radius=r_out, fill=(60, 40, 20, 110))
    shadow = shadow.filter(ImageFilter.GaussianBlur(28))
    shadow.alpha_composite(body, (pad, pad))
    return shadow


def tap_scene():
    clip = os.path.join(HERE, "film", "clips", "1080", "shot6_s20261207.mp4")
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-ss", "2.2", "-i", clip, "-frames:v", "1", "-f", "image2pipe",
                          "-vcodec", "png", "-"], capture_output=True, check=True).stdout
    import io
    return Image.open(io.BytesIO(raw)).convert("RGB")


def make(name, title, sub, raw, kind):
    img = background()
    d = ImageDraw.Draw(img)
    tf, sf = font(78, bold=True), font(42)
    y = 110
    for line in wrap(d, title, tf, W - 140):
        centered(d, line, y, tf, INK)
        y += 92
    y += 6
    for line in wrap(d, sub, sf, W - 160):
        centered(d, line, y, sf, INK_SOFT)
        y += 54
    screen = Image.open(os.path.join(RAW, raw))
    if kind == "tap":
        # The commercial's tap scene, with the real "Got it!" phone in front of it.
        scene = tap_scene()
        sw, shh = W, 700
        s = max(sw / scene.width, shh / scene.height)
        scene = scene.resize((round(scene.width * s), round(scene.height * s)), Image.LANCZOS)
        x0 = (scene.width - sw) // 2
        scene = scene.crop((x0, 0, x0 + sw, shh))
        top = y + 40
        img.paste(scene, (0, top))
        p = phone(screen, 1040)
        img.alpha_composite(p, ((W - p.width) // 2, H - p.height + 120))
    else:
        p = phone(screen, H - y - 150)
        img.alpha_composite(p, ((W - p.width) // 2, y + 30))
    out = os.path.join(OUT, name + ".png")
    img.convert("RGB").save(out, optimize=True)
    print("wrote", out)


if __name__ == "__main__":
    for s in SHOTS:
        if len(sys.argv) == 1 or s[0] in sys.argv[1:]:
            make(*s)
