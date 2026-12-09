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
      {"tap": {"left": ["send1.png", "send2.png", "send3.png"], "right": ["recv1.png", "recv2.png", "got.png"]},
       "seconds": 4},                     # two phones tap; screens before/during/after; ends close on the right one
      {"card": {"icon": "C:/.../icon.png", "icon_size": 0.36, "lines": ["Big line", "small line"], "small": "optional fine print"}, "seconds": 5}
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


def tap_frames(spec, W, H, fps, seconds):
    """Two phones (real app screenshots) slide in, lean together and tap; their screens step through the
    trade; then the camera moves in on the right-hand phone. spec: {"left": [3 screens], "right": [3 screens],
    "touch": 1.6, "done": 2.4, "zoom_at": 2.8, "end_zoom": 2.2}. Screens: before, during, after the tap."""
    k = H / 720
    touch, done, zoom_at = spec.get("touch", 1.6), spec.get("done", 2.4), spec.get("zoom_at", 2.8)
    end_zoom = spec.get("end_zoom", 2.2)
    sh0 = 0.78 * H                                   # screen height at scale 1
    hi = end_zoom * 1.02                             # build bodies once at the biggest scale needed
    b, r_out, r_in = 14 * k * hi, 46 * k * hi, 34 * k * hi

    def body(path):
        shot = Image.open(path).convert("RGB")
        sh = round(sh0 * hi)
        sw = round(shot.width * sh / shot.height)
        shot = shot.resize((sw, sh), Image.LANCZOS)
        bb = round(b)
        im = Image.new("RGBA", (sw + 2 * bb, sh + 2 * bb), (0, 0, 0, 0))
        ImageDraw.Draw(im).rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius=round(r_out), fill=(22, 22, 24, 255))
        mask = Image.new("L", (sw, sh), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, sw - 1, sh - 1), radius=round(r_in), fill=255)
        im.paste(shot, (bb, bb), mask)
        return im

    L = [body(p) for p in spec["left"]]
    R = [body(p) for p in spec["right"]]
    last = Image.open(spec["right"][-1]).convert("RGB")
    bg = last.resize((W, int(W * last.height / last.width))).crop((0, 0, W, H)).filter(ImageFilter.GaussianBlur(40))
    bg = Image.blend(bg, Image.new("RGB", (W, H), CREAM), 0.55).convert("RGBA")
    bw0, bh0 = L[0].width / hi, L[0].height / hi     # body size at scale 1
    tilt = 8.0
    meet = bw0 / 2 * np.cos(np.radians(tilt)) + bh0 / 2 * np.sin(np.radians(tilt))

    def state(bodies, t):
        """The screen at time t, with a short crossfade at each change."""
        cuts, cf = [touch + 0.1, done], 0.15
        i = sum(t >= c for c in cuts)
        im = bodies[i]
        for c, j in zip(cuts, (1, 2)):
            if c - cf < t < c:
                im = Image.blend(bodies[j - 1], bodies[j], (t - (c - cf)) / cf)
        return im

    def place(out, im, cx, cy, scale, angle, alpha=1.0):
        s = scale / hi
        im = im.resize((max(1, round(im.width * s)), max(1, round(im.height * s))), Image.BILINEAR)
        sh = Image.new("RGBA", im.size, (0, 0, 0, 0))
        sh.putalpha(im.getchannel("A").point(lambda v: v * 90 // 255))
        pad = round(30 * k * scale)
        shp = Image.new("RGBA", (im.width + 2 * pad, im.height + 2 * pad), (0, 0, 0, 0))
        shp.alpha_composite(sh, (pad, pad))
        shp = shp.filter(ImageFilter.GaussianBlur(18 * k * scale)).rotate(angle, Image.BICUBIC, expand=True)
        im = im.rotate(angle, Image.BICUBIC, expand=True)
        if alpha < 1:
            im.putalpha(im.getchannel("A").point(lambda v: int(v * alpha)))
            shp.putalpha(shp.getchannel("A").point(lambda v: int(v * alpha)))
        dx, dy = 10 * k * scale, 16 * k * scale
        out.alpha_composite(shp, (round(cx - shp.width / 2 + dx), round(cy - shp.height / 2 + dy)))
        out.alpha_composite(im, (round(cx - im.width / 2), round(cy - im.height / 2)))

    frames = []
    n = max(1, round(seconds * fps))
    for i in range(n):
        t = i / fps
        p = ease(min(1.0, t / touch))                          # slide in and lean together
        bump = 6 * k * np.sin(np.pi * min(1.0, max(0.0, (t - touch) / 0.18)))   # the little knock of the tap
        q = ease(min(1.0, max(0.0, (t - zoom_at) / max(0.01, seconds - zoom_at))))  # camera in on the right phone
        off = W * 0.30 + bw0
        lx = W / 2 - (meet + off * (1 - p)) + bump
        rx = W / 2 + (meet + off * (1 - p)) - bump
        ang = tilt * p
        out = bg.copy()
        place(out, state(L, t), lx - W * 0.4 * q, H / 2, 1.0, -ang, alpha=1 - q)
        place(out, state(R, t), rx + (W / 2 - rx) * q, H / 2, 1 + (end_zoom - 1) * q, ang * (1 - q))
        if touch <= t < touch + 0.8:                           # rings from where the phones touch
            ov = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            d = ImageDraw.Draw(ov)
            ty = H / 2 - bh0 / 2 * np.cos(np.radians(tilt)) + 10 * k
            for delay in (0.0, 0.25):
                u = (t - touch - delay) / 0.55
                if 0 <= u <= 1:
                    r = (14 + 90 * u) * k
                    d.ellipse((W / 2 - r, ty - r, W / 2 + r, ty + r), outline=(255, 255, 255, int(220 * (1 - u))), width=round(4 * k))
            out.alpha_composite(ov)
        frames.append(np.asarray(out.convert("RGB")))
    return frames


def end_card(spec, W, H):
    img = Image.new("RGB", (W, H), CREAM)
    d = ImageDraw.Draw(img)
    y = int(H * 0.16)
    if spec.get("icon"):
        icon = Image.open(spec["icon"]).convert("RGBA")
        s = int(H * spec.get("icon_size", 0.30))   # fraction of the height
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
    if "tap" in clip:
        return tap_frames(clip["tap"], W, H, fps, clip["seconds"])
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
