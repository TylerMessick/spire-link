// Builds three.js objects from GeckoLib (Bedrock 1.12) geometry, converting coordinates exactly as GeckoLib does:
// cube x is mirrored, pivots mirror x, bone rotations negate x and y and are applied Z, then Y, then X.
import * as THREE from 'three';

export function geoMaterial(atlasUrl, glowUrl) {
  const loader = new THREE.TextureLoader();
  const map = loader.load(atlasUrl), glow = loader.load(glowUrl);
  for (const t of [map, glow]) { t.magFilter = THREE.NearestFilter; t.minFilter = THREE.NearestFilter; t.colorSpace = THREE.SRGBColorSpace; t.flipY = false; }
  return new THREE.MeshStandardMaterial({ map, emissiveMap: glow, emissive: 0xffffff, emissiveIntensity: 1.6, roughness: 0.45, metalness: 0.35, transparent: true, alphaTest: 0.1 });
}

function faceUV(geom, faceIndex, rect, tw, th) {
  const uv = geom.attributes.uv;
  const [u, v] = rect.uv, [w, h] = rect.uv_size;
  const u0 = u / tw, u1 = (u + w) / tw, v0 = v / th, v1 = (v + h) / th;
  const base = faceIndex * 4;
  // BoxGeometry vertex order per face: top-left, top-right, bottom-left, bottom-right
  uv.setXY(base, u0, v0); uv.setXY(base + 1, u1, v0); uv.setXY(base + 2, u0, v1); uv.setXY(base + 3, u1, v1);
}

export function buildGeo(geo, material) {
  const g = geo['minecraft:geometry'][0];
  const tw = g.description.texture_width, th = g.description.texture_height;
  const root = new THREE.Group();
  const groups = {}, pivots = {};
  for (const b of g.bones) {
    const grp = new THREE.Group();
    grp.name = b.name;
    const p = b.pivot || [0, 0, 0];
    const jp = new THREE.Vector3(-p[0], p[1], p[2]);
    pivots[b.name] = jp;
    const parentPivot = b.parent ? pivots[b.parent] : new THREE.Vector3();
    grp.position.copy(jp).sub(parentPivot).multiplyScalar(1 / 16);
    const r = b.rotation || [0, 0, 0];
    grp.rotation.order = 'ZYX';
    grp.rotation.set(THREE.MathUtils.degToRad(-r[0]), THREE.MathUtils.degToRad(-r[1]), THREE.MathUtils.degToRad(r[2]));
    grp.userData.baseRot = grp.rotation.clone();
    for (const c of (b.cubes || [])) {
      const [sx, sy, sz] = c.size;
      const box = new THREE.BoxGeometry(Math.max(sx, 0.01) / 16, Math.max(sy, 0.01) / 16, Math.max(sz, 0.01) / 16);
      const order = ['west', 'east', 'up', 'down', 'south', 'north'];
      order.forEach((f, i) => { if (c.uv[f]) faceUV(box, i, c.uv[f], tw, th); });
      const mesh = new THREE.Mesh(box, material);
      const ox = -(c.origin[0] + sx), oy = c.origin[1], oz = c.origin[2];
      mesh.position.set((ox + sx / 2) / 16, (oy + sy / 2) / 16, (oz + sz / 2) / 16).sub(jp.clone().multiplyScalar(1 / 16));
      mesh.castShadow = true;
      grp.add(mesh);
    }
    groups[b.name] = grp;
    (b.parent ? groups[b.parent] : root).add(grp);
  }
  root.userData.bones = groups;
  return root;
}

// Plays a Bedrock idle animation (linear keyframes, scale/rotation) on the built bones.
export function animate(root, anim, t) {
  if (!anim) return;
  const len = anim.animation_length || 1, time = t % len;
  for (const [name, ch] of Object.entries(anim.bones)) {
    const bone = root.userData.bones[name];
    if (!bone) continue;
    for (const [kind, keys] of Object.entries(ch)) {
      const ts = Object.keys(keys).map(Number).sort((a, b) => a - b);
      let a = ts[0], b = ts[ts.length - 1];
      for (let i = 0; i < ts.length - 1; i++) if (time >= ts[i] && time <= ts[i + 1]) { a = ts[i]; b = ts[i + 1]; }
      const ka = keys[a.toFixed(1)] ?? keys[String(a)], kb = keys[b.toFixed(1)] ?? keys[String(b)];
      const f = b === a ? 0 : (time - a) / (b - a);
      const v = ka.map((x, i) => x + (kb[i] - x) * f);
      if (kind === 'scale') bone.scale.set(v[0], v[1], v[2]);
    }
  }
}
