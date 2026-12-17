"""Paints the Spire villager textures (128x64, box-UV layout matching client/FolkModel)."""
from PIL import Image
import random, os
OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/spirelink/textures/entity/folk')

def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)

def faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}

def fill(px, rect, col, rnd, noise=0.07, k=1.0):
    x0, y0, w, h = rect
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = shade(col, k * (1 + (rnd.random() - 0.5) * noise))

def box(px, rnd, u, v, w, h, d, col, side=0.86, top=1.08, noise=0.07):
    f = faces(u, v, w, h, d)
    fill(px, f['top'], col, rnd, noise, top); fill(px, f['bottom'], col, rnd, noise, 0.7)
    fill(px, f['front'], col, rnd, noise, 1.0); fill(px, f['back'], col, rnd, noise, 0.92)
    fill(px, f['right'], col, rnd, noise, side); fill(px, f['left'], col, rnd, noise, side)
    return f

def paint(name, cloak, trim, tunic, skin, hair, eyes, pants=(58, 50, 44), boots=(44, 34, 28), pack=(120, 86, 52), hooded=True, seed=1):
    rnd = random.Random(seed)
    im = Image.new('RGBA', (128, 64), (0, 0, 0, 0)); px = im.load()
    # head
    f = box(px, rnd, 0, 0, 8, 8, 8, skin, noise=0.04)
    fx, fy, _, _ = f['front']
    for x in range(8): px[fx + x, fy] = shade(hair, 1); px[fx + x, fy + 1] = shade(hair, 0.95)
    px[fx, fy + 2] = shade(hair, 0.9); px[fx + 7, fy + 2] = shade(hair, 0.9)
    for ex in (2, 5):
        px[fx + ex, fy + 4] = (245, 245, 240, 255); px[fx + ex + (1 if ex == 2 else -1) * 0, fy + 4] = (245, 245, 240, 255)
    px[fx + 2, fy + 4] = (240, 240, 236, 255); px[fx + 3, fy + 4] = shade(eyes, 1)
    px[fx + 5, fy + 4] = (240, 240, 236, 255); px[fx + 4, fy + 4] = shade(eyes, 1)
    for x in range(2, 6): px[fx + x, fy + 3] = shade(hair, 0.75)
    px[fx + 3, fy + 6] = shade(skin, 0.72); px[fx + 4, fy + 6] = shade(skin, 0.72)
    for k in ('top', 'back', 'right', 'left'): fill(px, f[k], hair, rnd, 0.1, 0.95 if k != 'top' else 1.05)
    # hood (9x9x9): open front, trimmed edge
    f = box(px, rnd, 32, 0, 9, 9, 9, cloak, noise=0.08)
    hx, hy, hw, hh = f['front']
    for y in range(hh):
        for x in range(hw):
            edge = x == 0 or x == hw - 1 or y == 0
            if not hooded: px[hx + x, hy + y] = (0, 0, 0, 0)
            elif edge: px[hx + x, hy + y] = shade(trim, 1.0 if y == 0 else 0.9)
            else: px[hx + x, hy + y] = (0, 0, 0, 0)
    if not hooded:
        for k in ('top', 'back', 'right', 'left', 'bottom'):
            x0, y0, w, h = f[k]
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w): px[x, y] = (0, 0, 0, 0)
    # bottom of the hood is open
    x0, y0, w, h = f['bottom']
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w): px[x, y] = (0, 0, 0, 0)
    box(px, rnd, 72, 0, 4, 3, 4, cloak if hooded else (0, 0, 0), noise=0.08)
    if not hooded:
        for y in range(0, 7):
            for x in range(72, 88): px[x, y] = (0, 0, 0, 0)
    # body: tunic, belt, cloak sides and back
    f = box(px, rnd, 0, 18, 8, 12, 5, tunic)
    bx, by, _, _ = f['front']
    for x in range(8): px[bx + x, by + 7] = shade((70, 48, 30), 1); px[bx + x, by + 8] = shade((60, 40, 26), 1)
    px[bx + 3, by + 7] = shade(trim, 1.2); px[bx + 4, by + 7] = shade(trim, 1.2)
    for y in range(0, 7): px[bx + 3 + (y % 2), by + y] = shade(tunic, 0.8)
    for x in range(8): px[bx + x, by] = shade(trim, 0.95)
    for k in ('back', 'right', 'left'): fill(px, f[k], cloak, rnd, 0.08, 0.95)
    # skirt panel
    f = box(px, rnd, 26, 18, 9, 9, 6, cloak, noise=0.08)
    sx, sy, sw, sh = f['front']
    for x in range(sw): px[sx + x, sy + sh - 1] = shade(trim, 1.0)
    for y in range(sh): px[sx + 4, sy + y] = shade(tunic, 0.85)
    for k in ('back', 'left', 'right'):
        x0, y0, w, h = f[k]
        for x in range(w): px[x0 + x, y0 + h - 1] = shade(trim, 0.95)
    # arms: sleeves with trim cuff, hands
    for u in (0, 16):
        f = box(px, rnd, u, 36, 4, 12, 4, cloak, noise=0.08)
        for k in ('front', 'back', 'right', 'left'):
            x0, y0, w, h = f[k]
            for x in range(w):
                px[x0 + x, y0 + 8] = shade(trim, 1)
                for y in range(9, 12): px[x0 + x, y0 + y] = shade(skin, 0.95 if k != 'back' else 0.85)
        fill(px, f['bottom'], skin, rnd, 0.04, 0.85)
    # legs
    for u in (32, 48):
        f = box(px, rnd, u, 36, 4, 12, 4, pants)
        for k in ('front', 'back', 'right', 'left'):
            x0, y0, w, h = f[k]
            for x in range(w):
                for y in range(8, 12): px[x0 + x, y0 + y] = shade(boots, 1.0 if y > 8 else 1.15)
        fill(px, f['bottom'], boots, rnd, 0.05, 0.8)
    # pack
    f = box(px, rnd, 64, 36, 6, 7, 3, pack, noise=0.1)
    x0, y0, w, h = f['back']
    for x in range(w): px[x0 + x, y0 + 2] = shade(pack, 0.7)
    px[x0 + 2, y0 + 3] = shade(trim, 1.2); px[x0 + 3, y0 + 3] = shade(trim, 1.2)
    im.save(os.path.join(OUT, name + '.png'))

SKIN = [(236, 196, 160), (198, 150, 110), (150, 104, 72), (110, 74, 52), (226, 180, 140), (176, 128, 92)]
HAIR = [(70, 46, 30), (30, 24, 20), (190, 150, 90), (120, 60, 30), (210, 210, 200), (52, 36, 26)]
CLOAKS = [((92, 120, 80), (220, 190, 110), (200, 178, 140)),   # moss
          ((150, 70, 60), (230, 200, 130), (210, 190, 160)),   # brick red
          ((70, 90, 140), (200, 210, 230), (180, 186, 200)),   # slate blue
          ((128, 104, 70), (90, 60, 40), (220, 205, 170)),     # sand
          ((96, 70, 120), (210, 180, 230), (190, 176, 196)),   # plum
          ((60, 62, 66), (170, 170, 176), (150, 140, 128))]    # charcoal
for i in range(6):
    c, t, tu = CLOAKS[i]
    paint('folk_%d' % i, c, t, tu, SKIN[i], HAIR[(i * 2) % 6], (60, 110, 160) if i % 2 else (90, 70, 40), hooded=i not in (2, 5), seed=10 + i)
paint('merchant', (34, 70, 92), (240, 200, 90), (230, 220, 196), SKIN[1], HAIR[1], (70, 140, 120), pack=(150, 100, 50), seed=99)
paint('guard', (70, 76, 86), (120, 200, 255), (160, 166, 176), SKIN[3], HAIR[0], (60, 60, 60), pants=(70, 74, 80), boots=(40, 42, 46), hooded=False, seed=7)
print('folk textures ok')
