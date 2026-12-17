"""Kaos, the Undead Ruler: one spec builds the Java model layer (KaosParts.java), the five armour textures and their
soul-fire glow layers, and the preview data, so game and preview stay identical.

Model space is vanilla's: pixels, y down, feet at y=24, the face looks toward -z. Box UVs use vanilla's layout.
"""
import json, math, os, random
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, "src/main/java/com/messickmedia/spirelink/client/KaosParts.java")
TEXDIR = os.path.join(ROOT, "src/main/resources/assets/spirelink/textures/entity")
TW, TH = 256, 128

# ----------------------------------------------------------------------------- rig
# part: name, parent, pivot (relative to parent pivot), rotation (x,y,z rad), cubes [(x,y,z,w,h,d,mat,inflate)]
PARTS = []


def part(name, parent, pivot, cubes, rot=(0, 0, 0)):
    PARTS.append({"name": name, "parent": parent, "pivot": list(pivot), "rot": list(rot), "cubes": cubes})


def C(x, y, z, w, h, d, mat, inf=0.0):
    return [x, y, z, w, h, d, mat, inf]


part("hips", None, (0, 8, 0), [
    C(-5, -2, -3, 10, 4, 6, "armor"),
    C(-1, -1, -3.5, 2, 3, 1, "trim"),                          # belt buckle
])
part("tasset_f", "hips", (0, 2, -3), [C(-4.5, 0, -0.5, 9, 7, 1, "cloth")], (-0.08, 0, 0))
part("tasset_b", "hips", (0, 2, 3), [C(-4.5, 0, -0.5, 9, 8, 1, "cloth")], (0.08, 0, 0))
part("torso", "hips", (0, -2, 0), [
    C(-1.5, -8, -1, 3, 8, 3, "bone"),                         # exposed spine
    C(-4, -7, -2.5, 8, 1, 5, "bone"), C(-4.5, -5, -2.5, 9, 1, 5, "bone"), C(-4, -3, -2.5, 8, 1, 5, "bone"),  # ribs
    C(-6, -16, -4, 12, 9, 8, "armor"),                         # breastplate
    C(-5, -15, -4.6, 10, 6, 1, "plate"),                       # chest plate with soul rune
    C(-4, -18, -3.5, 8, 2, 7, "trim"),                         # gorget
])
part("head", "torso", (0, -18, 0), [
    C(-3.5, -7, -3.5, 7, 7, 7, "skull"),
    C(-4, -8.5, -4, 8, 2, 8, "crown"),                         # crown band
])
part("jaw", "head", (0, -1, -0.5), [C(-3, 0, -3.2, 6, 2, 5, "skull")])
part("crown_spikes", "head", (0, -8.5, 0), [
    C(-0.75, -4, -4.3, 1.5, 4, 1, "crown"), C(-3.8, -3, -4.1, 1, 3, 1, "crown"), C(2.8, -3, -4.1, 1, 3, 1, "crown"),
    C(-4.2, -2.5, -1, 1, 2.5, 1, "crown"), C(3.2, -2.5, -1, 1, 2.5, 1, "crown"),
    C(-3.5, -2.5, 3, 1, 2.5, 1, "crown"), C(2.5, -2.5, 3, 1, 2.5, 1, "crown"), C(-0.5, -3, 3.2, 1, 3, 1, "crown"),
    C(-0.6, -2.2, -4.6, 1.2, 1.2, 0.6, "gem"),
])
# theme ornaments (one set shown per theme)
for s, side in ((-1, "l"), (1, "r")):
    part(f"horn1_{side}", "head", (s * 3.5, -6, -0.5), [C(-1, -1, -1, 2, 2, 3, "bone")], (0.2, 0, s * 0.6))
    part(f"horn2_{side}", f"horn1_{side}", (0, -1, -0.5), [C(-0.75, -3, -0.75, 1.5, 3, 1.5, "bone")], (-0.6, 0, s * 0.5))
    part(f"horn3_{side}", f"horn2_{side}", (0, -3, 0), [C(-0.5, -2.5, -0.5, 1, 2.5, 1, "bone")], (-0.7, 0, 0))
    part(f"antler_{side}", "head", (s * 3, -7, 0), [C(-0.5, -5, -0.5, 1, 5, 1, "bone"), C(s * 0.5 - 0.5 + s * 0.5, -4, -0.5, 1 + 1, 1, 1, "bone"),
                                                    C(-0.5 + s * 1.5, -7, -0.5, 1, 3, 1, "bone"), C(-0.5, -6, -2, 1, 1, 2, "bone")], (0, 0, s * 0.35))
part("halo", "head", (0, -6, 4.5), [C(-0.5, -7, 0, 1, 3, 1, "glowshard"), C(-6, -4.5, 0, 3, 1, 1, "glowshard"), C(3, -4.5, 0, 3, 1, 1, "glowshard"),
                                     C(-5, -1, 0, 1, 2, 1, "glowshard"), C(4, -1, 0, 1, 2, 1, "glowshard"),
                                     C(-4.5, -6.5, 0, 1.5, 1.5, 1, "glowshard"), C(3, -6.5, 0, 1.5, 1.5, 1, "glowshard")])
part("crest", "head", (0, -8.5, 0), [C(-0.5, -5, -3, 1, 5, 7, "trim"), C(-0.5, -6, 0, 1, 1, 4, "trim")])
part("icecrown", "head", (0, -8.5, 0), [C(-0.75, -6, -4, 1.5, 6, 1.5, "glowshard"), C(-3.5, -4, -3.6, 1.2, 4, 1.2, "glowshard"),
                                         C(2.3, -4, -3.6, 1.2, 4, 1.2, "glowshard"), C(-4, -3, 0, 1, 3, 1, "glowshard"), C(3, -3, 0, 1, 3, 1, "glowshard")])

for s, side in ((-1, "r"), (1, "l")):  # model -x is the entity's right
    part(f"pauldron_{side}", "torso", (s * 6.5, -15.5, 0), [
        C(-3.5, -2.5, -4.5, 7, 5, 9, "armor"), C(-3, -3.5, -4, 6, 1, 8, "trim"),
        C(-0.5 + s * 1, -7, -0.5, 1, 4, 1, "bone"), C(-0.5 + s * 1, -5.5, -2.5, 1, 2.5, 1, "bone"), C(-0.5 + s * 1, -5.5, 1.5, 1, 2.5, 1, "bone"),
    ], (0, 0, s * 0.18))
    part(f"arm_{side}", "torso", (s * 8, -14, 0), [C(-2, -1, -2, 4, 9, 4, "bone"), C(-2.5, -1.5, -2.5, 5, 4, 5, "armor")])
    part(f"fore_{side}", f"arm_{side}", (0, 8, 0), [C(-2.5, 0, -2.5, 5, 8, 5, "armor"), C(-3, 0, -3, 6, 2, 6, "trim")])
    if side == "r":
        part("hand_r", "fore_r", (0, 8, 0), [C(-2, 0, -2, 4, 3, 4, "armor")])
    else:
        part("hand_l", "fore_l", (0, 8, 0), [C(-1.5, 0, -1.5, 3, 2, 3, "bone"),
                                             C(-1.5, 2, -1.5, 0.8, 3, 0.8, "bone"), C(-0.4, 2, -1.5, 0.8, 3.5, 0.8, "bone"), C(0.7, 2, -1.5, 0.8, 3, 0.8, "bone"),
                                             C(-0.4, 2, 0.7, 0.8, 2.5, 0.8, "bone")])
        part("soul_orb", "hand_l", (0, 6.5, -0.5), [C(-1.5, -1.5, -1.5, 3, 3, 3, "soul")])
    part(f"thigh_{side}", "hips", (s * 2.8, 2, 0), [C(-2.5, 0, -2.5, 5, 8, 5, "armor")])
    part(f"shin_{side}", f"thigh_{side}", (0, 8, 0), [C(-2.5, 0, -2.5, 5, 6, 5, "armor"), C(-3, 4, -5, 6, 4, 7, "trim"),
                                                      C(-1, -1, -3.2, 2, 2, 1, "bone")])

# the cleaver, in the right hand: grip runs along z, blade points forward (-z), edge down (+y)
part("weapon", "hand_r", (0, 1.5, 0), [
    C(-0.75, -0.75, -2, 1.5, 1.5, 7, "grip"),
    C(-1, -1, 4.5, 2, 2, 2, "trim"),                          # pommel
    C(-1, -3, -4, 2, 7, 2, "trim"),                           # guard
    C(-0.75, -2.5, -30, 1.5, 6, 26, "blade"),                 # blade body
    C(-1, -3, -30, 2, 1.5, 26, "blade_dark"),                 # thick spine
    C(-0.6, 3, -29, 1.2, 1, 25, "edge"),                      # soul-lit edge
    C(-0.75, -1, -34, 1.5, 4, 4, "blade"),                    # hooked tip
    C(-0.75, 2.5, -32, 1.5, 1, 2, "edge"),
], (0.35, 0, 0))

# tattered cape: four strips that sway on their own
for i, x in enumerate((-5, -2.5, 0, 2.5)):
    part(f"cape{i}", "torso", (x + 1.25, -16.5, 4.2), [C(-1.25, 0, -0.5, 2.5, 22 - (i % 2) * 3 - (i == 0) * 2, 1, "cape")], (0.12, 0, 0))

ORNAMENTS = {
    "verdant": ["antler_l", "antler_r"],
    "dunescar": ["crest"],
    "rimefrost": ["icecrown"],
    "cinderdeep": ["horn1_l", "horn1_r"],
    "gloamspire": ["halo"],
}

# ----------------------------------------------------------------------------- UV packing
def pack():
    u, v, row_h = 0, 0, 0
    for p in PARTS:
        for c in p["cubes"]:
            w, h, d = (max(1, math.ceil(c[3])), max(1, math.ceil(c[4])), max(1, math.ceil(c[5])))
            bw, bh = 2 * d + 2 * w, d + h
            if u + bw > TW:
                u, v, row_h = 0, v + row_h, 0
            c.append((u, v, w, h, d))
            u += bw
            row_h = max(row_h, bh)
    assert v + row_h <= TH, f"texture too small: {v + row_h}"


# ----------------------------------------------------------------------------- palettes
THEMES = {
    "verdant":    {"armor": (66, 84, 58), "trim": (170, 140, 74), "cloth": (52, 70, 44), "cape": (40, 54, 34), "moss": (92, 140, 60), "rune": (110, 255, 140)},
    "dunescar":   {"armor": (150, 116, 70), "trim": (224, 186, 92), "cloth": (130, 60, 40), "cape": (110, 46, 34), "moss": (196, 160, 100), "rune": (255, 210, 110)},
    "rimefrost":  {"armor": (108, 136, 162), "trim": (210, 226, 240), "cloth": (60, 76, 110), "cape": (44, 56, 92), "moss": (200, 232, 250), "rune": (140, 230, 255)},
    "cinderdeep": {"armor": (44, 34, 34), "trim": (120, 64, 40), "cloth": (60, 24, 22), "cape": (46, 18, 18), "moss": (255, 110, 40), "rune": (255, 120, 50)},
    "gloamspire": {"armor": (58, 44, 80), "trim": (150, 120, 190), "cloth": (44, 30, 66), "cape": (34, 22, 54), "moss": (190, 130, 255), "rune": (200, 130, 255)},
}
SOUL = (90, 255, 150)
BONE = (214, 204, 176)


def clamp(x):
    return max(0, min(255, int(round(x))))


def mul(c, k):
    return tuple(clamp(v * k) for v in c)


def paint(theme):
    pal = THEMES[theme]
    img = Image.new("RGBA", (TW, TH), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TW, TH), (0, 0, 0, 0))
    rnd = random.Random(theme)

    def face(x0, y0, w, h, mat, kind):
        """kind: front/back/side/top/bottom"""
        for y in range(h):
            for x in range(w):
                fx, fy = x / max(1, w - 1), y / max(1, h - 1)
                g = None
                a = 255
                if mat in ("armor", "plate"):
                    c = pal["armor"]
                    k = 1.12 - 0.3 * fy + rnd.uniform(-0.05, 0.05)
                    if x == 0 or y == 0: k += 0.18                      # bevel light
                    if x == w - 1 or y == h - 1: k -= 0.22
                    if rnd.random() < 0.05: k -= 0.25                   # dents and pits
                    c = mul(c, k)
                    if theme in ("verdant",) and y >= h - 2 and rnd.random() < 0.55: c = mul(pal["moss"], rnd.uniform(0.8, 1.1))
                    if theme == "rimefrost" and y <= 1 and rnd.random() < 0.6: c = mul(pal["moss"], rnd.uniform(0.9, 1.05))
                    if theme == "cinderdeep" and rnd.random() < 0.06:
                        c = pal["moss"]; g = pal["moss"]                # ember cracks
                    if mat == "plate" and kind == "front":
                        # the soul rune: a crowned eye
                        cx, cy = (w - 1) / 2, (h - 1) / 2
                        dx, dy = abs(x - cx), abs(y - cy)
                        if (abs(dx * 0.6 + dy - 1.6) < 0.45) or (dx < 0.6 and dy < 0.6) or (y == 0 and x % 2 == 1):
                            c = pal["rune"]; g = pal["rune"]
                elif mat == "trim" or mat == "crown":
                    c = pal["trim"] if mat == "trim" else (232, 190, 80)
                    k = 1.15 - 0.35 * fy + (0.15 if (x + y) % 3 == 0 else 0) + rnd.uniform(-0.04, 0.04)
                    c = mul(c, k)
                elif mat in ("bone", "skull"):
                    c = mul(BONE, 1.08 - 0.28 * fy + rnd.uniform(-0.06, 0.04))
                    if rnd.random() < 0.06: c = mul(c, 0.7)             # cracks
                    if mat == "skull" and kind == "front":
                        # sockets with soul-fire and a nasal cavity
                        if w >= 6 and h >= 6:
                            for ex in (1, w - 3):
                                if ex <= x <= ex + 1 and 2 <= y <= 3:
                                    c = SOUL if (x + y) % 2 == 0 else mul(SOUL, 0.8); g = c
                            if x in (w // 2 - 1, w // 2) and y == 4: c = (30, 26, 24)
                        else:  # jaw: teeth
                            if y == 0 and x % 2 == 0: c = (240, 234, 214)
                            elif y == 0: c = (40, 34, 30)
                elif mat == "cloth":
                    c = mul(pal["cloth"], 1.05 - 0.25 * fy + (0.1 if x % 3 == 0 else 0) + rnd.uniform(-0.05, 0.05))
                    if y == h - 1 and x % 2 == 0: a = 0
                elif mat == "cape":
                    c = mul(pal["cape"], 1.0 - 0.3 * fy + (0.12 if x % 2 == 0 else -0.04) + rnd.uniform(-0.06, 0.06))
                    # ragged, torn bottom and holes
                    if y > h - 4 and rnd.random() < (y - (h - 4)) * 0.3: a = 0
                    if rnd.random() < 0.025 and 3 < y < h - 4: a = 0
                    if fy > 0.85 and theme == "cinderdeep" and a and rnd.random() < 0.3: c = pal["moss"]; g = c
                elif mat == "grip":
                    c = mul((60, 40, 30), 1.0 + (0.2 if (x + y) % 3 == 0 else -0.05))
                elif mat in ("blade", "blade_dark"):
                    base = (150, 156, 166) if mat == "blade" else (84, 88, 98)
                    if theme == "cinderdeep": base = mul(base, 0.6)
                    k = 1.1 - 0.15 * fx + rnd.uniform(-0.05, 0.05)
                    if rnd.random() < 0.04: k -= 0.3                    # notches
                    c = mul(base, k)
                    if mat == "blade" and kind == "side" and rnd.random() < 0.02: c = pal["rune"]; g = c
                elif mat == "edge":
                    c = mul(SOUL, 0.9 + 0.2 * math.sin(x * 0.7)); g = c
                elif mat == "soul":
                    d = math.hypot(fx - 0.5, fy - 0.5)
                    c = mul(SOUL, 1.25 - d); g = c
                elif mat == "glowshard":
                    c = mul(pal["rune"], 1.1 - 0.3 * fy); g = c
                elif mat == "gem":
                    c = mul(pal["rune"], 1.2); g = c
                else:
                    c = (255, 0, 255)
                img.putpixel((x0 + x, y0 + y), c + (a,))
                if g is not None and a:
                    glow.putpixel((x0 + x, y0 + y), g + (255,))

    for p in PARTS:
        for c in p["cubes"]:
            u, v, w, h, d = c[8]
            mat = c[6]
            face(u + d, v, w, d, mat, "top")
            face(u + d + w, v, w, d, mat, "bottom")
            face(u, v + d, d, h, mat, "side")
            face(u + d, v + d, w, h, mat, "front")
            face(u + d + w, v + d, d, h, mat, "side")
            face(u + 2 * d + w, v + d, w, h, mat, "back")
    os.makedirs(TEXDIR, exist_ok=True)
    img.save(f"{TEXDIR}/kaos_{theme}.png")
    glow.save(f"{TEXDIR}/kaos_{theme}_glow.png")
    return img, glow


def java():
    lines = []
    for p in PARTS:
        cubes = ""
        for c in p["cubes"]:
            u, v = c[8][0], c[8][1]
            inf = f", new CubeDeformation({c[7]}F)" if c[7] else ""
            cubes += f".texOffs({u}, {v}).addBox({c[0]}F, {c[1]}F, {c[2]}F, {c[3]}F, {c[4]}F, {c[5]}F{inf})"
        parent = "root" if p["parent"] is None else f"p.get(\"{p['parent']}\")"
        px, py, pz = p["pivot"]
        rx, ry, rz = p["rot"]
        lines.append(f"        p.put(\"{p['name']}\", {parent}.addOrReplaceChild(\"{p['name']}\", CubeListBuilder.create(){cubes}, "
                     f"PartPose.offsetAndRotation({px}F, {py}F, {pz}F, {rx}F, {ry}F, {rz}F)));")
    orn = ", ".join(f"\"{k}\", new String[]{{{', '.join(chr(34) + x + chr(34) for x in v)}}}" for k, v in ORNAMENTS.items())
    all_orn = sorted({x for v in ORNAMENTS.values() for x in v})
    src = f"""package com.messickmedia.spirelink.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.HashMap;
import java.util.Map;

/** GENERATED by gen/kaos.py: the rig of Kaos, the Undead Ruler. Do not edit by hand. */
public final class KaosParts {{
    private KaosParts() {{}}

    public static final int TEX_W = {TW}, TEX_H = {TH};
    public static final String[] NAMES = {{{', '.join(chr(34) + p['name'] + chr(34) for p in PARTS)}}};
    public static final String[] ORNAMENTS = {{{', '.join(chr(34) + x + chr(34) for x in all_orn)}}};
    public static final Map<String, String[]> THEME_ORNAMENTS = Map.of({orn});

    public static LayerDefinition create() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> p = new HashMap<>();
{chr(10).join(lines)}
        return LayerDefinition.create(mesh, TEX_W, TEX_H);
    }}
}}
"""
    with open(JAVA, "w") as f:
        f.write(src)


def main():
    pack()
    java()
    for t in THEMES:
        paint(t)
    preview = {"tw": TW, "th": TH, "parts": PARTS, "ornaments": ORNAMENTS}
    os.makedirs(os.path.join(ROOT, "preview/tex"), exist_ok=True)
    for t in THEMES:
        Image.open(f"{TEXDIR}/kaos_{t}.png").save(os.path.join(ROOT, f"preview/tex/kaos_{t}.png"))
        Image.open(f"{TEXDIR}/kaos_{t}_glow.png").save(os.path.join(ROOT, f"preview/tex/kaos_{t}_glow.png"))
    with open(os.path.join(ROOT, "preview/kaos.js"), "w") as f:
        f.write("window.KAOS = " + json.dumps(preview) + ";\n")
    print("parts", len(PARTS), "cubes", sum(len(p["cubes"]) for p in PARTS))


if __name__ == "__main__":
    main()
