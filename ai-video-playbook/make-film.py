"""Cut a film from motion clips and still images: slow camera moves on stills, crossfades, voice lines, optional music.

  python make-film.py edit.json

edit.json:
  {
    "out": "C:/path/film.mp4",
    "width": 1280, "height": 720, "fps": 30,
    "fade": 0.5,                          # crossfade between clips, seconds
    "clips": [
      {"image": "C:/.../shot1.png", "seconds": 4, "move": "in"},
      {"image": "C:/.../shot2.png", "seconds": 4, "move": "left"},
      {"video": "C:/.../shot5.mp4", "seconds": 4.5, "start": 0.3},       # a motion clip (animate.py), used as is
      {"phone": "C:/.../got-it.png", "seconds": 4, "move": "in", "zoom": 1.9, "focus_y": 0.5},  # push in on a detail
      {"phone": "C:/.../app-screen.png", "seconds": 2, "move": "in"},   # app screenshot in a phone frame
      {"card": {"icon": "C:/.../icon.png", "lines": ["Big line", "small line"], "small": "Scenes created with AI."}, "seconds": 5}
    ],
    "voice": [{"file": "C:/.../vo1.wav", "at": 0.3}],
    "music": {"file": "C:/.../music.mp3", "volume": 0.25}   # optional
  }
moves: in, out, left, right, up, still. Needs ffmpeg on PATH; run with ComfyUI's Python (Pillow, numpy).
"""
import json, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

CREAM = (247, 240, 226)
INK = (58, 42, 28)


def ease(t):
    return t * t * (3 - 2 * t)


def font(size, bold=False):
    for name in (["georgiab.ttf", "arialbd.ttf"] if bold else ["georgia.ttf", "arial.ttf"]):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def phone_frame(path, W, H):
    """A real app screenshot inside a simple phone body, on a warm blurred background."""
    shot = Image.open(path).convert("RGB")
    sh = int(H * 0.86)
    sw = int(shot.width * sh / shot.height)
    shot = shot.resize((sw, sh), Image.LANCZOS)
    bg = shot.resize((W, int(W * shot.height / shot.width))).crop((0, 0, W, H)).filter(ImageFilter.GaussianBlur(40))
    bg = Image.blend(bg, Image.new("RGB", (W, H), CREAM), 0.55)
    k = H / 720                       # sizes below were tuned at 720p
    b, r_out, r_in = round(14 * k), round(46 * k), round(34 * k)
    body = Image.new("RGBA", (sw + 2 * b, sh + 2 * b), (0, 0, 0, 0))
    d = ImageDraw.Draw(body)
    d.rounded_rectangle((0, 0, body.width - 1, body.height - 1), radius=r_out, fill=(22, 22, 24, 255))
    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, sw - 1, sh - 1), radius=r_in, fill=255)
    body.paste(shot, (b, b), mask)
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    x, y = (W - body.width) // 2, (H - body.height) // 2
    dx, dy = round(10 * k), round(16 * k)
    ImageDraw.Draw(shadow).rounded_rectangle((x + dx, y + dy, x + body.width + dx, y + body.height + dy), radius=r_out, fill=(0, 0, 0, 90))
    out = bg.convert("RGBA")
    out.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(round(18 * k))))
    out.alpha_composite(body, (x, y))
    return out.convert("RGB")


def end_card(spec, W, H):
    img = Image.new("RGB", (W, H), CREAM)
    d = ImageDraw.Draw(img)
    y = int(H * 0.16)
    if spec.get("icon"):
        icon = Image.open(spec["icon"]).convert("RGBA")
        s = int(H * 0.30)
        icon = icon.resize((s, s), Image.LANCZOS)
        img.paste(icon, ((W - s) // 2, y), icon)
        y += s + int(H * 0.05)
    for i, line in enumerate(spec.get("lines", [])):
        f = font(int(H * (0.065 if i == 0 else 0.045)), bold=(i == 0))
        w = d.textlength(line, font=f)
        d.text(((W - w) / 2, y), line, fill=INK, font=f)
        y += int(H * (0.095 if i == 0 else 0.07))
    if spec.get("small"):
        f = font(int(H * 0.026))
        w = d.textlength(spec["small"], font=f)
        d.text(((W - w) / 2, H - int(H * 0.07)), spec["small"], fill=(120, 100, 80), font=f)
    return img


def base_image(clip, W, H):
    if "image" in clip:
        return Image.open(clip["image"]).convert("RGB").resize((W, H), Image.LANCZOS)
    if "phone" in clip:
        return phone_frame(clip["phone"], W, H)
    return end_card(clip["card"], W, H)


def video_frames(clip, W, H, fps):
    """Frames of a video clip (e.g. from animate.py), resampled to the film's fps and scaled to cover W x H.
    "start" skips seconds at the beginning; a clip shorter than "seconds" holds its last frame."""
    n = max(1, round(clip["seconds"] * fps))
    vf = (f"framerate=fps={fps},scale={W}:{H}:force_original_aspect_ratio=increase:flags=lanczos,"
          f"crop={W}:{H}")
    cmd = ["ffmpeg", "-loglevel", "error", "-ss", str(clip.get("start", 0)), "-i", clip["video"],
           "-vf", vf, "-frames:v", str(n), "-f", "rawvideo", "-pix_fmt", "rgb24", "-"]
    raw = subprocess.run(cmd, capture_output=True, check=True).stdout
    arr = np.frombuffer(raw, np.uint8).reshape(-1, H, W, 3)
    out = list(arr)
    while len(out) < n:
        out.append(out[-1])
    return out


def frames_for(clip, W, H, fps):
    """Pre-scale once (1.15x), then crop a moving window for each frame."""
    if "video" in clip:
        return video_frames(clip, W, H, fps)
    img = base_image(clip, W, H)
    zoom = clip.get("zoom", 1.12)          # how far "in"/"out" travels; 1.8 = ends 1.8x closer
    Z = max(1.15, zoom)
    big = img.resize((int(W * Z), int(H * Z)), Image.LANCZOS)
    arr = np.asarray(big)
    n = max(1, round(clip["seconds"] * fps))
    move = clip.get("move", "in" if "card" not in clip else "still")
    out = []
    for i in range(n):
        t = ease(i / max(1, n - 1))
        if move == "in":
            z, cx, cy = 1 + (zoom - 1) * t, 0.5, clip.get("focus_y", 0.5)
        elif move == "out":
            z, cx, cy = zoom - (zoom - 1) * t, 0.5, clip.get("focus_y", 0.5)
        elif move == "left":
            z, cx, cy = 1.1, 0.56 - 0.12 * t, 0.5
        elif move == "right":
            z, cx, cy = 1.1, 0.44 + 0.12 * t, 0.5
        elif move == "up":
            z, cx, cy = 1.1, 0.5, 0.56 - 0.12 * t
        else:
            z, cx, cy = 1.0, 0.5, 0.5
        cw, ch = W * Z / z, H * Z / z
        x0 = min(max(cx * W * Z - cw / 2, 0), W * Z - cw)
        y0 = min(max(cy * H * Z - ch / 2, 0), H * Z - ch)
        crop = big.crop((int(x0), int(y0), int(x0 + cw), int(y0 + ch))).resize((W, H), Image.BILINEAR)
        out.append(np.asarray(crop))
    return out


def main(path):
    e = json.load(open(path, encoding="utf-8"))
    W, H, fps, fade = e.get("width", 1280), e.get("height", 720), e.get("fps", 30), e.get("fade", 0.5)
    nf = round(fade * fps)
    total = sum(c["seconds"] for c in e["clips"]) - fade * (len(e["clips"]) - 1)

    cmd = ["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(fps), "-i", "-"]
    audio = list(e.get("voice", []))
    for v in audio:
        cmd += ["-i", v["file"]]
    music = e.get("music")
    if music:
        cmd += ["-i", music["file"]]
    filt, labels = [], []
    for i, v in enumerate(audio):
        ms = int(v["at"] * 1000)
        filt.append(f"[{i + 1}:a]aresample=48000,adelay={ms}|{ms},volume={v.get('volume', 1.0)}[v{i}]")
        labels.append(f"[v{i}]")
    if music:
        k = len(audio) + 1
        filt.append(f"[{k}:a]aresample=48000,volume={music.get('volume', 0.25)},afade=t=out:st={max(0, total - 2)}:d=2[m]")
        labels.append("[m]")
    if labels:
        filt.append("".join(labels) + f"amix=inputs={len(labels)}:normalize=0,apad,atrim=0:{total}[a]")
        cmd += ["-filter_complex", ";".join(filt), "-map", "0:v", "-map", "[a]", "-c:a", "aac", "-b:a", "192k"]
    cmd += ["-c:v", "libx264", "-preset", "slow", "-crf", "17", "-pix_fmt", "yuv420p", "-movflags", "+faststart",
            "-t", f"{total}", e["out"]]

    ff = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    tail = None
    for ci, clip in enumerate(e["clips"]):
        fr = frames_for(clip, W, H, fps)
        print(f"clip {ci + 1}/{len(e['clips'])}: {len(fr)} frames", flush=True)
        if tail is not None:
            for j in range(nf):
                a = (j + 1) / (nf + 1)
                ff.stdin.write((tail[j] * (1 - a) + fr[j] * a).astype(np.uint8).tobytes())
            fr = fr[nf:]
        body = fr if ci == len(e["clips"]) - 1 else fr[:-nf]
        for f in body:
            ff.stdin.write(f.tobytes())
        tail = [f.astype(np.float32) for f in fr[-nf:]] if ci < len(e["clips"]) - 1 else None
    ff.stdin.close()
    ff.wait()
    print("wrote", e["out"], f"{total:.1f}s", "exit", ff.returncode)


if __name__ == "__main__":
    main(sys.argv[1])
