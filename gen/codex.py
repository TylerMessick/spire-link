"""Builds preview/codex.html: one self-contained page (three.js from jsDelivr) with live 3D views of the weapons,
Kaos and Rhazul, plus the floors, systems and controls. Data and textures are inlined."""
import base64, json, os, re
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = os.path.join(ROOT, "preview")
def uri(path): return "data:image/png;base64," + base64.b64encode(open(path, "rb").read()).decode()
tex = {"atlas": uri(f"{P}/atlas.png"), "atlas_glow": uri(f"{P}/atlas_glow.png"), "rhazul": uri(f"{P}/tex/rhazul.png"), "rhazul_glow": uri(f"{P}/tex/rhazul_glow.png")}
for t in ("verdant", "dunescar", "gloamspire", "rimefrost", "cinderdeep"):
    tex[f"kaos_{t}"] = uri(f"{P}/tex/kaos_{t}.png"); tex[f"kaos_{t}_glow"] = uri(f"{P}/tex/kaos_{t}_glow.png")
def strip_imports(js): return re.sub(r"^import .*?;\n", "", js, flags=re.M).replace("export function", "function").replace("export const", "const")
geo = strip_imports(open(f"{P}/lib/geo.js").read())
kaos = strip_imports(open(f"{P}/lib/kaos.js").read()).replace("loader.load(texUrl || `tex/kaos_${theme}.png`)", "loader.load(texUrl || TEX[`kaos_${theme}`])").replace("loader.load(glowUrl || `tex/kaos_${theme}_glow.png`)", "loader.load(glowUrl || TEX[`kaos_${theme}_glow`])")
rh = strip_imports(open(f"{P}/lib/rhazul.js").read()).replace("'tex/rhazul.png', 'tex/rhazul_glow.png'", "TEX.rhazul, TEX.rhazul_glow")
rh = "\n".join(l for l in rh.split("\n") if not l.startswith("const clamp01"))
data = "".join(open(f"{P}/{f}").read() for f in ("weapons.js", "kaos.js", "rhazul.js"))
html = open(f"{P}/codex_template.html").read()
html = html.replace("/*DATA*/", data + "\nwindow.TEX=" + json.dumps(tex) + ";").replace("/*LIBS*/", geo + "\n" + kaos + "\n" + rh)
open(f"{P}/codex.html", "w").write(html)
print("codex", len(html) // 1024, "KB")
