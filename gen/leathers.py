"""Starter leathers: a plain brown leather jerkin, trousers, boots and cap (armour layers + item icons)."""
from PIL import Image
import random, os
R = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/spirelink/textures')
rnd = random.Random(4)
LEATHER = (128, 84, 50); DARK = (86, 54, 32); LIGHT = (160, 112, 70); STITCH = (205, 170, 120); CLOTH = (96, 88, 74); BUCKLE = (190, 176, 140)

def sh(c, k): return tuple(max(0, min(255, int(v * k))) for v in c) + (255,)
def faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}
def fill(px, r, c, rows=None, k=1.0, n=0.1):
    x0, y0, w, h = r
    for y in range(h):
        if rows and y not in rows: continue
        for x in range(w): px[x0 + x, y0 + y] = sh(c, k * (1 + (rnd.random() - 0.5) * n))
def sides(f): return [f[k] for k in ('front', 'back', 'right', 'left')]

l1 = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); p = l1.load()
# cap: top of head plus a band
f = faces(0, 0, 8, 8, 8)
fill(p, f['top'], LEATHER, k=1.05)
for r in sides(f): fill(p, r, LEATHER, rows=range(0, 3))
for r in sides(f):
    x0, y0, w, h = r
    for x in range(w): p[x0 + x, y0 + 2] = sh(DARK, 1)
# jerkin on the body
f = faces(16, 16, 8, 12, 4)
for r in sides(f): fill(p, r, LEATHER, rows=range(0, 11))
fill(p, f['top'], LEATHER, k=1.1)
x0, y0, w, h = f['front']
for y in range(0, 10): p[x0 + 3, y0 + y] = sh(DARK, 1); p[x0 + 4, y0 + y] = sh(STITCH, 0.9) if y % 2 == 0 else sh(LEATHER, 0.9)
for x in range(w): p[x0 + x, y0 + 8] = sh(DARK, 0.9); p[x0 + x, y0 + 9] = sh(DARK, 0.8)
p[x0 + 3, y0 + 8] = sh(BUCKLE, 1); p[x0 + 4, y0 + 8] = sh(BUCKLE, 1); p[x0 + 3, y0 + 9] = sh(BUCKLE, 0.8); p[x0 + 4, y0 + 9] = sh(BUCKLE, 0.8)
for x in range(w): p[x0 + x, y0] = sh(LIGHT, 1)
for y in (2, 5): p[x0 + 1, y0 + y] = sh(STITCH, 0.9); p[x0 + 6, y0 + y] = sh(STITCH, 0.9)
x0, y0, w, h = f['back']
for x in range(w): p[x0 + x, y0 + 8] = sh(DARK, 0.9); p[x0 + x, y0 + 9] = sh(DARK, 0.8)
# shoulders and sleeves to the elbow
f = faces(40, 16, 4, 12, 4)
fill(p, f['top'], LIGHT)
for r in sides(f): fill(p, r, LEATHER, rows=range(0, 6))
for r in sides(f):
    x0, y0, w, h = r
    for x in range(w): p[x0 + x, y0 + 5] = sh(DARK, 1); p[x0 + x, y0] = sh(LIGHT, 1)
# boots
f = faces(0, 16, 4, 12, 4)
for r in sides(f): fill(p, r, DARK, rows=range(7, 12), k=1.05)
fill(p, f['bottom'], (50, 34, 22))
for r in sides(f):
    x0, y0, w, h = r
    for x in range(w): p[x0 + x, y0 + 7] = sh(LIGHT, 0.9)
l1.save(os.path.join(R, 'models/armor/linkweave_layer_1.png'))

l2 = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); p = l2.load()
f = faces(0, 16, 4, 12, 4)
for r in sides(f): fill(p, r, CLOTH, rows=range(0, 10), n=0.08)
for r in sides(f):
    x0, y0, w, h = r
    for y in range(1, 7): p[x0 + (1 if r == f['front'] else 0), y0 + y] = sh(CLOTH, 0.82)
    for x in range(w): p[x0 + x, y0 + 9] = sh(CLOTH, 0.75)
f = faces(16, 16, 8, 12, 4)
for r in sides(f): fill(p, r, CLOTH, rows=range(8, 12), n=0.08)
for r in sides(f):
    x0, y0, w, h = r
    for x in range(w): p[x0 + x, y0 + 8] = sh(DARK, 0.85)
l2.save(os.path.join(R, 'models/armor/linkweave_layer_2.png'))

def icon(name, rows):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); q = im.load()
    pal = {'L': LEATHER, 'D': DARK, 'H': LIGHT, 'S': STITCH, 'B': BUCKLE, 'C': CLOTH, 'K': (40, 26, 16)}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal: q[x, y] = sh(pal[ch], 1 + (rnd.random() - 0.5) * 0.08)
    im.save(os.path.join(R, 'item', name + '.png'))

icon('linkweave_coat', [
 "................", "...KKK....KKK...", "..KHHLK..KLHHK..", ".KHLLLLKKLLLLHK.", ".KLLLLLDSLLLLLK.", ".KLLKLLDLLLKLLK.",
 ".KKKKLLDSLLKKKK.", "....KLLDLLLK....", "....KLLDSLLK....", "....KDDBBDDK....", "....KLLDLLLK....",
 "....KLLDSLLK....", "....KLLDLLLK....", "....KKKKKKKK....", "................", "................"])
icon('linkweave_greaves', [
 "................", "................", "....KKKKKKKK....", "....KDDBDDDK....", "....KCCCCCCK....", "....KCCKKCCK....",
 "....KCCKKCCK....", "....KCCK.KCCK...", "...KCCK..KCCK...", "...KCCK..KCCK...", "...KCCK..KCCK...",
 "...KCCK..KCCK...", "...KKKK..KKKK...", "................", "................", "................"])
icon('linkweave_boots', [
 "................", "................", "................", "................", "...KKK....KKK...", "...KDK....KDK...",
 "...KDK....KDK...", "...KHK....KHK...", "...KDK....KDK...", "...KDK....KDK...", "..KDDK...KDDK...",
 ".KDDDK..KDDDK...", ".KKKKK..KKKKK...", "................", "................", "................"])
icon('linkweave_circlet', [
 "................", "................", "................", "................", ".....KKKKKK.....", "....KLLHHLLK....",
 "...KLLLLLLLLK...", "...KLLLLLLLLK...", "...KDDDDDDDDK...", "..KDDKKKKKKDDK..", "..KKK......KKK..",
 "................", "................", "................", "................", "................"])
print('leathers ok')
