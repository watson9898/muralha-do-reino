// Muralha do Reino — bonecos: herói, inimigos humanoides, lobo, morcego, golem e dragão.
'use strict';

const UNIT_SCALE = 1.3, CHUNK = 1.32;
let lowDetail = false, liteNow = false;

function mkLook(h, skin, body, legs, o = {}) {
  return Object.assign({
    h, skin, body, legs, trim: null, hold: 'NADA', weaponColor: C(0xFFCFD8DC), weaponTrim: C(0xFF6D4C33), effect: 'NENHUM',
    helm: 'NENHUM', helmColor: C(0xFFB0BEC5), helmTrim: C(0xFFE53935), cape: null, capeLong: false, capeTrim: null,
    ears: false, tusks: false, horns: false, crown: false, hood: false, skeleton: false, eyes: C(0xFF212121), glowEyes: false,
    wide: 1, armorPlates: false, chain: false, wings: null, hair: C(0xFF4E342E), boots: C(0xFF3E2723), headK: 1,
  }, o);
}
function mkPose(o = {}) {
  return Object.assign({ walk: 0, moving: false, faceLeft: false, swing: 0, prog: 0, hurt: false, time: 0, alpha: 1, spin: 0, frozen: false }, o);
}

const lerpF = (a, b, t) => a + (b - a) * cl01(t);
const ease = t => (t < 0.35 ? t / 0.35 * 0.15 : 0.15 + (t - 0.35) / 0.65 * 0.85);
function armAngle(p) {
  if (p.swing === 0) return -0.55 + Math.sin(p.time * 2.2) * 0.05;
  const t = p.prog;
  if (p.swing === 1) return lerpF(2.0, -1.0, ease(t));
  if (p.swing === 2) return lerpF(-0.9, 1.1, ease(t));
  return lerpF(2.6, -1.3, ease(t));
}
const mid = (a, b) => O((a.x + b.x) / 2, (a.y + b.y) / 2);
function smoothPath(pts) {
  const p = new Path2D(), n = pts.length;
  const s = mid(pts[n - 1], pts[0]); p.moveTo(s.x, s.y);
  for (let i = 0; i < n; i++) { const q = pts[i], m = mid(q, pts[(i + 1) % n]); p.quadraticCurveTo(q.x, q.y, m.x, m.y); }
  p.closePath();
  return p;
}
function taper(a, b, wa, wb) {
  const dx = b.x - a.x, dy = b.y - a.y, l = Math.max(0.001, Math.hypot(dx, dy)), nx = -dy / l, ny = dx / l;
  return polyPath([O(a.x + nx * wa / 2, a.y + ny * wa / 2), O(b.x + nx * wb / 2, b.y + ny * wb / 2), O(b.x - nx * wb / 2, b.y - ny * wb / 2), O(a.x - nx * wa / 2, a.y - ny * wa / 2)]);
}
function limb(a, b, wa0, wb0, c, ol, ow) {
  const wa = wa0 * CHUNK, wb = wb0 * CHUNK;
  dPath(taper(a, b, wa + ow * 2, wb + ow * 2), ol);
  dCircle(ol, wa / 2 + ow, a); dCircle(ol, wb / 2 + ow, b);
  dPath(taper(a, b, wa, wb), c);
  dCircle(c, wa / 2, a); dCircle(c, wb / 2, b);
  if (liteNow) return;
  const dx = b.x - a.x, dy = b.y - a.y, l = Math.max(0.001, Math.hypot(dx, dy));
  let nx = -dy / l, ny = dx / l;
  if (nx + ny > 0) { nx = -nx; ny = -ny; }
  const m = Math.min(wa, wb);
  dLine(shadeOf(c), O(a.x - nx * m * 0.27, a.y - ny * m * 0.27), O(b.x - nx * m * 0.27, b.y - ny * m * 0.27), m * 0.42, 'round');
  dLine(A(WHITE, 0.22 * c[3]), O(a.x + nx * m * 0.2, a.y + ny * m * 0.2), O(b.x + nx * m * 0.2, b.y + ny * m * 0.2), m * 0.34, 'round');
  dLine(A(WHITE, 0.55 * c[3]), O(a.x + nx * m * 0.3, a.y + ny * m * 0.3), O(b.x + nx * m * 0.3, b.y + ny * m * 0.3), m * 0.09, 'round');
}
function bend(s, e, l1, l2, dir) {
  const dx = e.x - s.x, dy = e.y - s.y;
  const d = clamp(Math.hypot(dx, dy), 0.001, l1 + l2 - 0.001);
  const a = (l1 * l1 - l2 * l2 + d * d) / (2 * d);
  const hg = Math.sqrt(Math.max(0, l1 * l1 - a * a));
  const ux = dx / d, uy = dy / d, px = s.x + ux * a, py = s.y + uy * a;
  const c1 = O(px - uy * hg, py + ux * hg), c2 = O(px + uy * hg, py - ux * hg);
  const score = c => c.y - dir * c.x * 0.35;
  return score(c1) >= score(c2) ? c1 : c2;
}
const twoHanded = w => w === 'ESPADA_LONGA' || w === 'MARTELO' || w === 'LANCA';
const backGrip = w => (w === 'LANCA' ? 0.2 : w === 'MARTELO' ? 0.07 : 0.075);
const weaponLen = w => ({ ADAGA: 0.28, CLAVA: 0.5, CLAVA_ESPINHOS: 0.5, MACHADO: 0.55, ESPADA: 0.55, ESPADA_LONGA: 0.75, LANCA: 1.0, MARTELO: 0.62, CAJADO: 0.9, NADA: 0 })[w];
const quad = (pts) => polyPath(pts);

function drawHumanoid(v, x, y, z0, lk, p) {
  const dir = p.faceLeft ? -1 : 1, h = lk.h * UNIT_SCALE, al = p.alpha, u = v.d(1, y), uh = u * h, W = lk.wide;
  const hurtMix = p.hurt ? 0.6 : 0;
  const tint = c => AM(hurtMix > 0 ? lerpC(c, WHITE, hurtMix) : p.frozen ? lerpC(c, C(0xFF81D4FA), 0.35) : c, al);
  const ol = tint(A(C(0xFF1A120D), 0.7));
  const ow = Math.max(1, uh * 0.012);
  const lite = lowDetail || uh < 55;
  liteNow = lite;

  const ph = p.walk * 7, thighL = 0.2, shinL = 0.19;
  const legAng = sgn => {
    if (!p.moving) { const t = sgn * 0.08; return [t, t - 0.1]; }
    const s = ph + (sgn > 0 ? 0 : Math.PI);
    const t = Math.sin(s) * 0.5, k = 0.12 + 0.8 * Math.max(0, Math.cos(s));
    return [t, t - k];
  };
  const legF = legAng(1), legB = legAng(-1);
  const ext = l => Math.cos(l[0]) * thighL + Math.cos(l[1]) * shinL;
  const hipZ = 0.05 + Math.max(ext(legF), ext(legB));
  const bob = hipZ - 0.535 + (p.moving ? 0 : Math.sin(p.time * 2.2) * 0.004);
  const pt = (dx, dz) => O(v.x(x + dx * h * dir, y), v.y(y, z0 + dz * h));
  const pb = (dx, dz) => pt(dx * W * 1.55, 0.535 + bob + (dz - 0.535) * 0.85);

  if (z0 < 0.05) dOval(A(BLACK, 0.3 * al), O(v.x(x, y) - uh * 0.32 * W, v.y(y) - uh * 0.07), uh * 0.64 * W, uh * 0.15);

  if (lk.wings) {
    const flap = Math.sin(p.time * 3) * 0.12;
    for (const sd of [-1, 1]) {
      const w = quad([pb(-0.05 * sd, 0.72), pb(-0.55 * sd, 1.15 + flap), pb(-0.68 * sd, 0.78), pb(-0.4 * sd, 0.56)]);
      dPath(w, tint(dark(lk.wings, 0.2)));
      dPathS(w, ol, ow);
    }
  }
  if (lk.cape) {
    const cc = lk.cape;
    const wave = Math.sin(p.time * 5 + p.walk * 6) * 0.05 + (p.moving ? 0.1 : 0);
    const len = lk.capeLong ? 0.66 : 0.42;
    const a = pb(-0.07, 0.79), b = pb(0.03, 0.8);
    const e1 = pt(-0.16 - wave, 0.79 - len + 0.04 + bob), e2 = pt(-0.3 - wave * 1.4, 0.79 - len + 0.1 + bob);
    const c = quad([a, b, e1, e2]);
    dPath(c, vgrad([tint(cc), tint(dark(cc, 0.35))], a.y, e1.y));
    dPathS(c, ol, ow);
    if (lk.capeTrim) dLine(tint(lk.capeTrim), e1, e2, uh * 0.03, 'round');
  }

  const boot = tint(lk.boots);
  const drawLeg = (l, back) => {
    const shade = back ? 0.28 : 0;
    const hip = pt((back ? -0.012 : 0.012) * W, hipZ);
    const knee = O(hip.x + dir * Math.sin(l[0]) * thighL * uh, hip.y + Math.cos(l[0]) * thighL * uh);
    const ank = O(knee.x + dir * Math.sin(l[1]) * shinL * uh, knee.y + Math.cos(l[1]) * shinL * uh);
    const legC = tint(dark(lk.legs, shade));
    limb(hip, knee, uh * 0.135 * W, uh * 0.095 * W, legC, ol, ow);
    limb(knee, ank, uh * 0.095 * W, uh * 0.07 * W, legC, ol, ow);
    const fa = Math.min(0, l[1]) * 0.7;
    const heel = O(ank.x - dir * uh * 0.03, ank.y + uh * 0.026);
    const toe = O(ank.x + dir * Math.cos(fa) * uh * 0.115, ank.y - Math.sin(fa) * uh * 0.115 + uh * 0.032);
    const bc = back ? dark(boot, 0.25) : boot;
    const shaft = O(knee.x + (ank.x - knee.x) * 0.45, knee.y + (ank.y - knee.y) * 0.45);
    if (!lk.skeleton) limb(shaft, ank, uh * 0.064 * W, uh * 0.058 * W, bc, ol, ow);
    limb(heel, toe, uh * 0.06 * W, uh * 0.042 * W, bc, ol, ow);
  };

  const l1 = uh * 0.14, l2 = uh * 0.13;
  const sleeve = tint(light(lk.body, 0.04));
  const forearmC = tint(lk.armorPlates || lk.chain ? dark(lk.body, 0.08) : lk.skeleton ? lk.skin : dark(lk.body, 0.04));
  const handC = tint(lk.armorPlates ? dark(lk.body, 0.2) : lk.skin);
  const ang = p.spin > 0 ? 0.12 + 0.22 * Math.sin(p.spin * 25) : armAngle(p);
  const sh = pb(0.012, 0.765);
  const hand = O(sh.x + dir * Math.cos(ang) * uh * 0.25, sh.y - Math.sin(ang) * uh * 0.25);
  const wdx = dir * Math.cos(ang), wdy = -Math.sin(ang);
  const bsh = pb(-0.02, 0.765);
  const grip = backGrip(lk.hold) * uh;
  const hand2 = O(hand.x - wdx * grip, hand.y - wdy * grip);
  const gripReach = Math.hypot(hand2.x - bsh.x, hand2.y - bsh.y);
  const useGrip = twoHanded(lk.hold) && p.spin <= 0 && gripReach < (l1 + l2) * 0.98;

  const drawBackArmFree = () => {
    const sw = p.moving ? Math.sin(ph) * 0.45 : 0.05 + Math.sin(p.time * 2.2) * 0.02;
    const el = O(bsh.x + dir * Math.sin(sw) * l1, bsh.y + Math.cos(sw) * l1);
    const fa = sw + 0.45;
    const hd = O(el.x + dir * Math.sin(fa) * l2, el.y + Math.cos(fa) * l2);
    limb(bsh, el, uh * 0.07 * W, uh * 0.056 * W, dark(sleeve, 0.3), ol, ow);
    limb(el, hd, uh * 0.054 * W, uh * 0.044 * W, dark(forearmC, 0.3), ol, ow);
    dCircle(ol, uh * 0.03 + ow, hd); dCircle(dark(handC, 0.25), uh * 0.03, hd);
  };

  drawLeg(legB, true);
  if (!useGrip) drawBackArmFree();
  drawLeg(legF, false);

  // tronco
  const torso = smoothPath([pb(-0.075, 0.79), pb(-0.098, 0.7), pb(-0.072, 0.6), pb(-0.088, 0.53), pb(-0.055, 0.48),
    pb(0.06, 0.48), pb(0.078, 0.56), pb(0.098, 0.665), pb(0.088, 0.75), pb(0.04, 0.805), pb(-0.02, 0.815)]);
  dPathS(torso, ol, ow * 2);
  dPath(torso, tint(lk.body));
  if (!lite) clip(torso, () => {
    dPath(quad([pb(-0.14, 0.61), pb(0.14, 0.57), pb(0.14, 0.43), pb(-0.14, 0.43)]), tint(shadeOf(lk.body)));
    dPath(quad([pb(-0.14, 0.84), pb(-0.065, 0.84), pb(-0.055, 0.43), pb(-0.14, 0.43)]), tint(shadeOf(lk.body)));
    dPath(quad([pb(0.035, 0.8), pb(0.12, 0.75), pb(0.12, 0.64), pb(0.07, 0.67)]), tint(light(lk.body, 0.3)));
  });
  if (lk.armorPlates) {
    dOval(A(WHITE, 0.3 * al), O(pb(0.055, 0.72).x - uh * 0.035, pb(0, 0.72).y - uh * 0.03), uh * 0.07, uh * 0.06);
    for (const z of [0.62, 0.67]) dLine(tint(dark(lk.body, 0.4)), pb(-0.075, z), pb(0.085, z + 0.005), uh * 0.008);
  }
  if (lk.chain) for (let i = 0; i <= 5; i++) for (let j = 0; j <= 4; j++) dCircle(tint(dark(lk.body, 0.35)), uh * 0.006, pb(-0.06 + i * 0.025 + (j % 2) * 0.012, 0.57 + j * 0.045));
  if (lk.skeleton) {
    for (let i = 0; i <= 3; i++) dLine(tint(C(0xFF5D5446)), pb(-0.055, 0.6 + i * 0.045), pb(0.07, 0.61 + i * 0.045), uh * 0.012, 'round');
    dLine(tint(C(0xFF5D5446)), pb(-0.06, 0.56), pb(-0.07, 0.78), uh * 0.016, 'round');
  }
  if (lk.trim) {
    dLine(tint(lk.trim), pb(0.035, 0.8), pb(-0.07, 0.785), uh * 0.022, 'round');
    dLine(tint(lk.trim), pb(0.09, 0.7), pb(0.07, 0.55), uh * 0.012, 'round');
  }
  const sk = p.moving ? Math.sin(ph) * 0.015 : 0;
  const skirt = smoothPath([pb(-0.09, 0.55), pb(0.08, 0.55), pb(0.09 + sk, 0.47), pb(0.1 + sk, 0.41), pb(-0.1 - sk, 0.41), pb(-0.1 - sk, 0.47)]);
  const skirtC = lk.skeleton ? C(0xFF5D4037) : dark(lk.body, 0.12);
  dPathS(skirt, ol, ow * 2);
  dPath(skirt, tint(skirtC));
  if (!lite) clip(skirt, () => dRect(tint(dark(skirtC, 0.3)), O(Math.min(pb(-0.2, 0).x, pb(0.2, 0).x), pb(0, 0.47).y), uh * 0.4 * W, uh * 0.1));
  limb(pb(-0.088, 0.535), pb(0.08, 0.535), uh * 0.038, uh * 0.038, tint(C(0xFF4E342E)), ol, ow * 0.6);
  const bk = pb(0.072, 0.535);
  dRect(tint(C(0xFFFFC107)), O(bk.x - uh * 0.016, bk.y - uh * 0.016), uh * 0.032, uh * 0.032);

  // pescoço e cabeça
  const hr = uh * 0.08 * lk.headK * 1.55;
  const neckW = uh * (0.05 + 0.025 * Math.max(0, W - 1));
  limb(pb(0, 0.79), pb(0.02, 0.845), neckW, neckW * 0.92, tint(lk.skeleton ? dark(lk.skin, 0.2) : dark(lk.skin, 0.15)), ol, ow);
  const head = pt(0.03, 0.535 + bob + (0.845 - 0.535) * 0.85 + 0.08 * lk.headK * 1.55 * 0.72);
  const hp = (fx, fz) => O(head.x + dir * fx * hr, head.y - fz * hr);
  const face = smoothPath([hp(-0.3, -0.8), hp(-0.85, -0.35), hp(-0.95, 0.2), hp(-0.7, 0.75), hp(-0.1, 1.0), hp(0.5, 0.86),
    hp(0.82, 0.45), hp(0.88, 0.12), hp(0.84, 0.0), hp(1.1, -0.24), hp(0.86, -0.36), hp(0.92, -0.52), hp(0.82, -0.66), hp(0.82, -0.84), hp(0.45, -0.98), hp(0.1, -0.85)]);
  dPathS(face, ol, ow * 2);
  dPath(face, tint(lk.skin));
  if (!lite) clip(face, () => {
    dPath(quad([hp(-1.3, -0.15), hp(0.3, -0.62), hp(1.3, -0.9), hp(1.3, -1.3), hp(-1.3, -1.3)]), tint(dark(lk.skin, 0.2)));
    dCircle(tint(light(lk.skin, 0.25)), hr * 0.35, hp(0.35, 0.55));
  });
  const bare = lk.helm === 'NENHUM' && !lk.hood;
  const human = !lk.skeleton && !lk.ears && !lk.horns && !lk.tusks;
  if (bare && human) {
    const hairPts = [[0.95, 0.3], [0.6, 0.62], [0.85, 1.0], [0.38, 0.98], [0.3, 1.42], [-0.05, 1.08], [-0.5, 1.36], [-0.62, 0.98], [-1.22, 0.98], [-0.96, 0.5],
      [-1.32, 0.08], [-0.92, -0.08], [-1.05, -0.6], [-0.56, -0.32], [-0.44, 0.1], [-0.18, 0.36], [0.12, 0.5], [0.36, 0.3], [0.52, 0.5]];
    const hair = quad(hairPts.map(([fx, fz]) => hp(fx, fz)));
    dPathS(hair, ol, ow * 2, 'butt', 'round');
    dPath(hair, tint(lk.hair));
    if (!lite) clip(hair, () => {
      dPath(quad([hp(-1.4, 0.2), hp(1.0, 0.2), hp(1.0, -0.8), hp(-1.4, -0.8)]), tint(dark(lk.hair, 0.3)));
      dArc(tint(light(lk.hair, 0.45)), 200, 110, false, O(head.x - hr * 0.75, head.y - hr * 1.05), hr * 1.5, hr * 1.2, hr * 0.16, 'round');
    });
  }
  if (lk.ears) {
    const e = quad([hp(0, 0.2), hp(-1.05, 0.8), hp(-0.2, -0.32)]);
    dPathS(e, ol, ow * 2); dPath(e, tint(dark(lk.skin, 0.1)));
    dLine(tint(dark(lk.skin, 0.35)), hp(-0.15, 0.05), hp(-0.7, 0.5), hr * 0.08, 'round');
  } else if (bare && !lk.skeleton && !lk.crown) {
    const ec = hp(-0.15, -0.05);
    dOval(ol, O(ec.x - hr * 0.17 - ow, ec.y - hr * 0.25 - ow), hr * 0.34 + ow * 2, hr * 0.5 + ow * 2);
    dOval(tint(dark(lk.skin, 0.08)), O(ec.x - hr * 0.17, ec.y - hr * 0.25), hr * 0.34, hr * 0.5);
    dCircle(tint(dark(lk.skin, 0.35)), hr * 0.07, ec);
  }
  if (lk.horns) [0.3, 0].forEach((s, i) => {
    const hn = new Path2D();
    const a = hp(-0.2 + s, 0.7); hn.moveTo(a.x, a.y);
    const c1 = hp(-0.75 + s, 1.5), t = hp(0.15 + s, 2.05); hn.quadraticCurveTo(c1.x, c1.y, t.x, t.y);
    const c2 = hp(-0.1 + s, 1.35), b = hp(0.3 + s, 0.82); hn.quadraticCurveTo(c2.x, c2.y, b.x, b.y); hn.closePath();
    dPathS(hn, ol, ow * 2);
    dPath(hn, tint(light(C(0xFF3E2723), i === 0 ? 0 : 0.12)));
  });
  const eye = hp(0.53, -0.03);
  const fierce = lk.tusks || lk.ears || lk.glowEyes || lk.horns;
  if (lk.skeleton) {
    dCircle(tint(C(0xFF1B1B1B)), hr * 0.22, eye);
    dLine(tint(C(0xFF5D5446)), hp(0.6, -0.62), hp(0.88, -0.62), hr * 0.06);
    for (let i = 0; i <= 2; i++) dLine(tint(C(0xFF5D5446)), hp(0.62 + i * 0.1, -0.52), hp(0.62 + i * 0.1, -0.72), hr * 0.04);
  } else {
    if (lk.glowEyes) dCircle(A(C(0xFFFF3D00), 0.4 * al), hr * 0.36, eye);
    const eh = fierce ? 0.2 : 0.32;
    dOval(tint(lk.glowEyes ? C(0xFFFFCCBC) : WHITE), O(eye.x - hr * 0.19, eye.y - hr * eh / 2), hr * 0.38, hr * eh);
    const iris = lk.glowEyes ? C(0xFFFF3D00) : lk.eyes;
    const ic = O(eye.x + dir * hr * 0.07, eye.y);
    dOval(tint(iris), O(ic.x - hr * 0.1, ic.y - hr * eh * 0.45), hr * 0.2, hr * eh * 0.9);
    dOval(tint(light(iris, 0.35)), O(ic.x - hr * 0.07, ic.y), hr * 0.14, hr * eh * 0.4);
    dCircle(tint(BLACK), hr * 0.045, ic);
    dCircle(A(WHITE, al), hr * 0.05, O(ic.x - dir * hr * 0.03, ic.y - hr * eh * 0.22));
    dLine(tint(C(0xFF1A120D)), O(eye.x - hr * 0.21, eye.y - hr * eh / 2), O(eye.x + hr * 0.21, eye.y - hr * eh / 2), hr * 0.08, 'round');
    dLine(tint(C(0xFF1A120D)), O(eye.x + dir * hr * 0.2, eye.y - hr * eh / 2), O(eye.x + dir * hr * 0.3, eye.y - hr * eh / 2 - hr * 0.06), hr * 0.06, 'round');
    const browC = tint(bare && human ? dark(lk.hair, 0.3) : dark(lk.skin, 0.5));
    if (fierce) dLine(browC, hp(0.32, 0.26), hp(0.8, 0.1), hr * 0.1, 'round');
    else dLine(browC, hp(0.36, 0.24), hp(0.76, 0.26), hr * 0.08, 'round');
    dLine(tint(dark(lk.skin, 0.45)), hp(0.68, -0.55), hp(0.88, -0.52), hr * 0.06, 'round');
  }
  if (lk.tusks) limb(hp(0.78, -0.62), hp(0.92, -0.22), hr * 0.16, hr * 0.05, tint(C(0xFFFFF8E1)), ol, ow * 0.6);
  drawHelm(head, hr, dir, lk, tint, p.time);

  if (useGrip) {
    const el = bend(bsh, hand2, l1, l2, dir);
    limb(bsh, el, uh * 0.07 * W, uh * 0.056 * W, dark(sleeve, 0.25), ol, ow);
    limb(el, hand2, uh * 0.054 * W, uh * 0.044 * W, dark(forearmC, 0.25), ol, ow);
  }
  // rastro do golpe
  if (p.swing > 0 && p.prog >= 0.3 && p.prog <= 0.95 && lk.hold !== 'NADA') {
    const reachPx = uh * (0.25 + weaponLen(lk.hold));
    const startA = armAngle(mkPose({ swing: p.swing, prog: 0.3 }));
    const trailCol = lk.effect === 'FOGO' ? C(0xFFFF7043) : lk.effect === 'GELO' ? C(0xFF81D4FA) : lk.effect === 'RAIO' ? C(0xFFFFF176) : WHITE;
    const path = new Path2D(), steps = 10;
    for (let i = 0; i <= steps; i++) {
      const a = lerpF(startA, ang, i / steps);
      const o = O(sh.x + dir * Math.cos(a) * reachPx, sh.y - Math.sin(a) * reachPx);
      i ? path.lineTo(o.x, o.y) : path.moveTo(o.x, o.y);
    }
    for (let i = steps; i >= 0; i--) {
      const a = lerpF(startA, ang, i / steps);
      path.lineTo(sh.x + dir * Math.cos(a) * reachPx * 0.72, sh.y - Math.sin(a) * reachPx * 0.72);
    }
    path.closePath();
    dPath(path, rgrad([A(trailCol, 0), A(trailCol, 0.32 * al)], sh, reachPx));
  }
  const el = bend(sh, hand, l1, l2, dir);
  limb(sh, el, uh * 0.088 * W, uh * 0.072 * W, sleeve, ol, ow);
  limb(el, hand, uh * 0.07 * W, uh * 0.06 * W, forearmC, ol, ow);
  if (!lk.skeleton && lk.trim)
    limb(O(el.x + (hand.x - el.x) * 0.45, el.y + (hand.y - el.y) * 0.45), O(el.x + (hand.x - el.x) * 0.85, el.y + (hand.y - el.y) * 0.85), uh * 0.06 * W, uh * 0.054 * W, tint(dark(lk.trim, 0.15)), ol, ow * 0.6);
  if (lk.armorPlates) {
    const pr = uh * 0.082 * W;
    dCircle(ol, pr + ow, sh);
    dCircle(rgrad([tint(light(lk.body, 0.45)), tint(lk.body), tint(dark(lk.body, 0.4))], O(sh.x - pr * 0.4, sh.y - pr * 0.4), pr * 1.4), pr, sh);
  }
  drawWeapon(hand, ang, dir, uh, lk, al, p.time);
  const fr = uh * 0.05;
  dCircle(ol, fr + ow, hand); dCircle(handC, fr, hand);
  dCircle(A(WHITE, 0.2 * al), fr * 0.45, O(hand.x - fr * 0.3, hand.y - fr * 0.3));
  if (useGrip) { dCircle(ol, fr + ow, hand2); dCircle(dark(handC, 0.15), fr, hand2); }
}

function drawHelm(head, hr, dir, lk, tint, time) {
  if (lk.crown) {
    const c = quad([O(head.x - hr * 0.8, head.y - hr * 0.55), O(head.x - hr * 0.8, head.y - hr * 1.3), O(head.x - hr * 0.4, head.y - hr * 0.95), O(head.x, head.y - hr * 1.45),
      O(head.x + hr * 0.4, head.y - hr * 0.95), O(head.x + hr * 0.8, head.y - hr * 1.3), O(head.x + hr * 0.8, head.y - hr * 0.55)]);
    dPath(c, vgrad([tint(C(0xFFFFE082)), tint(C(0xFFFFA000))], head.y - hr * 1.45, head.y - hr * 0.55));
    dCircle(tint(C(0xFFE53935)), hr * 0.14, O(head.x, head.y - hr * 0.8));
  } else if (lk.hood) {
    dArc(tint(dark(lk.body, 0.15)), 160, 220, true, O(head.x - hr * 1.15, head.y - hr * 1.2), hr * 2.3, hr * 2.2);
    dCircle(tint(dark(lk.skin, 0.4)), hr * 0.6, O(head.x + dir * hr * 0.25, head.y));
  }
  const hc = lk.helmColor;
  if (lk.helm === 'NENHUM') return;
  if (lk.helm === 'CAPUZ') {
    dArc(tint(hc), 150, 240, true, O(head.x - hr * 1.2, head.y - hr * 1.25), hr * 2.4, hr * 2.3);
    dCircle(tint(dark(C(0xFFFFCC99), 0.15)), hr * 0.62, O(head.x + dir * hr * 0.3, head.y));
    dCircle(tint(C(0xFF212121)), hr * 0.12, O(head.x + dir * hr * 0.5, head.y - hr * 0.1));
    return;
  }
  dArc(rgrad([tint(light(hc, 0.4)), tint(hc), tint(dark(hc, 0.35))], O(head.x - hr * 0.4, head.y - hr * 0.6), hr * 1.6), 180, 180, true, O(head.x - hr * 1.08, head.y - hr * 1.12), hr * 2.16, hr * 1.9);
  dLine(tint(dark(hc, 0.3)), O(head.x - hr * 1.05, head.y - hr * 0.18), O(head.x + hr * 1.05, head.y - hr * 0.18), hr * 0.18);
  dLine(tint(dark(hc, 0.45)), O(head.x + dir * hr * 0.2, head.y - hr * 0.95), O(head.x + dir * hr * 0.2, head.y - hr * 0.2), hr * 0.1);
  if (lk.helm === 'PLUMAS') {
    const sway = Math.sin(time * 4) * hr * 0.2;
    const pl = new Path2D();
    pl.moveTo(head.x, head.y - hr * 1.05);
    pl.quadraticCurveTo(head.x - dir * hr * 0.6 + sway, head.y - hr * 2.2, head.x - dir * hr * 1.6 + sway, head.y - hr * 1.5);
    pl.quadraticCurveTo(head.x - dir * hr * 0.6, head.y - hr * 1.4, head.x, head.y - hr * 1.05);
    dPath(pl, tint(lk.helmTrim));
  } else if (lk.helm === 'CHIFRES') {
    for (const s of [-1, 1]) {
      const hp = new Path2D();
      hp.moveTo(head.x + s * hr * 0.8, head.y - hr * 0.6);
      hp.quadraticCurveTo(head.x + s * hr * 1.8, head.y - hr * 0.8, head.x + s * hr * 1.7, head.y - hr * 1.9);
      hp.quadraticCurveTo(head.x + s * hr * 1.2, head.y - hr * 1.0, head.x + s * hr * 0.6, head.y - hr * 0.95); hp.closePath();
      dPath(hp, tint(lk.helmTrim));
    }
  } else if (lk.helm === 'COROA') {
    for (let i = -2; i <= 2; i++) {
      const bx = head.x + i * hr * 0.4;
      dPath(quad([O(bx - hr * 0.18, head.y - hr * 1.0), O(bx, head.y - hr * 1.55), O(bx + hr * 0.18, head.y - hr * 1.0)]), tint(C(0xFFFFC107)));
    }
    dCircle(tint(lk.helmTrim), hr * 0.15, O(head.x, head.y - hr * 0.7));
  }
}

function drawWeapon(hand, ang, dir, uh, lk, al, time) {
  if (lk.hold === 'NADA') return;
  const len = weaponLen(lk.hold) * uh;
  const dx = dir * Math.cos(ang), dy = -Math.sin(ang);
  const at = f => O(hand.x + dx * len * f, hand.y + dy * len * f);
  const px = -dy, py = dx;
  const wc = AM(lk.weaponColor, al), tc = AM(lk.weaponTrim, al);
  const glow = lk.effect === 'FOGO' ? C(0xFFFF6D00) : lk.effect === 'GELO' ? C(0xFF4FC3F7) : lk.effect === 'RAIO' ? C(0xFFFFEB3B) : null;
  if (glow) {
    const pulse = 0.5 + 0.5 * Math.sin(time * 8);
    dLine(A(glow, (0.25 + 0.15 * pulse) * al), at(0.15), at(1), uh * 0.12, 'round');
  }
  switch (lk.hold) {
    case 'ADAGA': case 'ESPADA': case 'ESPADA_LONGA': {
      dLine(tc, at(-0.12), at(0.08), uh * 0.035, 'round');
      const gg = at(0.1);
      dLine(light(tc, 0.2), O(gg.x - px * uh * 0.07, gg.y - py * uh * 0.07), O(gg.x + px * uh * 0.07, gg.y + py * uh * 0.07), uh * 0.035, 'round');
      const bw = uh * (lk.hold === 'ESPADA_LONGA' ? 0.05 : 0.045);
      const a = at(0.1), b = at(0.92), tip = at(1);
      const blade = quad([O(a.x - px * bw / 2, a.y - py * bw / 2), O(b.x - px * bw / 2, b.y - py * bw / 2), tip, O(b.x + px * bw / 2, b.y + py * bw / 2), O(a.x + px * bw / 2, a.y + py * bw / 2)]);
      const m = at(0.5);
      dPath(blade, lgrad([light(wc, 0.5), wc, dark(wc, 0.3)], O(m.x - px * bw, m.y - py * bw), O(m.x + px * bw, m.y + py * bw)));
      dLine(A(WHITE, 0.6 * al), at(0.15), at(0.9), uh * 0.008);
      dCircle(tc, uh * 0.025, at(-0.13));
      break;
    }
    case 'CLAVA': case 'CLAVA_ESPINHOS':
      dLine(AM(C(0xFF6D4C33), al), at(-0.1), at(1), uh * 0.06, 'round');
      dCircle(rgrad([AM(C(0xFF8D6E63), al), AM(C(0xFF4E342E), al)], at(0.9), uh * 0.12), uh * 0.1, at(0.88));
      if (lk.hold === 'CLAVA_ESPINHOS') for (let i = 0; i < 6; i++) {
        const a = i / 6 * 6.283, c = at(0.88);
        dLine(AM(C(0xFFBDBDBD), al), c, O(c.x + Math.cos(a) * uh * 0.15, c.y + Math.sin(a) * uh * 0.15), uh * 0.02, 'round');
      }
      break;
    case 'MACHADO': {
      dLine(tc, at(-0.1), at(1), uh * 0.04, 'round');
      const c = at(0.85);
      const hd = new Path2D();
      hd.moveTo(c.x - dx * uh * 0.12, c.y - dy * uh * 0.12);
      hd.quadraticCurveTo(c.x + px * uh * 0.3, c.y + py * uh * 0.3, c.x + dx * uh * 0.14, c.y + dy * uh * 0.14);
      hd.lineTo(c.x, c.y); hd.closePath();
      dPath(hd, lgrad([light(wc, 0.4), dark(wc, 0.3)], c, O(c.x + px * uh * 0.3, c.y + py * uh * 0.3)));
      break;
    }
    case 'LANCA': {
      dLine(tc, at(-0.25), at(0.85), uh * 0.035, 'round');
      const t1 = at(0.82), tip = at(1.05);
      dPath(quad([O(t1.x - px * uh * 0.06, t1.y - py * uh * 0.06), tip, O(t1.x + px * uh * 0.06, t1.y + py * uh * 0.06)]), wc);
      const q = at(0.78);
      dLine(AM(C(0xFFE53935), al), q, O(q.x - dx * uh * 0.1 + px * uh * 0.05, q.y - dy * uh * 0.1 + py * uh * 0.05), uh * 0.03);
      break;
    }
    case 'MARTELO': {
      dLine(tc, at(-0.1), at(0.95), uh * 0.045, 'round');
      const c = at(0.9), hw = uh * 0.13, hl = uh * 0.2;
      const hd = quad([O(c.x - px * hl - dx * hw / 2, c.y - py * hl - dy * hw / 2), O(c.x + px * hl - dx * hw / 2, c.y + py * hl - dy * hw / 2),
        O(c.x + px * hl + dx * hw / 2, c.y + py * hl + dy * hw / 2), O(c.x - px * hl + dx * hw / 2, c.y - py * hl + dy * hw / 2)]);
      dPath(hd, lgrad([light(wc, 0.4), wc, dark(wc, 0.4)], O(c.x - dx * hw, c.y - dy * hw), O(c.x + dx * hw, c.y + dy * hw)));
      break;
    }
    case 'CAJADO': {
      dLine(AM(C(0xFF5D4037), al), at(-0.3), at(0.9), uh * 0.035, 'round');
      const orb = at(0.95), pulse = 0.6 + 0.4 * Math.sin(time * 5);
      dCircle(A(C(0xFFB388FF), 0.35 * pulse * al), uh * 0.13, orb);
      dCircle(AM(C(0xFFEDE7F6), al), uh * 0.05, orb);
      break;
    }
  }
  if (lk.effect === 'FOGO') for (let i = 0; i <= 2; i++) {
    const o = at(0.4 + i * 0.25), fl = (time * 9 + i * 2) % 1;
    dCircle(A(C(0xFFFFAB40), (1 - fl) * 0.8 * al), uh * 0.035 * (1 - fl * 0.5), O(o.x, o.y - fl * uh * 0.15));
  }
}

/* ---------- aparência ---------- */
function heroLook(lo) {
  const armor = lo.armor;
  const ac = C(lo.armorColor);
  const body = armor.id === 'tunica' ? ac : armor.id === 'couro' ? lerpC(C(armor.color), ac, 0.25) : armor.id === 'dragao' ? lerpC(C(armor.color), ac, 0.2) : lerpC(C(armor.color), ac, 0.18);
  const trim = (armor.id === 'tunica' || armor.id === 'couro') ? null : (armor.id === 'real' || armor.id === 'dragao') ? C(armor.trim) : ac;
  const simple = armor.id === 'tunica' || armor.id === 'couro';
  return mkLook(1.0, C(0xFFFFCC99), body, simple ? C(0xFF8D6E63) : dark(body, 0.1), {
    trim, hold: lo.weapon.weapon, weaponColor: C(lo.weapon.color), weaponTrim: C(lo.weapon.trim), effect: lo.weapon.effect,
    helm: lo.helm.helm, helmColor: C(lo.helm.color), helmTrim: C(lo.helm.trim),
    cape: lo.cape.id === 'sem_capa' ? null : C(lo.capeColor), capeLong: lo.cape.id !== 'capa', capeTrim: lo.cape.id === 'capa_real' ? C(0xFFFFC107) : null,
    armorPlates: ['placas', 'real', 'dragao'].includes(armor.id), chain: armor.id === 'malha', eyes: C(0xFF263238),
    boots: simple ? C(0xFF4E342E) : dark(body, 0.45), hair: C(0xFF5D4037),
  });
}
const lookCache = {};
function enemyLook(k) {
  if (lookCache[k.id]) return lookCache[k.id];
  let l;
  switch (k.id) {
    case 'GOBLIN': l = mkLook(0.7, C(0xFF8BC34A), C(0xFF6D5843), C(0xFF4E3B2B), { hold: 'ADAGA', ears: true, eyes: C(0xFFFFEB3B), headK: 1.4, boots: C(0xFF4E3B2B) }); break;
    case 'ORC': l = mkLook(0.95, C(0xFF5B8A3C), C(0xFF5D4037), C(0xFF3E2723), { trim: C(0xFF9E9E9E), hold: 'MACHADO', weaponColor: C(0xFF9E9E9E), tusks: true, ears: true, wide: 1.15, eyes: C(0xFFD32F2F), headK: 1.1 }); break;
    case 'ESQUELETO': l = mkLook(0.88, C(0xFFEDE7D9), C(0xFFE0D8C6), C(0xFFD7CDB8), { hold: 'ESPADA', weaponColor: C(0xFF8D8D7A), skeleton: true, wide: 0.75, eyes: C(0xFF1B1B1B) }); break;
    case 'XAMA': l = mkLook(0.9, C(0xFF7CB342), C(0xFF6A1B9A), C(0xFF4A148C), { trim: C(0xFFFFC107), hold: 'CAJADO', hood: true, ears: true, eyes: C(0xFFE040FB), headK: 1.15 }); break;
    case 'OGRO': l = mkLook(1.2, C(0xFFC49A6C), C(0xFF795548), C(0xFF5D4037), { hold: 'CLAVA', tusks: true, wide: 1.5, headK: 0.9 }); break;
    case 'OGRO_CHEFE': l = mkLook(1.25, C(0xFFB07A4F), C(0xFF6D4C41), C(0xFF4E342E), { trim: C(0xFF9E9E9E), hold: 'CLAVA_ESPINHOS', helm: 'CHIFRES', helmColor: C(0xFF757575), helmTrim: C(0xFFEEEEEE), tusks: true, wide: 1.6 }); break;
    case 'REI_TROLL': l = mkLook(1.5, C(0xFF4F8A8B), C(0xFF37474F), C(0xFF263238), { trim: C(0xFFFFC107), hold: 'CLAVA_ESPINHOS', crown: true, tusks: true, ears: true, wide: 1.6, cape: C(0xFF6A1B9A), capeLong: true, eyes: C(0xFFFFEB3B), headK: 1.05 }); break;
    case 'CAVALEIRO_SOMBRIO': l = mkLook(1.35, C(0xFF263238), C(0xFF37474F), C(0xFF212121), { trim: C(0xFFB71C1C), hold: 'ESPADA_LONGA', weaponColor: C(0xFF90A4AE), effect: 'GELO', helm: 'CHIFRES', helmColor: C(0xFF263238), helmTrim: C(0xFF424242), glowEyes: true, armorPlates: true, cape: C(0xFF7F0000), capeLong: true, wide: 1.2 }); break;
    case 'LORDE_DEMONIO': l = mkLook(1.65, C(0xFFC62828), C(0xFF4A0E0E), C(0xFF2B0808), { trim: C(0xFFFF6F00), hold: 'ESPADA_LONGA', weaponColor: C(0xFFFF7043), weaponTrim: C(0xFF212121), effect: 'FOGO', horns: true, glowEyes: true, wide: 1.4, wings: C(0xFF5D1010) }); break;
    default: l = mkLook(0.6, C(k.color), C(k.color), C(k.color));
  }
  return (lookCache[k.id] = l);
}

function drawEnemy(v, e, now) {
  const p = mkPose({ walk: e.walk, moving: !e.blocked, faceLeft: e.faceLeft, swing: e.atkAnim > 0 ? 1 : 0, prog: 1 - e.atkAnim, hurt: e.hitT > 0, time: now + e.id * 0.37, frozen: e.slowF < 1 });
  drawEnemyBody(v, e.kind, e.x + e.kbx, e.y + e.kby, p, e.id);
  if (e.burnT > 0) {
    const u = v.d(1, e.y);
    for (let i = 0; i <= 2; i++) {
      const f = (now * 2.5 + i * 0.33 + e.id * 0.1) % 1;
      dCircle(A(C(0xFFFF9800), (1 - f) * 0.7), u * 0.06 * (1 - f), O(v.x(e.x + (i - 1) * 0.08, e.y), v.y(e.y, 0.2 + f * 0.6)));
    }
  }
  const r = e.kind.radius, k = cl01(e.hp / e.maxHp);
  if (k < 1 || e.kind.boss) {
    const top = { HUMANOID: enemyLook(e.kind).h * UNIT_SCALE * 1.05, WOLF: 0.8, BAT: 1.15, GOLEM: 1.8, DRAGON: 2.1 }[e.kind.shape];
    const bw = Math.max(0.5, r * 2.2);
    const o = v.o(e.x - bw / 2, e.y, top), w = v.d(bw, e.y), hh = v.d(0.07, e.y);
    dRect(C(0xCC1A0505), O(o.x - 1, o.y - 1), w + 2, hh + 2);
    dRect(k > 0.5 ? C(0xFF66BB6A) : k > 0.25 ? C(0xFFFFCA28) : C(0xFFEF5350), o, w * k, hh);
  }
}
function drawEnemyBody(v, kind, x, y, p, id) {
  switch (kind.shape) {
    case 'HUMANOID': drawHumanoid(v, x, y, 0, enemyLook(kind), p); break;
    case 'WOLF': drawWolf(v, x, y, kind, p); break;
    case 'BAT': drawBat(v, x, y, kind, p, id); break;
    case 'GOLEM': drawGolem(v, x, y, kind, p); break;
    case 'DRAGON': drawDragon(v, x, y, kind, p); break;
  }
}

function drawWolf(v, x, y, k, p) {
  const u = v.d(1, y) * 1.25, dir = p.faceLeft ? -1 : 1, al = p.alpha, w = u * 0.04;
  const base = AM(p.hurt ? WHITE : p.frozen ? lerpC(C(k.color), C(0xFF81D4FA), 0.35) : light(C(k.color), 0.05), al);
  const pt = (dx, dz) => O(v.x(x, y) + dx * dir * u, v.y(y) - dz * u);
  const run = Math.sin(p.walk * 9);
  dOval(A(BLACK, 0.28 * al), O(v.x(x, y) - u * 0.32, v.y(y) - u * 0.05), u * 0.64, u * 0.14);
  for (const s of [-1, 1]) [-0.18, 0.17].forEach((off, i) => {
    const a = run * s * 0.6 * (i === 0 ? 1 : -1);
    const c = s < 0 ? shadeOf(base) : base;
    inkLine(c, pt(off, 0.2), pt(off + Math.sin(a) * 0.1, 0.03), u * 0.065, w, al);
    inkCircle(dark(c, 0.1), u * 0.04, pt(off + Math.sin(a) * 0.1 + 0.015, 0.025), w * 0.8, al);
  });
  const tl = new Path2D();
  { const a = pt(-0.24, 0.3); tl.moveTo(a.x, a.y);
    const c1 = pt(-0.42, 0.42 + run * 0.04), e = pt(-0.5, 0.28 + run * 0.05); tl.quadraticCurveTo(c1.x, c1.y, e.x, e.y);
    const c2 = pt(-0.38, 0.26), b = pt(-0.24, 0.22); tl.quadraticCurveTo(c2.x, c2.y, b.x, b.y); tl.closePath(); }
  ink(tl, base, w, al);
  const c = pt(0, 0.27 + Math.abs(run) * 0.02);
  inkOval(vert(base, c.y - u * 0.12, c.y + u * 0.12), O(c.x - u * 0.28, c.y - u * 0.12), u * 0.56, u * 0.24, w, al);
  dOval(A(WHITE, 0.3 * al), O(c.x - u * 0.16, c.y - u * 0.09), u * 0.24, u * 0.05);
  inkCircle(light(base, 0.12), u * 0.12, pt(0.17, 0.32), w, al);
  const hd = pt(0.29, 0.38);
  ink(quad([pt(0.22, 0.44), pt(0.24, 0.6), pt(0.32, 0.46)]), dark(base, 0.15), w, al);
  inkCircle(base, u * 0.11, hd, w, al);
  inkOval(light(base, 0.2), O(hd.x + dir * u * 0.06 - u * 0.08, hd.y - u * 0.01), u * 0.16, u * 0.08, w * 0.8, al);
  dCircle(A(INK, al), u * 0.025, O(hd.x + dir * u * 0.13, hd.y + u * 0.01));
  const eye = O(hd.x + dir * u * 0.03, hd.y - u * 0.035);
  dCircle(AM(C(0xFFFFEB3B), al), u * 0.03, eye);
  dCircle(A(INK, al), u * 0.015, O(eye.x + dir * u * 0.008, eye.y));
  dLine(A(INK, al), O(eye.x - dir * u * 0.04, eye.y - u * 0.05), O(eye.x + dir * u * 0.035, eye.y - u * 0.025), w, 'round');
}

function drawBat(v, x, y, k, p, id) {
  const u = v.d(1, y) * 1.3, al = p.alpha, w = u * 0.04;
  const z = 0.6 + Math.sin(p.time * 3 + id) * 0.07;
  const c = v.o(x, y, z * 1.3);
  const base = AM(p.hurt ? WHITE : light(C(k.color), 0.1), al);
  dOval(A(BLACK, 0.2 * al), O(v.x(x, y) - u * 0.18, v.y(y) - u * 0.04), u * 0.36, u * 0.09);
  const flap = Math.sin(p.time * 18 + id) * 0.12;
  for (const s of [-1, 1]) {
    const wg = new Path2D();
    wg.moveTo(c.x + s * u * 0.05, c.y - u * 0.03);
    wg.lineTo(c.x + s * u * 0.25, c.y - u * (0.14 + flap));
    wg.lineTo(c.x + s * u * 0.44, c.y - u * (0.03 + flap * 1.3));
    wg.quadraticCurveTo(c.x + s * u * 0.38, c.y + u * 0.02, c.x + s * u * 0.33, c.y + u * 0.07);
    wg.quadraticCurveTo(c.x + s * u * 0.27, c.y + u * 0.01, c.x + s * u * 0.21, c.y + u * 0.05);
    wg.quadraticCurveTo(c.x + s * u * 0.16, c.y + u * 0.02, c.x + s * u * 0.08, c.y + u * 0.07); wg.closePath();
    ink(wg, shadeOf(base), w, al);
    dLine(light(base, 0.15), O(c.x + s * u * 0.08, c.y - u * 0.02), O(c.x + s * u * 0.25, c.y - u * (0.12 + flap)), w * 0.6, 'round');
  }
  for (const s of [-1, 1]) ink(quad([O(c.x + s * u * 0.03, c.y - u * 0.08), O(c.x + s * u * 0.08, c.y - u * 0.2), O(c.x + s * u * 0.1, c.y - u * 0.06)]), base, w, al);
  inkCircle(vert(base, c.y - u * 0.1, c.y + u * 0.1), u * 0.1, c, w, al);
  dCircle(A(WHITE, 0.35 * al), u * 0.03, O(c.x - u * 0.04, c.y - u * 0.05));
  for (const s of [-1, 1]) {
    dCircle(AM(WHITE, al), u * 0.03, O(c.x + s * u * 0.04, c.y - u * 0.015));
    dCircle(AM(C(0xFFFF1744), al), u * 0.018, O(c.x + s * u * 0.04, c.y - u * 0.01));
  }
  for (const s of [-1, 1]) dPath(quad([O(c.x + s * u * 0.025 - u * 0.01, c.y + u * 0.04), O(c.x + s * u * 0.025, c.y + u * 0.08), O(c.x + s * u * 0.025 + u * 0.01, c.y + u * 0.04)]), AM(WHITE, al));
}

function drawGolem(v, x, y, k, p) {
  const u = v.d(1, y) * 1.15, al = p.alpha, dir = p.faceLeft ? -1 : 1, w = u * 0.045;
  const st = AM(p.hurt ? WHITE : light(C(k.color), 0.08), al);
  const pt = (dx, dz) => O(v.x(x, y) + dx * dir * u, v.y(y) - dz * u);
  const stepA = p.moving ? Math.sin(p.walk * 5) : 0;
  dOval(A(BLACK, 0.32 * al), O(v.x(x, y) - u * 0.62, v.y(y) - u * 0.12), u * 1.24, u * 0.3);
  const moss = AM(C(0xFF7CB342), al);
  const block = (cx, cz, bw, bh, c, mossy = false) => {
    const o = pt(cx, cz), tl = O(o.x - u * bw / 2, o.y - u * bh / 2);
    inkRound(lgrad([light(c, 0.25), c, shadeOf(c)], tl, O(tl.x + u * bw, tl.y + u * bh)), tl, u * bw, u * bh, u * 0.08, w, al);
    dRRect(A(WHITE, 0.25 * al), O(tl.x + u * bw * 0.15, tl.y + u * 0.03), u * bw * 0.5, u * 0.05, u * 0.025);
    if (mossy) dRRect(moss, tl, u * bw, u * 0.07, u * 0.04);
  };
  block(-0.18 + stepA * 0.06, 0.18, 0.26, 0.36, shadeOf(st));
  block(-0.5, 0.68, 0.28, 0.62, shadeOf(st));
  block(0.18 - stepA * 0.06, 0.18, 0.26, 0.36, st);
  block(0, 0.72, 0.92, 0.72, st, true);
  const armA = p.swing > 0 ? (1 - p.prog) * 0.5 : 0;
  block(0.52, 0.68 + armA, 0.3, 0.62, st, true);
  inkCircle(dark(st, 0.1), u * 0.13, pt(0.52, 0.34 + armA), w, al);
  block(0.06, 1.24, 0.46, 0.38, light(st, 0.05));
  const gc = A(C(0xFFFF9100), (0.7 + 0.3 * Math.sin(p.time * 3)) * al);
  dLine(gc, pt(-0.22, 0.92), pt(0.04, 0.72), u * 0.035, 'round'); dLine(gc, pt(0.04, 0.72), pt(-0.06, 0.5), u * 0.035, 'round');
  dLine(AM(C(0xFFFFE082), al), pt(-0.22, 0.92), pt(0.04, 0.72), u * 0.012, 'round');
  for (const s of [0, 0.18]) {
    dCircle(A(gc, 0.4 * al), u * 0.07, pt(s, 1.27));
    dCircle(AM(C(0xFFFFE082), al), u * 0.035, pt(s, 1.27));
  }
}

function drawDragon(v, x, y, k, p) {
  const u = v.d(1, y) * 1.15, al = p.alpha, dir = p.faceLeft ? -1 : 1, w = u * 0.04;
  const z = 0.9 + Math.sin(p.time * 2) * 0.1;
  const pt = (dx, dz) => O(v.x(x, y) + dx * dir * u, v.y(y) - (z + dz) * u);
  const body = AM(p.hurt ? WHITE : light(C(k.color), 0.08), al);
  const belly = AM(C(0xFFFFD27F), al);
  dOval(A(BLACK, 0.24 * al), O(v.x(x, y) - u * 0.7, v.y(y) - u * 0.14), u * 1.4, u * 0.3);
  const flap = Math.sin(p.time * 6) * 0.35;
  const wing = (sd, c) => {
    const wg = new Path2D();
    const r = pt(-0.05, 0.15); wg.moveTo(r.x, r.y);
    const t1 = pt(-0.3, 0.9 + flap * sd); wg.lineTo(t1.x, t1.y);
    const t2 = pt(-0.95, 0.62 + flap * sd * 0.8); wg.lineTo(t2.x, t2.y);
    const m1 = pt(-0.78, 0.38), t3 = pt(-0.72, 0.2); wg.quadraticCurveTo(m1.x, m1.y, t3.x, t3.y);
    const m2 = pt(-0.58, 0.3), t4 = pt(-0.42, 0.1); wg.quadraticCurveTo(m2.x, m2.y, t4.x, t4.y); wg.closePath();
    ink(wg, c, w, al);
    for (const tp of [t2, t3]) dLine(shadeOf(c), r, tp, w * 0.7, 'round');
    dLine(light(c, 0.3), r, t1, w * 0.9, 'round');
  };
  wing(1, shadeOf(body));
  const tail = new Path2D();
  { const a = pt(-0.35, 0.06); tail.moveTo(a.x, a.y);
    const c1 = pt(-0.8, -0.1 + Math.sin(p.time * 3) * 0.1), e = pt(-1.1, 0.1); tail.quadraticCurveTo(c1.x, c1.y, e.x, e.y);
    const b = pt(-0.35, -0.1); tail.lineTo(b.x, b.y); tail.closePath(); }
  ink(tail, dark(body, 0.1), w, al);
  const tipC = pt(-1.1, 0.1);
  ink(quad([O(tipC.x, tipC.y - u * 0.07), O(tipC.x - dir * u * 0.14, tipC.y), O(tipC.x, tipC.y + u * 0.07)]), belly, w, al);
  const c = pt(0, 0);
  inkOval(vert(body, c.y - u * 0.2, c.y + u * 0.2), O(c.x - u * 0.46, c.y - u * 0.21), u * 0.92, u * 0.42, w, al);
  dOval(belly, O(c.x - u * 0.3, c.y + u * 0.02), u * 0.6, u * 0.15);
  for (let i = 0; i <= 3; i++) dLine(dark(belly, 0.2), O(c.x - u * 0.2 + i * u * 0.13, c.y + u * 0.04), O(c.x - u * 0.2 + i * u * 0.13, c.y + u * 0.15), w * 0.5);
  for (let i = 0; i <= 3; i++) {
    const b = pt(-0.28 + i * 0.17, 0.18);
    ink(quad([O(b.x - u * 0.05, b.y + u * 0.02), O(b.x - dir * u * 0.02, b.y - u * 0.1), O(b.x + u * 0.05, b.y + u * 0.02)]), belly, w * 0.8, al);
  }
  dOval(A(WHITE, 0.3 * al), O(c.x - u * 0.25, c.y - u * 0.16), u * 0.35, u * 0.06);
  inkLine(body, pt(0.3, 0.05), pt(0.55, 0.35), u * 0.17, w, al);
  const hd = pt(0.65, 0.42);
  for (const s of [-0.05, 0.05]) ink(quad([pt(0.58 + s, 0.5), pt(0.44 + s, 0.78), pt(0.66 + s, 0.54)]), AM(C(0xFFFFF1D6), al), w * 0.8, al);
  inkOval(vert(body, hd.y - u * 0.11, hd.y + u * 0.11), O(hd.x - u * 0.17, hd.y - u * 0.11), u * 0.34, u * 0.22, w, al);
  inkOval(light(body, 0.12), O(hd.x + dir * u * 0.12 - u * 0.11, hd.y - u * 0.04), u * 0.22, u * 0.13, w * 0.8, al);
  dCircle(A(INK, al), u * 0.018, O(hd.x + dir * u * 0.2, hd.y - u * 0.01));
  const eye = O(hd.x + dir * u * 0.03, hd.y - u * 0.04);
  dCircle(AM(WHITE, al), u * 0.045, eye);
  dCircle(AM(C(0xFFFFB300), al), u * 0.032, O(eye.x + dir * u * 0.01, eye.y));
  dLine(A(INK, al), O(eye.x + dir * u * 0.01, eye.y - u * 0.025), O(eye.x + dir * u * 0.01, eye.y + u * 0.025), u * 0.012);
  dLine(A(INK, al), O(eye.x - dir * u * 0.05, eye.y - u * 0.07), O(eye.x + dir * u * 0.05, eye.y - u * 0.035), w * 1.1, 'round');
  wing(-1, dark(body, 0.05));
  const fire = O(hd.x + dir * u * 0.24, hd.y + u * 0.03);
  dCircle(A(C(0xFFFF6D00), (0.45 + 0.3 * Math.sin(p.time * 10)) * al), u * 0.08, fire);
  dCircle(A(C(0xFFFFE082), 0.8 * al), u * 0.035, fire);
}

function drawHero(v, h, now, look) {
  if (h.dead) {
    const u = v.d(1, h.y), o = v.o(h.x, h.y);
    dRRect(C(0xFF9E9E9E), O(o.x - u * 0.12, o.y - u * 0.36), u * 0.24, u * 0.36, u * 0.1);
    dLine(C(0xFF616161), O(o.x, o.y - u * 0.3), O(o.x, o.y - u * 0.12), u * 0.03);
    dLine(C(0xFF616161), O(o.x - u * 0.07, o.y - u * 0.24), O(o.x + u * 0.07, o.y - u * 0.24), u * 0.03);
    return;
  }
  if (h.hasTarget) {
    const tu = v.d(1, h.ty), to = v.o(h.tx, h.ty), pulse = 0.5 + 0.5 * Math.sin(now * 8);
    dOvalS(A(WHITE, 0.25 + 0.2 * pulse), O(to.x - tu * 0.2, to.y - tu * 0.07), tu * 0.4, tu * 0.14, tu * 0.02);
  }
  const u = v.d(1, h.y), o = v.o(h.x, h.y);
  dOvalS(A(C(0xFF64B5F6), 0.5), O(o.x - u * 0.34, o.y - u * 0.1), u * 0.68, u * 0.2, u * 0.025);
  const turn = (1 - h.spin) * 4 * Math.PI;
  const spinning = h.spin > 0;
  const pose = mkPose({ walk: h.walk, moving: h.speedNow > 0.2, faceLeft: spinning ? (Math.cos(turn) < 0) !== h.faceLeft : h.faceLeft, hurt: h.hurtT > 0, time: now, spin: h.spin });
  if (spinning) {
    const r = 1.4 + h.loadout.weapon.reach;
    const rx = v.d(r, h.y), ry = rx * 0.42, c = v.o(h.x, h.y, 0.45);
    const ef = h.loadout.weapon.effect;
    const trail = ef === 'FOGO' ? C(0xFFFF7043) : ef === 'GELO' ? C(0xFF81D4FA) : ef === 'RAIO' ? C(0xFFFFF176) : WHITE;
    const a = 1 - h.spin, fade = h.spin > 0.8 ? (1 - h.spin) / 0.2 : 1, start = (a * 720) % 360;
    for (let i = 0; i <= 5; i++) {
      const k = i / 6;
      dArc(A(trail, 0.45 * fade * (1 - k)), start - i * 28, 30, false, O(c.x - rx, c.y - ry), rx * 2, ry * 2, u * 0.12 * (1 - k * 0.6), 'round');
    }
    dOval(A(trail, 0.12 * fade), O(c.x - rx, c.y - ry), rx * 2, ry * 2);
  }
  drawHumanoid(v, h.x, h.y, 0, look, pose);
  const k = cl01(h.hp / h.maxHp);
  const bo = v.o(h.x - 0.32, h.y, look.h * UNIT_SCALE * 1.08), w = v.d(0.64, h.y), hh = v.d(0.08, h.y);
  dRect(C(0xCC0D1F3A), O(bo.x - 1, bo.y - 1), w + 2, hh + 2);
  dRect(C(0xFF42A5F5), bo, w * k, hh);
}

function drawCorpse(v, c, now) {
  const t = cl01(c.t / 1.2), fall = cl01(c.t / 0.35);
  const pivot = v.o(c.x, c.y);
  const deg = (c.faceLeft ? 1 : -1) * 80 * fall;
  const alpha = t < 0.55 ? 1 : 1 - (t - 0.55) / 0.45;
  g.save();
  g.translate(pivot.x, pivot.y); g.rotate(deg * Math.PI / 180); g.translate(-pivot.x, -pivot.y);
  drawEnemyBody(v, c.kind, c.x, c.y, mkPose({ faceLeft: c.faceLeft, time: now, alpha, hurt: c.t < 0.1 }), c.id);
  g.restore();
}
