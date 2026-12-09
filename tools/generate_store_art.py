#!/usr/bin/env python3
"""Renders Play Store graphics into docs/store/ (needs Pillow):
  - icon-512.png          512x512 hi-res app icon (32-bit PNG)
  - feature-graphic.png   1024x500 feature graphic
The artwork mirrors the adaptive launcher icon (res/drawable/ic_launcher_*.xml).
"""
import math
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), "..")
OUT = os.path.join(ROOT, "docs", "store")
FONT = os.path.join(ROOT, "app", "src", "main", "res", "font", "fredoka.ttf")
VIOLET, VIOLET2, WHITE = (108, 77, 246), (122, 93, 248), (255, 255, 255)
SUN, CORAL, MINT, SKY = (255, 200, 69), (255, 107, 107), (31, 191, 143), (63, 167, 245)


def star_points(cx, cy, outer, inner, rot=0.0):
    pts = []
    for i in range(10):
        r = outer if i % 2 == 0 else inner
        a = -math.pi / 2 + i * math.pi / 5 + rot
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def tile(size, fill, radius):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(im).rounded_rectangle([0, 0, size - 1, size - 1], radius=radius, fill=fill)
    return im


def board(scale):
    """2x2 board: three white tiles with violet dots, one tilted yellow tile with a coral star."""
    t, gap = int(28 * scale), int(2 * scale)  # tile 28 units, matching the 108-unit icon grid
    size = t * 2 + gap * 2 + int(10 * scale)
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pad = int(5 * scale)
    pos = [(pad, pad), (pad + t + gap, pad), (pad, pad + t + gap)]
    for x, y in pos:
        im.alpha_composite(tile(t, WHITE, int(5 * scale)), (x, y))
        d = ImageDraw.Draw(im)
        r = 6.5 * scale
        d.ellipse([x + t / 2 - r, y + t / 2 - r, x + t / 2 + r, y + t / 2 + r], fill=VIOLET)
    odd = tile(t, SUN, int(5 * scale))
    ImageDraw.Draw(odd).polygon(star_points(t / 2, t / 2 + 0.6 * scale, 8.5 * scale, 3.8 * scale), fill=CORAL)
    odd = odd.rotate(-14, resample=Image.BICUBIC, expand=True)
    ox = pad + t + gap - (odd.width - t) // 2
    oy = pad + t + gap - (odd.height - t) // 2
    im.alpha_composite(odd, (ox, oy))
    return im


def shadowed(im, blur, offset, alpha=90):
    sh = Image.new("RGBA", im.size, (0, 0, 0, 0))
    sh.putalpha(im.getchannel("A").point(lambda a: a * alpha // 255))
    sh = sh.filter(ImageFilter.GaussianBlur(blur))
    out = Image.new("RGBA", (im.width + offset * 4, im.height + offset * 4), (0, 0, 0, 0))
    out.alpha_composite(sh, (offset * 2, offset * 3))
    out.alpha_composite(im, (offset * 2, offset * 2))
    return out


def icon():
    s = 512
    im = Image.new("RGBA", (s, s), VIOLET + (255,))
    ImageDraw.Draw(im).rectangle([0, 0, s, s // 2], fill=VIOLET2)
    b = shadowed(board(s / 108 * 1.0), blur=8, offset=4)
    im.alpha_composite(b, ((s - b.width) // 2 + 2, (s - b.height) // 2 + 6))
    im.save(os.path.join(OUT, "icon-512.png"))


def feature():
    w, h = 1024, 500
    im = Image.new("RGBA", (w, h), (241, 236, 255, 255))
    d = ImageDraw.Draw(im)
    for y in range(h):  # soft vertical gradient lavender -> peach
        t = y / h
        c = tuple(int(a + (b - a) * t) for a, b in zip((241, 236, 255), (255, 242, 230)))
        d.line([(0, y), (w, y)], fill=c)
    d.ellipse([760, -220, 1240, 260], fill=(108, 77, 246, 255))
    d.ellipse([-120, 330, 140, 590], fill=(255, 200, 69, 120))
    b = shadowed(board(3.3), blur=10, offset=6)
    im.alpha_composite(b, (w - b.width - 70, (h - b.height) // 2 + 10))
    title = ImageFont.truetype(FONT, 92)
    try:
        title.set_variation_by_axes([700, 100])
    except Exception:
        pass
    sub = ImageFont.truetype(FONT, 44)
    try:
        sub.set_variation_by_axes([500, 100])
    except Exception:
        pass
    d = ImageDraw.Draw(im)
    d.text((70, 120), "Odd One Out", font=title, fill=VIOLET)
    d.text((74, 235), "Brain Puzzle", font=sub, fill=(110, 104, 144))
    # little "spot the difference" chips
    x = 74
    for color in (MINT, MINT, MINT, CORAL):
        d.rounded_rectangle([x, 320, x + 54, 374], radius=14, fill=WHITE)
        if color == CORAL:
            d.polygon(star_points(x + 27, 348, 19, 8.5), fill=CORAL)
        else:
            d.ellipse([x + 13, 334, x + 41, 362], fill=color)
        x += 70
    im.convert("RGB").save(os.path.join(OUT, "feature-graphic.png"))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    icon()
    feature()
    print("wrote", os.listdir(OUT))
