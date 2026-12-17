// Kaos rig + animation for the preview. kaosPose() mirrors KaosModel.setupAnim() in the mod line for line.
import * as THREE from 'three';

export const MOVE = { IDLE: 0, CLEAVE: 1, SLAM: 2, CHARGE: 3, ROAR: 4, FRENZY: 5, STAGGER: 6 };
export const LEN = [0, 32, 38, 28, 32, 40, 24];

export function buildKaos(data, theme, texUrl, glowUrl) {
  const loader = new THREE.TextureLoader();
  const map = loader.load(texUrl || `tex/kaos_${theme}.png`), glow = loader.load(glowUrl || `tex/kaos_${theme}_glow.png`);
  for (const t of [map, glow]) { t.magFilter = t.minFilter = THREE.NearestFilter; t.colorSpace = THREE.SRGBColorSpace; t.flipY = false; }
  const mat = new THREE.MeshStandardMaterial({ map, emissiveMap: glow, emissive: 0xffffff, emissiveIntensity: 2.2, roughness: 0.6, metalness: 0.25, alphaTest: 0.5, side: THREE.DoubleSide });
  const TW = data.tw, TH = data.th;
  const parts = {};
  const model = new THREE.Group();
  for (const p of data.parts) {
    const g = new THREE.Group();
    g.position.set(...p.pivot);
    g.rotation.order = 'ZYX';
    g.rotation.set(p.rot[0], p.rot[1], p.rot[2]);
    g.userData.base = { pos: g.position.clone(), rot: g.rotation.clone() };
    for (const c of p.cubes) {
      const [x, y, z, w, h, d] = c; const [u, v, iw, ih, id] = c[8];
      const geo = new THREE.BoxGeometry(w, h, d);
      const uv = geo.attributes.uv;
      const rect = (i, ru, rv, rw, rh, side) => {
        const u0 = ru / TW, u1 = (ru + rw) / TW, v0 = rv / TH, v1 = (rv + rh) / TH, b = i * 4;
        if (side) { uv.setXY(b, u0, v1); uv.setXY(b + 1, u1, v1); uv.setXY(b + 2, u0, v0); uv.setXY(b + 3, u1, v0); }
        else { uv.setXY(b, u0, v0); uv.setXY(b + 1, u1, v0); uv.setXY(b + 2, u0, v1); uv.setXY(b + 3, u1, v1); }
      };
      rect(0, u + id + iw, v + id, id, ih, true);   // +x
      rect(1, u, v + id, id, ih, true);             // -x
      rect(2, u + id + iw, v, iw, id, false);       // +y (visual bottom)
      rect(3, u + id, v, iw, id, false);            // -y (visual top)
      rect(4, u + 2 * id + iw, v + id, iw, ih, true); // +z back
      rect(5, u + id, v + id, iw, ih, true);        // -z front
      const m = new THREE.Mesh(geo, mat);
      m.position.set(x + w / 2, y + h / 2, z + d / 2);
      m.castShadow = true;
      g.add(m);
    }
    parts[p.name] = g;
    (p.parent ? parts[p.parent] : model).add(g);
  }
  const shown = new Set(data.ornaments[theme] || []);
  for (const list of Object.values(data.ornaments)) for (const n of list) if (!shown.has(n)) parts[n].visible = false;
  // vanilla mob transform: flip x/y, feet on the ground, face +z
  const holder = new THREE.Group();
  model.scale.set(-1 / 16, -1 / 16, 1 / 16);
  model.position.y = 1.5;
  const spin = new THREE.Group();
  spin.add(model);
  spin.rotation.y = Math.PI;
  holder.add(spin);
  holder.scale.setScalar(1.6);
  holder.userData = { parts, spin, mat };
  return holder;
}

const clamp01 = x => Math.max(0, Math.min(1, x));
const ease = x => { x = clamp01(x); return x * x * (3 - 2 * x); };
const seg = (t, a, b) => clamp01((t - a) / (b - a));

// s: {t, move, mt, walk, walkAmt, enraged}
export function kaosPose(k, s) {
  const P = k.userData.parts;
  for (const g of Object.values(P)) { g.position.copy(g.userData.base.pos); g.rotation.copy(g.userData.base.rot); }
  const t = s.t, mt = s.mt;
  const breath = Math.sin(t * 0.07);
  P.torso.rotation.x += 0.04 * breath; P.head.rotation.x -= 0.03 * breath;
  P.jaw.rotation.x = 0.05 + 0.04 * Math.sin(t * 0.11) + (s.enraged ? 0.12 * Math.abs(Math.sin(t * 0.9)) : 0);
  P.arm_r.rotation.x += -0.2; P.arm_r.rotation.z += 0.12; P.fore_r.rotation.x += -0.5;
  P.arm_l.rotation.x += 0.05 * breath - 0.1; P.arm_l.rotation.z += -0.18; P.fore_l.rotation.x += -0.45;
  P.soul_orb.rotation.y = t * 0.08; P.soul_orb.rotation.x = t * 0.05;
  for (let i = 0; i < 4; i++) P['cape' + i].rotation.x = 0.12 + 0.06 * Math.sin(t * 0.09 + i * 0.9) + s.walkAmt * 0.35;
  // walk
  const sw = Math.sin(s.walk * 0.6662) * s.walkAmt;
  P.thigh_r.rotation.x += sw * 0.7; P.thigh_l.rotation.x -= sw * 0.7;
  P.shin_r.rotation.x += Math.max(0, -sw) * 0.7; P.shin_l.rotation.x += Math.max(0, sw) * 0.7;
  P.hips.position.y += Math.abs(Math.cos(s.walk * 0.6662)) * s.walkAmt * 1.0;
  P.arm_l.rotation.x -= sw * 0.4; P.torso.rotation.y += sw * 0.08;
  let spin = 0;
  switch (s.move) {
    case 1: { // CLEAVE
      const raise = ease(seg(mt, 0, 18)) * (1 - ease(seg(mt, 18, 22)));
      const strike = ease(seg(mt, 18, 22)) * (1 - ease(seg(mt, 22, 32)));
      P.arm_r.rotation.x += -2.7 * raise + 1.0 * strike; P.arm_r.rotation.z += 0.35 * raise;
      P.fore_r.rotation.x += 0.4 * raise - 0.2 * strike;
      P.torso.rotation.y += 0.45 * raise - 0.4 * strike; P.torso.rotation.x += -0.15 * raise + 0.35 * strike;
      P.head.rotation.x += -0.1 * raise + 0.15 * strike; P.jaw.rotation.x += 0.45 * strike;
      P.weapon.rotation.x += 0.5 * raise;
      P.arm_l.rotation.z += -0.5 * raise; P.arm_l.rotation.x += 0.3 * strike;
      P.thigh_r.rotation.x += 0.35 * strike; P.thigh_l.rotation.x += -0.4 * strike;
      break;
    }
    case 2: { // SLAM
      const up = ease(seg(mt, 0, 22)) * (1 - ease(seg(mt, 22, 25)));
      const down = ease(seg(mt, 22, 25)) * (1 - ease(seg(mt, 25, 38)));
      for (const a of ['arm_r', 'arm_l']) { P[a].rotation.x += -3.0 * up + 0.75 * down; P['fore_' + a.slice(4)].rotation.x += -0.25 * up; }
      P.arm_r.rotation.z += -0.25 * up; P.arm_l.rotation.z += 0.4 * up;
      P.hips.position.y += -1.5 * up + 3.5 * down;
      P.thigh_r.rotation.x += -0.9 * down; P.thigh_l.rotation.x += -0.9 * down; P.shin_r.rotation.x += 1.3 * down; P.shin_l.rotation.x += 1.3 * down;
      P.torso.rotation.x += -0.25 * up + 0.55 * down; P.head.rotation.x += -0.45 * up + 0.1 * down; P.jaw.rotation.x += 0.55 * down;
      P.weapon.rotation.x += 0.6 * up - 0.2 * down;
      break;
    }
    case 3: { // CHARGE
      const crouch = ease(seg(mt, 0, 14)) * (1 - ease(seg(mt, 24, 28)));
      const dash = mt > 14 && mt < 26 ? 1 : 0;
      P.torso.rotation.x += 0.55 * crouch; P.hips.position.y += 1.5 * crouch; P.head.rotation.x += -0.45 * crouch;
      P.arm_r.rotation.x += 0.35 * crouch; P.arm_r.rotation.z += 0.95 * crouch; P.weapon.rotation.x += -0.35 * crouch;
      P.arm_l.rotation.x += -0.6 * crouch;
      const run = Math.sin(mt * 1.3) * dash;
      P.thigh_r.rotation.x += -0.3 * crouch + run * 0.95; P.thigh_l.rotation.x += -0.3 * crouch - run * 0.95;
      P.shin_r.rotation.x += 0.5 * crouch + Math.max(0, -run) * 0.9; P.shin_l.rotation.x += 0.5 * crouch + Math.max(0, run) * 0.9;
      for (let i = 0; i < 4; i++) P['cape' + i].rotation.x += 0.7 * dash;
      break;
    }
    case 4: { // ROAR
      const r = ease(seg(mt, 0, 8)) * (1 - ease(seg(mt, 26, 32)));
      P.head.rotation.x += -0.75 * r; P.jaw.rotation.x += 0.8 * r; P.torso.rotation.x += -0.3 * r;
      P.arm_r.rotation.z += 1.1 * r; P.arm_l.rotation.z += -1.2 * r; P.arm_r.rotation.x += -0.3 * r; P.arm_l.rotation.x += -0.5 * r;
      P.fore_l.rotation.x += -0.6 * r;
      P.torso.rotation.z += Math.sin(mt * 2.2) * 0.04 * r;
      for (let i = 0; i < 4; i++) P['cape' + i].rotation.x += 0.4 * r * (0.6 + 0.4 * Math.sin(mt * 1.7 + i));
      break;
    }
    case 5: { // FRENZY
      const io = ease(seg(mt, 0, 6)) * (1 - ease(seg(mt, 34, 40)));
      spin = ease(seg(mt, 4, 34)) * Math.PI * 6;
      P.arm_r.rotation.x += -1.45 * io; P.arm_r.rotation.z += 0.35 * io; P.fore_r.rotation.x += 0.45 * io;
      P.arm_l.rotation.z += -1.25 * io; P.hips.position.y += 1.2 * io; P.torso.rotation.x += 0.15 * io;
      P.weapon.rotation.x += -0.35 * io;
      for (let i = 0; i < 4; i++) P['cape' + i].rotation.x += 0.9 * io;
      break;
    }
    case 6: { // STAGGER
      const kk = Math.sin(seg(mt, 0, 24) * Math.PI);
      P.torso.rotation.x += -0.45 * kk; P.head.rotation.x += 0.5 * kk; P.arm_r.rotation.x += 0.4 * kk; P.arm_l.rotation.x += 0.4 * kk;
      P.hips.position.y += 2 * kk; P.thigh_r.rotation.x += -0.5 * kk; P.shin_r.rotation.x += 0.8 * kk;
      break;
    }
  }
  k.userData.spin.rotation.y = Math.PI + spin;
  k.userData.mat.emissiveIntensity = s.enraged ? 2.6 + Math.sin(t * 0.5) * 0.8 : 2.2;
}
