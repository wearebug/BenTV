#!/usr/bin/env python3
"""Renders the TV banner PNGs from docs/brand/banner-art.svg plus the Inter wordmark, and derives
the launcher icon bitmaps from docs/brand/icon.png.

    python3 tools/render-brand.py          # needs rsvg-convert (banners only) and Pillow

The launcher icon's source is docs/brand/icon.png (512 px, a rounded orange square with the house
mark), the same image the README and website use. On Android 8.0 and later the adaptive icon
(res/mipmap-anydpi-v26/ic_launcher.xml) draws it as a bitmap foreground over the orange gradient in
res/drawable/ic_launcher_background.xml; Android 5.x to 7.x cannot read adaptive icons, so this also
renders mipmap-*/ic_launcher.png for both the full app and Lite from that PNG.
"""
import os
import subprocess
import tempfile

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, "docs/brand/banner-art.svg")
ICON = os.path.join(ROOT, "docs/brand/icon.png")
FONT = os.path.join(ROOT, "app/src/main/res/font/inter.ttf")
RES = os.path.join(ROOT, "app/src/main/res")
LITE_RES = os.path.join(ROOT, "lite/src/main/res")

# The adaptive canvas is 108 dp, of which launchers show the central 72 dp. The icon is drawn at
# 84 dp so its own rounded corners fall just outside the mask: every mask shape (circle, rounded
# square, squircle) is filled by the artwork, while the house stays inside the 66 dp safe zone.
ADAPTIVE_DP = 108
FOREGROUND_DP = 84
DENSITY = 4  # xxxhdpi for the single drawable-nodpi foreground


def banner(scale):
    w, h = 320 * scale, 180 * scale
    with tempfile.NamedTemporaryFile(suffix=".png") as tmp:
        subprocess.run(["rsvg-convert", "-w", str(w), "-h", str(h), ART, "-o", tmp.name], check=True)
        img = Image.open(tmp.name).convert("RGBA")
    font = ImageFont.truetype(FONT, 50 * scale)
    font.set_variation_by_axes([32, 650])  # optical size (display), weight
    draw = ImageDraw.Draw(img)
    text = "Aerial"
    left, top, right, bottom = draw.textbbox((0, 0), text, font=font)
    x = 132 * scale
    y = (h - (bottom - top)) / 2 - top + 2 * scale
    draw.text((x, y), text, font=font, fill=(255, 255, 255, 255))
    return img


def legacy_icon(px):
    """The icon at px wide, rounded corners and all, as Android 5-7 draw it."""
    with Image.open(ICON) as img:
        return img.convert("RGBA").resize((px, px), Image.LANCZOS)


def adaptive_foreground():
    """The icon centred on the 108 dp adaptive canvas, as one bitmap."""
    canvas = Image.new("RGBA", (ADAPTIVE_DP * DENSITY, ADAPTIVE_DP * DENSITY), (0, 0, 0, 0))
    with Image.open(ICON) as img:
        side = FOREGROUND_DP * DENSITY
        fg = img.convert("RGBA").resize((side, side), Image.LANCZOS)
    offset = (ADAPTIVE_DP * DENSITY - side) // 2
    canvas.paste(fg, (offset, offset), fg)
    return canvas


if __name__ == "__main__":
    for res in (RES, LITE_RES):
        for density, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
            out = os.path.join(res, f"mipmap-{density}", "ic_launcher.png")
            os.makedirs(os.path.dirname(out), exist_ok=True)
            legacy_icon(px).save(out, optimize=True)
            print(out)
    out = os.path.join(RES, "drawable-nodpi", "ic_launcher_foreground.png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    adaptive_foreground().save(out, optimize=True)
    print(out)
    for density, scale in (("xhdpi", 2), ("xxhdpi", 3)):
        out = os.path.join(RES, f"drawable-{density}", "banner.png")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        banner(scale).convert("RGB").save(out, optimize=True)
        print(out)
