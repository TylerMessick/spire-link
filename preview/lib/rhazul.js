// Rhazul rig + animation for the preview; mirrors RhazulModel.setupAnim.
import * as THREE from 'three';
import { buildKaos } from './kaos.js';
const clamp01 = x => Math.max(0, Math.min(1, x)), ease = x => { x = clamp01(x); return x * x * (3 - 2 * x); }, seg = (t, a, b) => clamp01((t - a) / (b - a));
export function buildRhazul(data) {
  const d = { ...data, ornaments: { rhazul: [] } };
  const k = buildKaos(d, 'rhazul', 'tex/rhazul.png', 'tex/rhazul_glow.png');
  k.scale.setScalar(1.5);
  return k;
}
export function rhazulPose(k, s) {
  const P = k.userData.parts;
  for (const g of Object.values(P)) { g.position.copy(g.userData.base.pos); g.rotation.copy(g.userData.base.rot); }
  const t = s.t, mt = s.mt, br = Math.sin(t * 0.06);
  P.body.position.y += 0.4 * br; P.neck.rotation.x += 0.03 * br;
  P.head.rotation.y += 0.08 * Math.sin(t * 0.03); P.jaw.rotation.x = 0.06 + 0.04 * Math.sin(t * 0.1);
  P.tail1.rotation.y += 0.15 * Math.sin(t * 0.05); P.tail2.rotation.y += 0.2 * Math.sin(t * 0.05 - 0.6); P.tail3.rotation.y += 0.25 * Math.sin(t * 0.05 - 1.2);
  switch (s.move) {
    case 1: { const rear = ease(seg(mt, 0, 18)) * (1 - ease(seg(mt, 18, 21))), slam = ease(seg(mt, 18, 21)) * (1 - ease(seg(mt, 21, 36)));
      P.body.rotation.x += -0.5 * rear + 0.12 * slam; P.body.position.y += -3 * rear + 1.5 * slam;
      for (const n of ['legf_l', 'legf_r']) { P[n].position.y += -6 * rear; P[n].position.z += 2 * rear; P[n].rotation.x += -1.1 * rear + 0.3 * slam; }
      P.lowf_l.rotation.x += 0.9 * rear; P.lowf_r.rotation.x += 0.9 * rear; P.legb_l.rotation.x += 0.45 * rear; P.legb_r.rotation.x += 0.45 * rear;
      P.neck.rotation.x += -0.35 * rear + 0.3 * slam; P.jaw.rotation.x += 0.5 * slam; break; }
    case 2: { const lower = ease(seg(mt, 0, 14)) * (1 - ease(seg(mt, 30, 34))), g = mt > 14 && mt < 30 ? Math.sin(mt * 1.1) : 0;
      P.legf_l.rotation.x += 0.9 * g; P.legf_r.rotation.x += 0.9 * g; P.legb_l.rotation.x -= 0.9 * g; P.legb_r.rotation.x -= 0.9 * g;
      P.neck.rotation.x += 0.45 * lower; P.head.rotation.x += 0.2 * lower; P.body.rotation.x += 0.08 * lower; P.body.position.y += Math.abs(g) * 1.2; break; }
    case 3: { const rise = ease(seg(mt, 0, 10)) * (1 - ease(seg(mt, 10, 14))), fire = ease(seg(mt, 10, 14)) * (1 - ease(seg(mt, 38, 44)));
      P.neck.rotation.x += -0.4 * rise + 0.25 * fire; P.jaw.rotation.x += 0.75 * fire; P.body.rotation.x += -0.1 * rise;
      const sw = -0.6 + 1.2 * seg(mt, 14, 38); P.head.rotation.y += sw * fire; P.neck.rotation.y += sw * 0.5 * fire; break; }
    case 4: { const wind = ease(seg(mt, 0, 10)) * (1 - ease(seg(mt, 10, 14))), whip = ease(seg(mt, 10, 14)) * (1 - ease(seg(mt, 14, 26)));
      P.body.rotation.y += 0.5 * wind - 0.7 * whip; P.tail1.rotation.y += -0.8 * wind + 1.2 * whip; P.tail2.rotation.y += -0.5 * wind + 0.9 * whip; P.tail3.rotation.y += -0.4 * wind + 0.8 * whip; break; }
    case 5: { const r = ease(seg(mt, 0, 8)) * (1 - ease(seg(mt, 32, 40)));
      P.neck.rotation.x -= 0.6 * r; P.head.rotation.x -= 0.3 * r; P.jaw.rotation.x += 0.85 * r; P.body.rotation.x -= 0.15 * r; P.tail1.rotation.x -= 0.4 * r; break; }
  }
}
