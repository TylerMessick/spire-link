"""Spire Link weapons: one spec builds the GeckoLib model, textures, glowmask, idle animation, item model,
Epic Fight capability and the preview data, so the game and the preview page can't drift apart.

Coordinates: each weapon is designed upright in "weapon space" (y along the blade, grip centred at y=0, x across the
blade, z through it). It is then placed in Bedrock space so that, with vanilla handheld display transforms, the hand
holds the grip exactly where it holds a vanilla sword: the grip pivot sits at Java (-4.5, -4.5) px from the item centre
(Bedrock x is mirrored), and the root bone leans the weapon 45 degrees like the vanilla sprite.
"""
import json, math, os, random
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src/main/resources")
A = os.path.join(RES, "assets/spirelink")
TEX = 64
TEX_H = 128
SW = 8  # swatch size

# ----------------------------------------------------------------------------- materials
# name: (base rgb, glow?, style)  style: metal | cloth | wood | gem | glow | crystal
MAT = {
    "steel":       ((168, 178, 192), False, "metal"),
    "steel_light": ((214, 222, 232), False, "metal"),
    "steel_dark":  ((98, 106, 120), False, "metal"),
    "edge":        ((236, 242, 250), False, "metal"),
    "iron_dark":   ((58, 62, 72), False, "metal"),
    "gold":        ((226, 178, 74), False, "metal"),
    "gold_dark":   ((158, 112, 42), False, "metal"),
    "bronze":      ((170, 112, 66), False, "metal"),
    "rose":        ((222, 148, 136), False, "metal"),
    "black":       ((34, 32, 42), False, "metal"),
    "black_hi":    ((70, 64, 88), False, "metal"),
    "leather":     ((112, 70, 44), False, "cloth"),
    "leather_dk":  ((66, 40, 28), False, "cloth"),
    "wrap_red":    ((150, 30, 44), False, "cloth"),
    "wrap_blue":   ((70, 120, 170), False, "cloth"),
    "wrap_black":  ((30, 28, 34), False, "cloth"),
    "wood":        ((96, 64, 42), False, "wood"),
    "ice":         ((150, 214, 246), False, "crystal"),
    "ice_light":   ((214, 244, 255), False, "crystal"),
    "viper":       ((70, 96, 70), False, "metal"),
    "violet_st":   ((120, 96, 168), False, "metal"),
    "leaf":        ((70, 140, 70), False, "metal"),
    "teal":        ((60, 150, 150), False, "metal"),
    "silver_blue": ((170, 190, 220), False, "metal"),
    "pink":        ((230, 140, 180), False, "metal"),
    "obsidian":    ((40, 30, 56), False, "crystal"),
    "g_soul":      ((110, 255, 170), True, "glow"),
    "g_gold":      ((255, 232, 140), True, "glow"),
    "g_violet":    ((200, 120, 255), True, "glow"),
    "g_ice":       ((150, 232, 255), True, "glow"),
    "g_ember":     ((255, 120, 50), True, "glow"),
    "g_sun":       ((255, 214, 96), True, "glow"),
    "g_wind":      ((170, 255, 214), True, "glow"),
    "g_rose":      ((255, 170, 200), True, "glow"),
    "g_green":     ((120, 255, 110), True, "glow"),
    "gem_blue":    ((70, 150, 255), True, "gem"),
    "gem_red":     ((235, 50, 70), True, "gem"),
    "gem_green":   ((70, 230, 110), True, "gem"),
    "gem_violet":  ((170, 80, 255), True, "gem"),
    "gem_gold":    ((255, 196, 60), True, "gem"),
}


def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(c, k):
    return tuple(clamp(x * k) for x in c)


def paint_swatch(img, ox, oy, rgb, style, side, seed):
    """An 8x8 tile: lit face or side face, with the material's texture."""
    r = random.Random(seed)
    base = shade(rgb, 0.78 if side else 1.0)
    for y in range(SW):
        for x in range(SW):
            c = list(base)
            if style == "metal":
                # brushed metal: vertical gradient, faint streaks, bright top-left bevel
                k = 1.08 - 0.16 * (y / (SW - 1)) + (0.04 if (x * 7 + y * 3) % 5 == 0 else 0) + r.uniform(-0.025, 0.025)
                if x == 0 or y == 0: k += 0.12
                if x == SW - 1 or y == SW - 1: k -= 0.1
            elif style == "cloth":
                # diagonal wrap pattern
                k = 1.0 + (0.14 if (x + y) % 4 < 2 else -0.08) + r.uniform(-0.04, 0.04)
            elif style == "wood":
                k = 1.0 + 0.1 * math.sin(x * 1.7 + r.uniform(0, 0.6)) + r.uniform(-0.05, 0.05)
            elif style == "crystal":
                k = 1.0 + (0.22 if (x - y) % 5 == 0 else 0) + 0.1 * (1 - y / SW) + r.uniform(-0.03, 0.03)
            elif style == "gem":
                d = math.hypot(x - 2.5, y - 2.5)
                k = 1.25 - d * 0.1
                if (x, y) in ((2, 2), (2, 3), (3, 2)): k = 1.8
            else:  # glow
                k = 1.0 + 0.15 * (1 - abs(x - 3.5) / 3.5) + r.uniform(-0.03, 0.03)
            img.putpixel((ox + x, oy + y), tuple(clamp(v * k) for v in c) + (255,))


def build_atlas():
    img = Image.new("RGBA", (TEX, TEX_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TEX, TEX_H), (0, 0, 0, 0))
    slots = {}
    i = 0
    for name, (rgb, is_glow, style) in MAT.items():
        for side in (False, True):
            ox, oy = (i % (TEX // SW)) * SW, (i // (TEX // SW)) * SW
            paint_swatch(img, ox, oy, rgb, style, side, hash(name) & 0xFFFF)
            if is_glow:
                for y in range(SW):
                    for x in range(SW):
                        glow.putpixel((ox + x, oy + y), img.getpixel((ox + x, oy + y)))
            slots[(name, side)] = (ox, oy)
            i += 1
    assert i <= (TEX // SW) * (TEX_H // SW), "atlas full"
    return img, glow, slots


# ----------------------------------------------------------------------------- weapon designs
class W:
    def __init__(self):
        self.cubes = []  # (x0, y0, z0, w, h, d, mat, bone)

    def box(self, x0, y0, z0, w, h, d, mat, bone="body"):
        self.cubes.append((x0, y0, z0, w, h, d, mat, bone))

    def c(self, cx, y0, w, h, d, mat, bone="body", cz=0.0):
        """Box centred on x (and z) starting at y0."""
        self.box(cx - w / 2, y0, cz - d / 2, w, h, d, mat, bone)


def tip(w, y, width, mat, cz=0.0, d=1, steps=None):
    """Tapered point: halves the width every step."""
    width = int(width)
    while width > 0:
        w.c(0, y, width, 2 if width > 1 else 1, d, mat, cz=cz)
        y += 2 if width > 1 else 1
        width -= 2
    return y


def novice_blade():
    w = W()
    w.c(0, -5, 3, 2, 3, "steel_dark")                 # pommel
    w.c(0, -3, 2, 6, 2, "leather")                    # grip
    w.c(0, 3, 8, 1, 2, "steel")                       # crossguard
    w.c(0, 3.99, 10, 1, 1, "steel_dark")              # guard tips line
    w.c(0, 4, 2, 1, 3, "steel_dark")                  # ricasso block
    for x, m in ((-1, "edge"), (0, "steel_dark"), (1, "edge")):
        w.box(x - 0.5, 5, -0.5, 1, 15, 1, m)          # edge | fuller | edge
    tip(w, 20, 3, "steel_light")
    return w, {"len": 28}


def frostline_sword():
    w = W()
    w.c(0, -6, 3, 2, 3, "ice_light")
    w.c(0, -5.5, 1, 1, 1, "gem_blue", "gem", cz=-1.6)
    w.c(0, -4, 2, 7, 2, "wrap_blue")
    w.c(0, 3, 4, 2, 3, "steel_light")                 # guard core
    w.c(0, 3.5, 1, 1, 1, "gem_blue", "gem", cz=-1.6)
    for s in (-1, 1):                                 # crystal wings climbing outward
        for k, (dx, dy, hh) in enumerate(((3, 3, 2), (4.5, 4, 2), (5.5, 5, 2))):
            w.box(s * dx - 0.5, dy, -0.5, 1, hh, 1, "ice" if k < 2 else "ice_light")
    w.c(0, 5, 4, 16, 1, "ice")                        # crystal blade
    w.c(0, 5, 1, 16, 1.2, "g_ice", "glow")            # frozen core
    for s in (-1, 1):
        w.box(s * 2 - (0.5 if s > 0 else -0.5) - 0.5, 6, -0.5, 1, 14, 1, "ice_light")
    tip(w, 21, 4, "ice_light")
    return w, {"len": 30}


def umbral_longsword():
    w = W()
    w.c(0, -8, 1, 2, 1, "black_hi")                   # pommel spike
    w.c(0, -6, 3, 2, 3, "black")
    w.c(0, -5.5, 1, 1, 1, "gem_violet", "gem", cz=-1.6)
    w.c(0, -4, 2, 7, 2, "wrap_black")
    for y in (-3, 0, 2):
        w.c(0, y, 2.4, 0.6, 2.4, "gold_dark")         # grip bands
    w.c(0, 3, 9, 2, 2, "black")                       # guard
    for s in (-1, 1):
        w.box(s * 4.5 - 0.5, 1.5, -0.5, 1, 2, 1, "black_hi")  # down-swept quillons
    w.c(0, 3.4, 1, 1, 1, "gem_violet", "gem", cz=-1.1)
    w.c(0, 5, 4, 18, 1, "black")
    w.c(0, 5, 2, 17, 1.1, "black_hi")                 # raised spine
    for s in (-1, 1):
        w.box(s * 2.25 - 0.25, 5, -0.55, 0.5, 18, 1.1, "g_violet", "glow")  # violet edges
    tip(w, 23, 4, "black")
    w.c(0, 23, 0.6, 3, 1.1, "g_violet", "glow")
    return w, {"len": 33}


def knuckle_bow(w, mat, top=3, side=-1):
    # a C-shaped bow from guard to pommel on one side
    w.box(side * 2.5 - 0.5, -4, -0.5, 1, 7, 1, mat)
    w.box(side * 1.5 - 0.5, -5, -0.5, 1, 1, 1, mat)
    w.box(side * 1.5 - 0.5, top, -0.5, 1, 1, 1, mat)


def gale_rapier():
    w = W()
    w.c(0, -6, 2, 2, 2, "steel_light")
    w.c(0, -4, 1.5, 7, 1.5, "leather_dk")
    knuckle_bow(w, "steel_light")
    w.c(0, 3, 5, 1, 5, "steel")                       # cup
    w.c(0, 3, 1, 1, 1, "gem_green", "gem", cz=-2.6)
    for s in (-1, 1):
        w.box(s * 3.5 - 0.5, 3, -0.5, 1, 1, 1, "steel_light")
        w.box(s * 4 - 0.5, 4, -0.5, 1, 1, 1, "steel_light")
    w.c(0, 4, 1, 22, 1, "edge")
    w.c(0, 4, 0.4, 20, 1.15, "g_wind", "glow")
    w.c(0, 26, 0.5, 2, 0.6, "edge")
    return w, {"len": 34}


def starthorn_rapier():
    w = W()
    w.c(0, -6.5, 2, 2, 2, "rose")
    w.c(0, -6, 0.8, 0.8, 0.8, "gem_gold", "gem", cz=-1.2)
    w.c(0, -4.5, 1.5, 7.5, 1.5, "wrap_red")
    knuckle_bow(w, "rose", top=3)
    knuckle_bow(w, "rose", top=3, side=1)
    # star guard: four points
    w.c(0, 3, 7, 1, 1, "rose")
    w.c(0, 1.5, 1, 4, 1, "rose")
    w.c(0, 3, 1, 1, 7, "rose")
    w.c(0, 2.6, 2, 1.8, 2, "gem_gold", "gem")
    w.c(0, 4.5, 1.2, 23, 1, "steel_light")
    w.c(0, 4.5, 0.5, 21, 1.15, "g_rose", "glow")
    w.c(0, 27.5, 0.6, 2, 0.6, "edge")
    return w, {"len": 35}


def ember_katana():
    w = W()
    w.c(0, -8, 2.4, 1.2, 2.4, "gold_dark")           # kashira
    w.c(0, -7, 2, 10, 2, "wrap_black")
    for y in range(-6, 3, 2):
        w.c(0, y, 2.2, 1, 2.2, "wrap_red")            # diamond wrap
    w.c(0, 3, 5, 1, 5, "gold_dark")                   # round guard (tsuba)
    w.c(0, 3, 3.6, 1.05, 5.8, "gold_dark")
    w.c(0, 3, 5.8, 1.05, 3.6, "gold_dark")
    w.c(0, 4, 2.4, 1.5, 1.6, "gold")                  # habaki
    # curved blade: segments that drift sideways
    drift = [0, 0, 0.25, 0.5, 0.75, 1.0, 1.4, 1.8]
    for i, dx in enumerate(drift):
        y = 5.5 + i * 3
        w.box(-1 + dx, y, -0.5, 2, 3, 1, "steel_light")
        w.box(-1.4 + dx, y, -0.45, 0.5, 3, 0.9, "g_ember", "glow")   # glowing edge
    w.box(-1 + 2.2, 29.5, -0.5, 1.4, 2, 1, "steel_light")
    w.box(-0.7 + 2.6, 31.5, -0.5, 0.8, 1, 1, "edge")
    return w, {"len": 40}


def titans_cleaver():
    w = W()
    w.c(0, -9, 3.5, 2.5, 3.5, "bronze")
    w.c(0, -7, 2.2, 10, 2.2, "leather")
    for y in (-5, -1, 2):
        w.c(0, y, 2.6, 0.8, 2.6, "bronze")
    w.c(0, 3, 10, 3, 3, "bronze")                     # heavy guard
    for s in (-1, 1):
        w.c(s * 4, 2.5, 1.2, 1.2, 3.4, "iron_dark")   # rivets
    w.c(0, 6, 8, 20, 1, "steel")                      # slab
    w.box(-4, 6, -0.75, 1.5, 20, 1.5, "steel_dark")   # thick spine (left)
    w.box(3, 6, -0.5, 1.2, 20, 1.02, "edge")          # edge (right)
    for y in (9, 14, 19):
        w.c(-1.5, y, 1.2, 1.2, 1.3, "iron_dark")      # bolt holes
    w.box(-4, 26, -0.6, 6, 2, 1.2, "steel")           # chopped tip
    w.box(-4, 28, -0.6, 3, 1, 1.2, "steel_dark")
    return w, {"len": 38}


def sunforge_claymore():
    w = W()
    w.c(0, -10, 4, 3, 4, "gold")                      # sun pommel
    w.c(0, -9.5, 1.4, 1.4, 1.4, "gem_gold", "gem", cz=-2.2)
    w.c(0, -7, 2.4, 10, 2.4, "wrap_red")
    for y in (-4, 0):
        w.c(0, y, 2.8, 0.8, 2.8, "gold")
    w.c(0, 3, 12, 2, 3, "gold")                       # wide guard
    for s in (-1, 1):
        w.box(s * 6 - 1, 3, -1.5, 2, 4, 3, "gold_dark")  # upturned ends
    w.c(0, 2, 5, 5, 3.2, "gold")                      # sun disc
    w.c(0, 3, 2.6, 2.6, 3.6, "gem_gold", "gem")
    for (dx, dy) in ((0, 7), (0, -2), (-3.6, 2.5), (3.6, 2.5)):
        w.c(dx, dy, 1, 1, 2.6, "g_sun", "glow")       # rays
    w.c(0, 7, 6, 21, 1.2, "steel_light")
    w.c(0, 7, 2, 21, 1.4, "gold")                     # gilded central ridge
    w.c(0, 8, 0.6, 19, 1.6, "g_sun", "glow")          # sunfire line
    for s in (-1, 1):
        w.box(s * 3 - (1 if s > 0 else 0), 7, -0.5, 1, 21, 1.05, "edge")
    tip(w, 28, 6, "steel_light", d=1.2)
    w.c(0, 28, 0.6, 4, 1.6, "g_sun", "glow")
    return w, {"len": 44}


def viper_kris():
    w = W()
    w.c(0, -5.5, 2.5, 2, 3, "viper")                  # snake head pommel
    for s in (-1, 1):
        w.box(s * 0.9 - 0.3, -5, -1.7, 0.6, 0.6, 0.6, "gem_green", "gem")
    w.c(0, -3.5, 1.6, 5.5, 1.6, "leather_dk")
    w.c(0, 2, 6, 1, 2, "viper")
    w.c(0, 2, 2, 2, 2.2, "gold_dark")
    for i in range(6):                                # wavy blade
        dx = (0.5 if i % 2 == 0 else -0.5)
        w.box(-1 + dx, 3 + i * 2, -0.5, 2, 2, 1, "steel")
        w.box(-0.25 + dx, 3 + i * 2, -0.55, 0.5, 2, 1.1, "g_green", "glow")
    tip(w, 15, 2, "steel_light")
    return w, {"len": 22}


def skyreach_spear():
    w = W()
    w.c(0, -14, 2, 2, 2, "steel_dark")                # butt cap
    w.c(0, -12, 1.6, 30, 1.6, "wood")                 # shaft
    for y in (-6, 0, 6, 12):
        w.c(0, y, 2, 1, 2, "steel_light")             # silver bands
    w.c(0, -3, 2, 6, 2, "wrap_blue")                  # grip wrap
    w.c(0, 18, 3, 2, 3, "violet_st")                  # socket
    for s in (-1, 1):                                 # wings
        w.box(s * 2.5 - 0.5, 18, -0.5, 1, 2, 1, "violet_st")
        w.box(s * 3.5 - 0.5, 17, -0.5, 1, 2, 1, "violet_st")
    w.c(0, 20, 4, 6, 1, "violet_st")                  # leaf head
    w.c(0, 20, 1, 8, 1.2, "g_violet", "glow")
    w.c(0, 26, 2, 2, 1, "violet_st")
    w.c(0, 28, 1, 2, 1, "steel_light")
    w.c(0, 19, 1, 1, 1, "gem_violet", "gem", cz=-1.4)
    return w, {"len": 44, "grip": -1}


def wayfarer_blade():
    """The starter sword: clean steel with a cyan link-line down the fuller and a small visor-blue gem."""
    w = W()
    w.c(0, -6, 3, 2, 3, "steel_dark")
    w.c(0, -5.5, 1, 1, 1, "gem_blue", "gem", cz=-1.6)
    w.c(0, -4, 2, 7, 2, "wrap_blue")
    for y in (-2, 1):
        w.c(0, y, 2.4, 0.6, 2.4, "steel_light")
    w.c(0, 3, 8, 1.5, 2, "steel")
    for s in (-1, 1):
        w.box(s * 4 - 0.5, 3.5, -0.5, 1, 1.5, 1, "steel_light")      # upturned tips
    w.c(0, 3.4, 1, 1, 1, "gem_blue", "gem", cz=-1.1)
    w.c(0, 4.5, 3, 16, 1, "steel_light")
    w.c(0, 5, 1, 14, 1.1, "steel_dark")
    w.c(0, 5.5, 0.4, 13, 1.15, "g_ice", "glow")
    for s in (-1, 1):
        w.box(s * 1.5 - (1 if s > 0 else 0) + (0.5 if s > 0 else 0) - 0.5 + (0 if s > 0 else 0.5), 4.5, -0.5, 0.5, 16, 1.02, "edge")
    tip(w, 20.5, 3, "steel_light")
    return w, {"len": 29}


# --------------------------------------------------------------------- parametric families for the second armoury
def longblade(blade, edge, fuller, guard, grip, pommel, gem, glow, length=16, width=3, guard_w=8, flare=False, leafy=False):
    w = W()
    w.c(0, -6, 3, 2, 3, pommel)
    if gem: w.c(0, -5.5, 1, 1, 1, gem, "gem", cz=-1.6)
    w.c(0, -4, 2, 7, 2, grip)
    w.c(0, 3, guard_w, 1.5, 2, guard)
    if flare:
        for s in (-1, 1): w.box(s * guard_w / 2 - 0.5, 1.5, -0.5, 1, 2, 1, guard)
    if leafy:
        for s in (-1, 1):
            w.box(s * (guard_w / 2 + 0.5) - 0.5, 3.5, -0.5, 1, 1.5, 1, "leaf")
            w.box(s * (guard_w / 2 - 0.5) - 0.5, 4.5, -0.5, 1, 1, 1, "leaf")
    if gem: w.c(0, 3.3, 1, 1, 1, gem, "gem", cz=-1.1)
    w.c(0, 4.5, width, length, 1, blade)
    w.c(0, 5, 1, length - 2, 1.1, fuller)
    if glow: w.c(0, 5.5, 0.4, length - 3, 1.15, glow, "glow")
    for s in (-1, 1):
        w.box(s * (width / 2) - (0.5 if s > 0 else 0), 4.5, -0.5, 0.5, length, 1.02, edge)
    tip(w, 4.5 + length, width, edge)
    return w


def rapier(blade, guard, grip, gem, glow, cup=5, length=22):
    w = W()
    w.c(0, -6, 2, 2, 2, guard)
    w.c(0, -4, 1.5, 7, 1.5, grip)
    knuckle_bow(w, guard)
    w.c(0, 3, cup, 1, cup, guard)
    if gem: w.c(0, 3, 1, 1, 1, gem, "gem", cz=-cup / 2 - 0.1)
    for s in (-1, 1): w.box(s * (cup / 2 + 0.5) - 0.5, 3.5, -0.5, 1, 1, 1, guard)
    w.c(0, 4, 1, length, 1, blade)
    if glow: w.c(0, 4, 0.4, length - 2, 1.15, glow, "glow")
    w.c(0, 4 + length, 0.5, 2, 0.6, blade)
    return w


def katana(blade, edge_glow, wrap, wrap2, guard, length_segments=8):
    w = W()
    w.c(0, -8, 2.4, 1.2, 2.4, guard)
    w.c(0, -7, 2, 10, 2, wrap)
    for y in range(-6, 3, 2): w.c(0, y, 2.2, 1, 2.2, wrap2)
    w.c(0, 3, 5, 1, 5, guard)
    w.c(0, 3, 3.6, 1.05, 5.8, guard)
    w.c(0, 3, 5.8, 1.05, 3.6, guard)
    w.c(0, 4, 2.4, 1.5, 1.6, "gold")
    drift = [0, 0, 0.25, 0.5, 0.75, 1.0, 1.4, 1.8, 2.2][:length_segments]
    for i, dx in enumerate(drift):
        y = 5.5 + i * 3
        w.box(-1 + dx, y, -0.5, 2, 3, 1, blade)
        w.box(-1.4 + dx, y, -0.45, 0.5, 3, 0.9, edge_glow, "glow")
    end = 5.5 + len(drift) * 3
    w.box(-1 + drift[-1] + 0.4, end, -0.5, 1.4, 2, 1, blade)
    w.box(-0.7 + drift[-1] + 0.8, end + 2, -0.5, 0.8, 1, 1, "edge")
    return w


def greatsword(blade, spine, edge, guard, grip, gem, glow, width=7, length=21, crystal=False):
    w = W()
    w.c(0, -9, 3.5, 2.5, 3.5, guard)
    if gem: w.c(0, -8.5, 1.2, 1.2, 1.2, gem, "gem", cz=-2)
    w.c(0, -7, 2.2, 10, 2.2, grip)
    w.c(0, 3, width + 4, 3, 3, guard)
    w.c(0, 6, width, length, 1.2, blade)
    w.c(0, 6, 2, length, 1.5, spine)
    if glow: w.c(0, 7, 0.6, length - 2, 1.7, glow, "glow")
    for s in (-1, 1): w.box(s * (width / 2) - (1 if s > 0 else 0), 6, -0.55, 1, length, 1.1, edge)
    if crystal:
        for i, (dx, dy) in enumerate(((-2, 10), (2, 15), (-1.5, 20))):
            w.c(dx, dy, 1.2, 2.5, 1.8, "ice_light")
    tip(w, 6 + length, width, edge, d=1.2)
    return w


def dagger(blade, guard, grip, gem, glow, length=10, curved=False):
    w = W()
    w.c(0, -5.5, 2, 1.5, 2, guard)
    if gem: w.c(0, -5, 0.8, 0.8, 0.8, gem, "gem", cz=-1.1)
    w.c(0, -4, 1.6, 5.5, 1.6, grip)
    w.c(0, 1.5, 5, 1, 2, guard)
    for i in range(length // 2):
        dx = (i * 0.35) if curved else 0
        w.box(-1 + dx, 2.5 + i * 2, -0.5, 2, 2, 1, blade)
        if glow: w.box(-0.25 + dx, 2.5 + i * 2, -0.55, 0.5, 2, 1.1, glow, "glow")
    tip(w, 2.5 + length, 2, "edge")
    return w


def polearm(head, shaft, band, wrap, gem, glow, head_kind="leaf", length=30):
    w = W()
    w.c(0, -14, 2, 2, 2, band)
    w.c(0, -12, 1.6, length, 1.6, shaft)
    for y in range(-6, length - 12, 6): w.c(0, y, 2, 1, 2, band)
    w.c(0, -3, 2, 6, 2, wrap)
    top = length - 12
    w.c(0, top, 3, 2, 3, band)
    if head_kind == "leaf":
        w.c(0, top + 2, 4, 6, 1, head); w.c(0, top + 8, 2, 2, 1, head); w.c(0, top + 10, 1, 2, 1, "edge")
    elif head_kind == "glaive":
        w.box(-1, top + 2, -0.5, 4, 9, 1, head); w.box(1, top + 11, -0.5, 2, 2, 1, head); w.box(-1, top + 4, -0.55, 1, 7, 1.1, "edge")
    elif head_kind == "halberd":
        w.c(0, top + 2, 1.5, 10, 1.2, head)
        w.box(-6, top + 3, -0.5, 5, 5, 1, head); w.box(-6.5, top + 4, -0.55, 1, 3, 1.1, "edge")
        w.box(1, top + 4, -0.5, 3, 1.5, 1, head); w.box(3.5, top + 4.5, -0.5, 1.5, 1, 1, head)
    else:  # lance
        for i, wd in enumerate((4, 3.2, 2.4, 1.6, 0.8)):
            w.c(0, top + 2 + i * 2.2, wd, 2.2, wd, head)
    if glow: w.c(0, top + 2, 0.8, 8, 1.3, glow, "glow")
    if gem: w.c(0, top + 1, 1, 1, 1, gem, "gem", cz=-1.6)
    return w


def brambleguard_sword(): return longblade("steel", "edge", "leaf", "leaf", "leather", "wood", "gem_green", "g_green", leafy=True), {"len": 29}
def dawnsteel_saber(): return longblade("steel_light", "edge", "gold", "gold", "wrap_red", "gold", "gem_gold", "g_gold", length=17, flare=True), {"len": 30}
def riftglass_blade(): return longblade("violet_st", "g_violet", "obsidian", "black", "wrap_black", "black_hi", "gem_violet", "g_violet", length=18, width=4), {"len": 31}
def sandsting_rapier(): return rapier("steel_light", "teal", "leather", "gem_gold", "g_gold"), {"len": 33}
def moonthread_rapier(): return rapier("silver_blue", "steel_light", "wrap_blue", "gem_blue", "g_ice", cup=6, length=24), {"len": 35}
def frostbite_katana(): return katana("ice_light", "g_ice", "wrap_blue", "steel_light", "silver_blue"), {"len": 40}
def nightbloom_katana(): return katana("black_hi", "g_rose", "wrap_black", "pink", "black"), {"len": 40}
def glacierbreaker(): return greatsword("ice", "silver_blue", "ice_light", "steel_light", "wrap_blue", "gem_blue", "g_ice", crystal=True), {"len": 38}
def cinderfall_greatsword(): return greatsword("black", "iron_dark", "g_ember", "bronze", "wrap_red", "gem_red", "g_ember", width=8, length=23), {"len": 41}
def soulreaver_cleaver(): return greatsword("steel_dark", "black", "g_soul", "black_hi", "wrap_black", "gem_green", "g_soul", width=8, length=22), {"len": 40}
def thornfang_dagger(): return dagger("leaf", "wood", "leather_dk", "gem_green", "g_green", curved=True), {"len": 21}
def duskneedle(): return dagger("violet_st", "black", "wrap_black", "gem_violet", "g_violet", length=12), {"len": 23}
def dunewind_glaive(): return polearm("bronze", "wood", "gold_dark", "wrap_red", "gem_gold", "g_gold", "glaive"), {"len": 44}
def frostpike_lance(): return polearm("ice_light", "silver_blue", "steel_light", "wrap_blue", "gem_blue", "g_ice", "lance"), {"len": 44}
def emberhook_halberd(): return polearm("iron_dark", "wood", "bronze", "leather", "gem_red", "g_ember", "halberd"), {"len": 44}


DESIGNS = {
    "wayfarer_blade": (wayfarer_blade, "sword"),
    "novice_blade": (novice_blade, "sword"),
    "frostline_sword": (frostline_sword, "sword"),
    "umbral_longsword": (umbral_longsword, "longsword"),
    "gale_rapier": (gale_rapier, "sword"),
    "starthorn_rapier": (starthorn_rapier, "sword"),
    "ember_katana": (ember_katana, "uchigatana"),
    "titans_cleaver": (titans_cleaver, "greatsword"),
    "sunforge_claymore": (sunforge_claymore, "greatsword"),
    "viper_kris": (viper_kris, "dagger"),
    "skyreach_spear": (skyreach_spear, "spear"),
    "brambleguard_sword": (brambleguard_sword, "sword"),
    "dawnsteel_saber": (dawnsteel_saber, "sword"),
    "riftglass_blade": (riftglass_blade, "longsword"),
    "sandsting_rapier": (sandsting_rapier, "sword"),
    "moonthread_rapier": (moonthread_rapier, "sword"),
    "frostbite_katana": (frostbite_katana, "uchigatana"),
    "nightbloom_katana": (nightbloom_katana, "uchigatana"),
    "glacierbreaker": (glacierbreaker, "greatsword"),
    "cinderfall_greatsword": (cinderfall_greatsword, "greatsword"),
    "soulreaver_cleaver": (soulreaver_cleaver, "greatsword"),
    "thornfang_dagger": (thornfang_dagger, "dagger"),
    "duskneedle": (duskneedle, "dagger"),
    "dunewind_glaive": (dunewind_glaive, "spear"),
    "frostpike_lance": (frostpike_lance, "spear"),
    "emberhook_halberd": (emberhook_halberd, "spear"),
}

GRIP_X, GRIP_Y = 4.5, -4.5  # Bedrock coords of the grip (Java -4.5, -4.5)


def face_uv(slots, mat, w, h, side, salt):
    ox, oy = slots[(mat, side)]
    uw, uh = max(min(w, SW), 0.01), max(min(h, SW), 0.01)
    # pick a sub-window of the swatch so neighbouring faces don't look identical
    sx = (salt * 3) % max(1, int(SW - uw) + 1) if uw < SW else 0
    sy = (salt * 5) % max(1, int(SW - uh) + 1) if uh < SW else 0
    return {"uv": [ox + sx, oy + sy], "uv_size": [round(uw, 3), round(uh, 3)]}


def geo(name, w, slots):
    bones = {"root": {"name": "root", "pivot": [GRIP_X, GRIP_Y, 0], "rotation": [0, 0, -45], "cubes": []}}
    cubes_by_bone = {}
    for i, (x0, y0, z0, cw, ch, cd, mat, bone) in enumerate(w.cubes):
        bx = GRIP_X - (x0 + cw)  # weapon x (right) -> bedrock -x, so this lands on the Java right
        cube = {
            "origin": [round(bx, 3), round(GRIP_Y + y0, 3), round(z0, 3)],
            "size": [round(cw, 3), round(ch, 3), round(cd, 3)],
            "uv": {
                "north": face_uv(slots, mat, cw, ch, False, i),
                "south": face_uv(slots, mat, cw, ch, False, i + 1),
                "east": face_uv(slots, mat, cd, ch, True, i + 2),
                "west": face_uv(slots, mat, cd, ch, True, i + 3),
                "up": face_uv(slots, mat, cw, cd, False, i + 4),
                "down": face_uv(slots, mat, cw, cd, True, i + 5),
            },
        }
        cubes_by_bone.setdefault(bone, []).append(cube)
    out = [bones["root"]]
    for bone, cubes in cubes_by_bone.items():
        # gem and glow bones pulse around their own centre
        xs = [c["origin"][0] + c["size"][0] / 2 for c in cubes]
        ys = [c["origin"][1] + c["size"][1] / 2 for c in cubes]
        zs = [c["origin"][2] + c["size"][2] / 2 for c in cubes]
        piv = [round(sum(xs) / len(xs), 3), round(sum(ys) / len(ys), 3), round(sum(zs) / len(zs), 3)]
        out.append({"name": bone, "parent": "root", "pivot": piv if bone == "gem" else [GRIP_X, GRIP_Y, 0], "cubes": cubes})
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": "geometry.spirelink." + name, "texture_width": TEX, "texture_height": TEX_H,
                            "visible_bounds_width": 4, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1, 0]},
            "bones": out,
        }],
    }


def animation(name, has_gem, has_glow):
    bones = {}
    if has_gem:
        bones["gem"] = {"scale": {"0.0": [1, 1, 1], "1.2": [1.18, 1.18, 1.18], "2.4": [1, 1, 1]}}
    if has_glow:
        bones["glow"] = {"scale": {"0.0": [1, 1, 1], "0.6": [1.06, 1.0, 1.25], "1.2": [1, 1, 1], "1.8": [1.03, 1.0, 1.12], "2.4": [1, 1, 1]}}
    if not bones:
        bones["root"] = {"rotation": {"0.0": [0, 0, -45], "2.4": [0, 0, -45]}}
    return {"format_version": "1.8.0", "animations": {f"animation.{name}.idle": {"loop": True, "animation_length": 2.4, "bones": bones}}}


def item_model(length):
    gui = round(min(0.95, 17.0 / (length * 0.74)), 3)
    # the model's visual centre (Java px from item centre), to re-centre it in slots and frames
    cx = -GRIP_X + math.sin(math.radians(45)) * (length / 2 - 6)
    cy = GRIP_Y + math.cos(math.radians(45)) * (length / 2 - 6)
    tg = [round(-cx * gui, 2), round(-cy * gui, 2), 0]
    return {
        "parent": "builtin/entity",
        "gui_light": "front",
        "display": {
            "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
            "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
            "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
            "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
            "gui": {"rotation": [12, -24, 0], "translation": tg, "scale": [gui, gui, gui]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 180, 0], "translation": tg, "scale": [gui * 1.1] * 3},
            "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
        },
    }


EF = {
    "sword": {"armor_negation": 0.0, "impact": 0.5, "max_strikes": 1},
    "longsword": {"armor_negation": 0.0, "impact": 0.9, "max_strikes": 1},
    "uchigatana": {"armor_negation": 10.0, "impact": 0.6, "max_strikes": 1},
    "greatsword": {"armor_negation": 0.0, "impact": 2.0, "max_strikes": 3},
    "dagger": {"armor_negation": 0.0, "impact": 0.3, "max_strikes": 1},
    "spear": {"armor_negation": 10.0, "impact": 1.0, "max_strikes": 1},
}


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=1)


def main():
    atlas, glow, slots = build_atlas()
    preview = {"atlas": "atlas.png", "weapons": {}}
    for name, (fn, ef) in DESIGNS.items():
        w, meta = fn()
        g = geo(name, w, slots)
        write(f"{A}/geo/item/{name}.geo.json", g)
        bones = {c[7] for c in w.cubes}
        write(f"{A}/animations/item/{name}.animation.json", animation(name, "gem" in bones, "glow" in bones))
        write(f"{A}/models/item/{name}.json", item_model(meta["len"]))
        os.makedirs(f"{A}/textures/item", exist_ok=True)
        atlas.save(f"{A}/textures/item/{name}.png")
        glow.save(f"{A}/textures/item/{name}_glowmask.png")
        write(f"{RES}/data/spirelink/capabilities/weapons/{name}.json",
              {"type": f"epicfight:{ef}", "attributes": {"common": EF[ef]}})
        preview["weapons"][name] = {"geo": g, "len": meta["len"], "ef": ef}
    os.makedirs(os.path.join(ROOT, "preview"), exist_ok=True)
    atlas.save(os.path.join(ROOT, "preview/atlas.png"))
    glow.save(os.path.join(ROOT, "preview/atlas_glow.png"))
    with open(os.path.join(ROOT, "preview/weapons.js"), "w") as f:
        f.write("window.WEAPONS = " + json.dumps(preview["weapons"]) + ";\n")
    print("weapons:", len(DESIGNS), "materials:", len(MAT))


if __name__ == "__main__":
    main()
