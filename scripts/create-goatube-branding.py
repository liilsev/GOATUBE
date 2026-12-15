#!/usr/bin/env python3
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math

ROOT = Path("work/branding")
ICON = ROOT / "icon"
HEADER = ROOT / "header"
FONT_PATH = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

def font(size):
    return ImageFont.truetype(FONT_PATH, size)

def make_icon(size):
    bg = Image.new("RGBA", (size, size))
    px = bg.load()
    for y in range(size):
        for x in range(size):
            t = y / max(1, size - 1)
            glow = max(0.0, 1.0 - math.sqrt(((x-size*.25)/(size*.8))**2 + ((y-size*.25)/(size*.8))**2))
            px[x, y] = (int(5+5*glow), int(8+5*glow), int(18+24*glow), 255)
    d = ImageDraw.Draw(bg)
    pad = int(size*.075)
    d.rounded_rectangle((pad,pad,size-pad,size-pad), radius=int(size*.24), outline=(65,105,150,90), width=max(1,int(size*.012)))
    return bg

def make_foreground(size):
    im = Image.new("RGBA", (size,size), (0,0,0,0))
    d = ImageDraw.Draw(im)
    cx, cy = size*.50, size*.50
    r = size*.29
    width = max(4,int(size*.105))
    # Open G ring, leaving a gap on the right.
    d.arc((cx-r,cy-r,cx+r,cy+r), start=42, end=318, fill=(244,248,255,255), width=width)
    d.line((cx+ r*.12, cy+r*.48, cx+r*.72, cy+r*.48), fill=(244,248,255,255), width=width)
    # Play mark, accented red/cyan.
    tri = [(cx-r*.12,cy-r*.28),(cx+r*.34,cy),(cx-r*.12,cy+r*.28)]
    d.polygon(tri, fill=(255,55,83,255))
    d.line((cx-r*.12,cy-r*.28,cx+r*.34,cy), fill=(74,220,255,255), width=max(2,int(size*.018)))
    return im

for density, size in [("mdpi",108),("hdpi",162),("xhdpi",216),("xxhdpi",324),("xxxhdpi",432)]:
    folder = ICON / f"mipmap-{density}"
    folder.mkdir(parents=True, exist_ok=True)
    make_icon(size).save(folder / "morphe_adaptive_background_custom.png")
    make_foreground(size).save(folder / "morphe_adaptive_foreground_custom.png")

for density, w, h in [("hdpi",194,72),("xhdpi",258,96),("xxhdpi",387,144),("xxxhdpi",512,192)]:
    folder = HEADER / f"drawable-{density}"
    folder.mkdir(parents=True, exist_ok=True)
    for mode in ("dark","light"):
        im = Image.new("RGBA",(w,h),(0,0,0,0))
        d = ImageDraw.Draw(im)
        fg = (245,247,252,255) if mode == "dark" else (17,22,34,255)
        cy = h/2
        s = h*.34
        d.rounded_rectangle((2,cy-s,2+s*2,cy+s), radius=int(s*.35), fill=(255,45,75,255))
        d.polygon([(2+s*.72,cy-s*.56),(2+s*1.55,cy),(2+s*.72,cy+s*.56)], fill=(255,255,255,255))
        f = font(int(h*.43))
        d.text((h*.95, cy), "GOATUBE", font=f, fill=fg, anchor="lm", stroke_width=0)
        # Subtle cyan accent line under the wordmark.
        d.rounded_rectangle((h*.96,h*.82,w*.82,h*.85), radius=max(1,int(h*.02)), fill=(47,205,255,210))
        im.save(folder / f"morphe_header_custom_{mode}.png")
print("Generated GOATUBE adaptive icon and header branding assets.")
