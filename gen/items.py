"""Pixel art for the link visor and the two crystals, plus their item models."""
import json, os, math
from PIL import Image
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(ROOT, "src/main/resources/assets/spirelink")
os.makedirs(f"{A}/textures/item", exist_ok=True); os.makedirs(f"{A}/models/item", exist_ok=True)

def visor():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # a slim headset: dark band, cyan visor strip, side emitters
    for x in range(2, 14):
        im.putpixel((x, 5), (60, 70, 90, 255)); im.putpixel((x, 4), (90, 104, 128, 255))
    for x in range(3, 13):
        for y in (7, 8, 9):
            k = 1.0 - (y - 7) * 0.18
            im.putpixel((x, y), (int(110 * k), int(220 * k), int(255 * k), 255))
        im.putpixel((x, 10), (30, 40, 58, 255))
    for y in range(5, 11):
        im.putpixel((1, y), (40, 48, 64, 255)); im.putpixel((14, y), (40, 48, 64, 255))
    im.putpixel((1, 8), (255, 255, 255, 255)); im.putpixel((14, 8), (255, 255, 255, 255))
    for x in (4, 7, 10): im.putpixel((x, 7), (235, 255, 255, 255))
    return im

def crystal(rgb):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(1, 15):
        half = (y - 1) * 0.55 if y <= 6 else (14 - y) * 0.85
        for x in range(16):
            d = x - 7.5
            if abs(d) <= half:
                k = 1.25 - 0.08 * abs(y - 6) - (0.25 if d > 0 else 0)
                if abs(d) > half - 0.8: k *= 0.7
                im.putpixel((x, y), tuple(min(255, int(c * k)) for c in rgb) + (255,))
    for p in ((6, 4), (6, 5), (7, 3)): im.putpixel(p, (255, 255, 255, 255))
    return im

visor().save(f"{A}/textures/item/link_visor.png")
crystal((90, 230, 150)).save(f"{A}/textures/item/mend_crystal.png")
crystal((100, 170, 255)).save(f"{A}/textures/item/recall_crystal.png")
for n in ("link_visor", "mend_crystal", "recall_crystal"):
    json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"spirelink:item/{n}"}}, open(f"{A}/models/item/{n}.json", "w"))
print("items ok")
