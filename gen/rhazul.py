"""Rhazul, the Ashen Behemoth: a four-legged molten-rock beast. Builds RhazulParts.java, its texture and glow layer, and
preview data. Vanilla model space: pixels, y down, feet at y=24, the head looks toward -z."""
import json, math, os, random
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, "src/main/java/com/messickmedia/spirelink/client/RhazulParts.java")
TEXDIR = os.path.join(ROOT, "src/main/resources/assets/spirelink/textures/entity")
TW, TH = 256, 256
PARTS = []


def part(name, parent, pivot, cubes, rot=(0, 0, 0)):
    PARTS.append({"name": name, "parent": parent, "pivot": list(pivot), "rot": list(rot), "cubes": cubes})


def C(x, y, z, w, h, d, mat):
    return [x, y, z, w, h, d, mat, 0.0]


part("body", None, (0, 8, 0), [
    C(-9, -9, -13, 18, 13, 26, "rock"),
    C(-7, 4, -11, 14, 2, 22, "rock_dark"),                     # belly
    C(-7.5, -12, -9, 15, 3, 14, "plate"),                      # shoulder hump
    C(-6, -11, 5, 12, 2, 7, "plate"),                          # hip plates
    C(-4, -4, -13.6, 8, 7, 1, "core"),                         # molten heart in the chest
])
for i, (z, h) in enumerate(((-7, 6), (-3, 8), (1, 7), (5, 5), (9, 4))):
    part(f"spike{i}", "body", (0, -12 if z < 5 else -11, z), [C(-1.25, -h, -1.25, 2.5, h, 2.5, "spike")], (-0.25, 0, 0))
for s, side in ((-1, "r"), (1, "l")):
    part(f"sspike_{side}", "body", (s * 7.5, -10, -4), [C(-1, -4, -1, 2, 4, 2, "spike")], (0, 0, s * 0.7))
part("neck", "body", (0, -3, -13), [C(-5.5, -5, -6, 11, 9, 7, "rock")], (0.15, 0, 0))
part("head", "neck", (0, -1, -6), [
    C(-6, -5, -10, 12, 9, 10, "rock"),
    C(-4.5, -2, -15, 9, 6, 5, "rock"),                         # snout
    C(-6.5, -6, -10.5, 13, 2, 4, "plate"),                     # brow ridge
    C(-4.5, -3.2, -10.4, 9, 2, 0.5, "eyes"),
    C(-3, -0.5, -15.4, 2, 1.5, 0.5, "core"), C(1, -0.5, -15.4, 2, 1.5, 0.5, "core"),   # nostrils
])
part("jaw", "head", (0, 4, -4), [C(-5, 0, -11, 10, 3, 11, "rock_dark"), C(-4.5, -1, -11, 9, 1, 1, "teeth")])
for s, side in ((-1, "r"), (1, "l")):
    part(f"horn1_{side}", "head", (s * 6, -4, -5), [C(-1.75 + s * 1.75, -1.75, -1.75, 3.5, 3.5, 3.5, "horn")], (0.3, 0, s * -0.5))
    part(f"horn2_{side}", f"horn1_{side}", (s * 3.5, 0, 0), [C(-1.5 + s * 1.5, -1.5, -1.5, 3, 3, 3, "horn")], (0.6, s * 0.3, s * -0.6))
    part(f"horn3_{side}", f"horn2_{side}", (s * 3, 0, 0), [C(-1.2 + s * 1.2, -1.2, -1.2, 2.4, 2.4, 2.4, "horn")], (0.7, 0, s * -0.7))
    part(f"horn4_{side}", f"horn3_{side}", (s * 2.4, 0, 0), [C(-1 + s * 1, -0.9, -0.9, 2, 1.8, 1.8, "horn_tip")], (0.8, 0, s * -0.6))
for s, side in ((-1, "r"), (1, "l")):
    for end, z, bigger in (("f", -8.5, 0), ("b", 8.5, 1)):
        part(f"leg{end}_{side}", None, (s * 6.5, 8, z), [C(-3 - bigger * 0.5, -1, -3.5 - bigger * 0.5, 6 + bigger, 9, 7 + bigger, "rock")])
        part(f"low{end}_{side}", f"leg{end}_{side}", (0, 8, 0), [C(-2.5, 0, -3, 5, 6, 6, "rock_dark"),
                                                                 C(-3.5, 5, -4.5, 7, 3, 8, "rock"),
                                                                 C(-3, 6.5, -5.5, 1.2, 1.5, 1.5, "horn"), C(-0.6, 6.5, -5.5, 1.2, 1.5, 1.5, "horn"), C(1.8, 6.5, -5.5, 1.2, 1.5, 1.5, "horn")])
part("tail1", "body", (0, -4, 13), [C(-3.5, -3, 0, 7, 6, 8, "rock")], (-0.2, 0, 0))
part("tail2", "tail1", (0, 0, 8), [C(-2.5, -2.2, 0, 5, 4.5, 7, "rock")], (0.15, 0, 0))
part("tail3", "tail2", (0, 0, 7), [C(-3.5, -3.5, 0, 7, 7, 6, "plate"), C(-1, -6, 1.5, 2, 3, 2, "spike"), C(-5.5, -1, 1.5, 2, 2, 2, "spike"), C(3.5, -1, 1.5, 2, 2, 2, "spike")], (0.15, 0, 0))


def pack():
    u = v = row_h = 0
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


def clamp(x):
    return max(0, min(255, int(round(x))))


def mul(c, k):
    return tuple(clamp(v * k) for v in c)


MAGMA = (255, 120, 40)
HOT = (255, 214, 120)


def paint():
    img = Image.new("RGBA", (TW, TH), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TW, TH), (0, 0, 0, 0))
    rnd = random.Random(20)

    cracks = {}

    def crack_lines(x0, y0, w, h):
        if w < 5 or h < 5:
            return
        for _ in range(1 + (w * h) // 120):
            x, y = x0 + rnd.randrange(w), y0
            length = rnd.randint(h // 2, h)
            for i in range(length):
                cracks[(x, y)] = MAGMA if i % 4 else HOT
                y += 1
                if rnd.random() < 0.45: x += rnd.choice((-1, 1))
                if not (x0 <= x < x0 + w) or y >= y0 + h:
                    break

    def face(x0, y0, w, h, mat, kind):
        if mat in ("rock", "rock_dark") and kind in ("front", "side", "back"):
            crack_lines(x0, y0, w, h)
        for y in range(h):
            for x in range(w):
                fx, fy = x / max(1, w - 1), y / max(1, h - 1)
                g = None
                if mat in ("rock", "rock_dark", "plate"):
                    base = (104, 92, 86) if mat == "rock" else (70, 60, 58) if mat == "rock_dark" else (128, 116, 108)
                    k = 1.12 - 0.32 * fy + rnd.uniform(-0.06, 0.06)
                    if ((x // 3) + (y // 3)) % 2 == 0: k += 0.06            # chunky stone facets
                    if x == 0 or y == 0: k += 0.12
                    if x == w - 1 or y == h - 1: k -= 0.15
                    c = mul(base, k)
                    if kind == "top" and rnd.random() < 0.12: c = mul((150, 146, 140), rnd.uniform(0.85, 1.05))  # ash
                    if mat != "plate" and (x0 + x, y0 + y) in cracks: c = cracks[(x0 + x, y0 + y)]; g = c
                elif mat == "spike":
                    c = mul((50, 44, 44), 1.1 - 0.2 * fy)
                    if fy < 0.35: c = mul(MAGMA, 1.2 - fy); g = c
                elif mat in ("horn", "horn_tip"):
                    c = mul((180, 164, 136), 1.1 - 0.25 * fx + (0.12 if (x + y) % 3 == 0 else 0))
                    if mat == "horn_tip": c = mul((40, 34, 34), 1.0);
                elif mat == "core":
                    d = math.hypot(fx - 0.5, fy - 0.5)
                    c = mul(HOT, 1.2 - d * 0.8) if d < 0.35 else MAGMA; g = c
                elif mat == "eyes":
                    c = HOT if (x in (1, 2, w - 3, w - 2)) else (30, 20, 18)
                    if x in (1, 2, w - 3, w - 2): g = c
                elif mat == "teeth":
                    c = (230, 220, 196) if x % 2 == 0 else (60, 30, 20)
                else:
                    c = (255, 0, 255)
                img.putpixel((x0 + x, y0 + y), c + (255,))
                if g:
                    glow.putpixel((x0 + x, y0 + y), g + (255,))

    for p in PARTS:
        for c in p["cubes"]:
            u, v, w, h, d = c[8]
            m = c[6]
            face(u + d, v, w, d, m, "top"); face(u + d + w, v, w, d, m, "bottom")
            face(u, v + d, d, h, m, "side"); face(u + d, v + d, w, h, m, "front")
            face(u + d + w, v + d, d, h, m, "side"); face(u + 2 * d + w, v + d, w, h, m, "back")
    os.makedirs(TEXDIR, exist_ok=True)
    img.save(f"{TEXDIR}/rhazul.png")
    glow.save(f"{TEXDIR}/rhazul_glow.png")
    os.makedirs(os.path.join(ROOT, "preview/tex"), exist_ok=True)
    img.save(os.path.join(ROOT, "preview/tex/rhazul.png"))
    glow.save(os.path.join(ROOT, "preview/tex/rhazul_glow.png"))


def java():
    lines = []
    for p in PARTS:
        cubes = "".join(f".texOffs({c[8][0]}, {c[8][1]}).addBox({c[0]}F, {c[1]}F, {c[2]}F, {c[3]}F, {c[4]}F, {c[5]}F)" for c in p["cubes"])
        parent = "root" if p["parent"] is None else f"p.get(\"{p['parent']}\")"
        px, py, pz = p["pivot"]
        rx, ry, rz = p["rot"]
        lines.append(f"        p.put(\"{p['name']}\", {parent}.addOrReplaceChild(\"{p['name']}\", CubeListBuilder.create(){cubes}, "
                     f"PartPose.offsetAndRotation({px}F, {py}F, {pz}F, {rx}F, {ry}F, {rz}F)));")
    names = ", ".join(chr(34) + p["name"] + chr(34) for p in PARTS)
    src = f"""package com.messickmedia.spirelink.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.HashMap;
import java.util.Map;

/** GENERATED by gen/rhazul.py: the rig of Rhazul, the Ashen Behemoth. Do not edit by hand. */
public final class RhazulParts {{
    private RhazulParts() {{}}

    public static final String[] NAMES = {{{names}}};

    public static LayerDefinition create() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> p = new HashMap<>();
{chr(10).join(lines)}
        return LayerDefinition.create(mesh, {TW}, {TH});
    }}
}}
"""
    with open(JAVA, "w") as f:
        f.write(src)


if __name__ == "__main__":
    pack()
    java()
    paint()
    with open(os.path.join(ROOT, "preview/rhazul.js"), "w") as f:
        f.write("window.RHAZUL = " + json.dumps({"tw": TW, "th": TH, "parts": PARTS}) + ";\n")
    print("parts", len(PARTS), "cubes", sum(len(p["cubes"]) for p in PARTS))
