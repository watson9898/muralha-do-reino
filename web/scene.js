// Muralha do Reino — cenário, castelo, torres, tiros e efeitos.
'use strict';

function palette(t) {
  const P = (grass, grass2, blade, road, roadEdge, roadLight, far, far2, cliff, leaf, leaf2, trunk, ambient) =>
    ({ grass: C(grass), grass2: C(grass2), blade: blade.map(C), road: C(road), roadEdge: C(roadEdge), roadLight: C(roadLight), far: C(far), far2: C(far2), cliff: C(cliff), leaf: C(leaf), leaf2: C(leaf2), trunk: C(trunk), ambient: C(ambient) });
  switch (t) {
    case 'FLORESTA': return P(0xFF3E7A3A, 0xFF2F6530, [0xFF4C8B42, 0xFF2E5E2A, 0xFF5A9A4A, 0xFF285524], 0xFF8C6B47, 0xFF5A4330, 0xFFA5855C, 0xFF5C8A6A, 0xFF2C4F2E, 0xFF4A3828, 0xFF2E6B35, 0xFF1F4D26, 0xFF4E3626, 0xFFE8F5E9);
    case 'DESERTO': return P(0xFFE0C084, 0xFFD2AE6C, [0xFFE8CB90, 0xFFCFA765, 0xFFF0D7A2, 0xFFB99055], 0xFFB98D5A, 0xFF8E6A40, 0xFFCFA772, 0xFFF3C98B, 0xFFD59A5A, 0xFF9C6B3C, 0xFF6E8B3D, 0xFF55702C, 0xFF7A5A3A, 0xFFFFF3E0);
    case 'NEVE': return P(0xFFE6EEF3, 0xFFD3E0E8, [0xFFF5F9FB, 0xFFCAD8E2, 0xFFFFFFFF, 0xFFB8CAD6], 0xFFB3B9BE, 0xFF7D868D, 0xFFCDD3D7, 0xFFAFC8DA, 0xFF8FA6B5, 0xFF6B7B86, 0xFF3F6B57, 0xFF2C5143, 0xFF5B4636, 0xFFE3F2FD);
    case 'SOMBRIO': return P(0xFF3E3A3F, 0xFF332F34, [0xFF4A444B, 0xFF2B272C, 0xFF55404A, 0xFF221F23], 0xFF5B4B45, 0xFF2E2420, 0xFF6E5A50, 0xFF3A1F2A, 0xFF241820, 0xFF1F1A1D, 0xFF4A3B4F, 0xFF33283A, 0xFF2B2220, 0xFFFFAB91);
    default: return P(0xFF5E9E45, 0xFF4C8A39, [0xFF6DB04F, 0xFF4F8E3B, 0xFF7DBB5A, 0xFF3F7A30], 0xFFC9A46A, 0xFF8A6A42, 0xFFDCC08C, 0xFF8FC7E8, 0xFF6F9F5A, 0xFF6B4F35, 0xFF3F8A41, 0xFF2F6E33, 0xFF6D4C33, 0xFFFFFFFF);
  }
}

class Scenery {
  constructor(def) {
    this.def = def;
    this.pal = palette(def.theme);
    const r = new Rng(def.number * 7919 + 3);
    const list = [];
    let tries = 0;
    while (list.length < 34 && tries < 4000) {
      tries++;
      const x = 0.35 + r.float() * (9 - 0.7), y = 0.6 + r.float() * (16 - 0.8);
      if (def.path.distanceTo(x, y) < 0.85) continue;
      if (def.slots.some(s => Math.hypot(s.x - x, s.y - y) < 0.8)) continue;
      if (Math.hypot(x - Levels.CASTLE.x, y - Levels.CASTLE.y) < 2.2) continue;
      if (list.some(q => Math.hypot(q.x - x, q.y - y) < 0.6)) continue;
      list.push({ x, y, type: r.int(3), size: 0.75 + r.float() * 0.5, seed: r.int() });
    }
    this.props = list;
    const wr = new Rng(def.number * 977 + 5);
    this.weather = Array.from({ length: 70 }, () => [0.3 + wr.float() * 0.5, wr.float() * 9, wr.float(), wr.float()]);
  }
}

/* ---------- chão parado (desenhado uma vez numa imagem) ---------- */
function buildGround(def, sc, v, w, h) {
  const cv = document.createElement('canvas');
  cv.width = w; cv.height = h;
  const prev = g;
  setCtx(cv.getContext('2d'));
  drawGround(def, sc, v, w, h);
  setCtx(prev);
  return cv;
}
function drawGround(def, sc, v, W, H) {
  const p = sc.pal, r = new Rng(def.number * 31 + 7);
  dRect(vgrad([light(p.far, 0.25), p.far, dark(p.far2, 0.3)], 0, H), O(0, 0), W, H);
  for (let layer = 0; layer <= 1; layer++) {
    const path = new Path2D(), base = v.y(0) + 2;
    path.moveTo(0, base);
    let x = 0;
    const rr = new Rng(def.number * 13 + layer);
    while (x < W + 40) {
      const hh = (layer === 0 ? 0.9 : 0.5) * v.s * (0.5 + rr.float());
      path.lineTo(x + v.s * 0.6, base - hh);
      x += v.s * (0.9 + rr.float() * 0.8);
      path.lineTo(x, base - hh * 0.4);
    }
    path.lineTo(W, base); path.closePath();
    dPath(path, layer === 0 ? A(light(p.far2, 0.15), 0.7) : p.far2);
  }
  const tl = v.o(0, 0), tr = v.o(9, 0), br = v.o(9, 16), bl = v.o(0, 16);
  const cliffH = v.d(0.7, 16);
  dPath(polyPath([bl, br, O(br.x, br.y + cliffH), O(bl.x, bl.y + cliffH)]), vgrad([p.cliff, dark(p.cliff, 0.5)], bl.y, bl.y + cliffH));
  for (let i = 0; i <= 14; i++) {
    const fx = bl.x + (br.x - bl.x) * r.float();
    dLine(dark(p.cliff, 0.35), O(fx, bl.y + cliffH * 0.2), O(fx + 6, bl.y + cliffH * 0.9), 3);
  }
  const board = polyPath([tl, tr, br, bl]);
  dPath(board, vgrad([p.grass2, p.grass, light(p.grass, 0.06)], tl.y, bl.y));
  clip(board, () => drawBoard(def, sc, v, r));
  drawLightRays(sc, 0, W, H);
  dRect(rgrad([TRANSP, A(BLACK, 0.35)], O(W / 2, H / 2), Math.max(W, H) * 0.75), O(0, 0), W, H);
}

function drawBoard(def, sc, v, r) {
  const p = sc.pal;
  for (let i = 0; i < 70; i++) {
    const x = r.float() * 9, y = r.float() * 16, rad = v.d(0.4 + r.float() * 0.9, y);
    dOval(A(r.bool() ? light(p.grass, 0.08) : dark(p.grass2, 0.06), 0.5), O(v.x(x, y) - rad, v.y(y) - rad * 0.55), rad * 2, rad * 1.1);
  }
  const chk = A(WHITE, def.theme === 'SOMBRIO' ? 0.035 : 0.07);
  for (let iy = 0; iy < 17; iy++) for (let ix = 0; ix < 10; ix++) {
    if ((ix + iy) % 2 !== 0) continue;
    dPath(polyPath([v.o(ix, iy), v.o(ix + 1, iy), v.o(ix + 1, iy + 1), v.o(ix, iy + 1)]), chk);
  }
  const grassy = def.theme === 'PRADARIA' || def.theme === 'FLORESTA';
  for (let i = 0; i < 2600; i++) {
    const x = r.float() * 9, y = r.float() * 16;
    const c = p.blade[r.int(p.blade.length)];
    const l = v.d(0.07 + r.float() * 0.07, y), o = v.o(x, y);
    if (grassy) dLine(c, o, O(o.x + (r.float() - 0.5) * l * 0.6, o.y - l), 1.6, 'round');
    else dCircle(A(c, 0.8), l * 0.22, o);
  }
  // estrada
  const pts = [], pp = def.path.points;
  for (let i = 0; i < pp.length - 1; i++) {
    const a = pp[i], b = pp[i + 1];
    const n = Math.max(1, Math.trunc(Math.hypot(b.x - a.x, b.y - a.y) / 0.07));
    for (let j = 0; j < n; j++) pts.push({ x: a.x + (b.x - a.x) * j / n, y: a.y + (b.y - a.y) * j / n });
  }
  pts.push(pp[pp.length - 1]);
  const ring = (col, rw, rh, oy) => { for (const q of pts) dOval(col, O(v.x(q.x, q.y) - v.d(rw, q.y), v.y(q.y) - v.d(oy, q.y)), v.d(rw * 2, q.y), v.d(rh, q.y)); };
  ring(A(BLACK, 0.10), 0.58, 0.92, 0.42);
  ring(A(C(0xFF2A1A10), 0.75), 0.56, 0.86, 0.43);
  ring(p.roadEdge, 0.52, 0.8, 0.4);
  ring(p.road, 0.44, 0.68, 0.34);
  ring(A(p.roadLight, 0.55), 0.18, 0.26, 0.13);
  for (let i = 0; i < 420; i++) {
    const q = pts[r.int(pts.length)];
    const ox = (r.float() - 0.5) * 0.75, oy = (r.float() - 0.5) * 0.6, y = q.y + oy;
    const rad = v.d(0.02 + r.float() * 0.04, y);
    const col = r.bool() ? A(p.roadEdge, 0.6) : light(p.roadLight, 0.2);
    dOval(col, O(v.x(q.x + ox, y) - rad, v.y(y) - rad * 0.6), rad * 2, rad * 1.2);
  }
  // calçamento
  let acc = 0;
  for (let i = 1; i < pts.length; i++) {
    const a = pts[i - 1], b = pts[i];
    acc += Math.hypot(b.x - a.x, b.y - a.y);
    if (acc < 0.2) continue;
    acc = 0;
    const dx = b.x - a.x, dy = b.y - a.y, l = Math.max(0.001, Math.hypot(dx, dy)), nx = -dy / l, ny = dx / l;
    for (let k = -1; k <= 1; k++) {
      const off = k * 0.25 + (r.float() - 0.5) * 0.06;
      const sx = b.x + nx * off + (r.float() - 0.5) * 0.05, sy = b.y + ny * off * 0.9 + (r.float() - 0.5) * 0.05;
      const o = v.o(sx, sy), u = v.d(1, sy);
      const w = u * (0.17 + r.float() * 0.04), hh = w * 0.62;
      const base = lerpC(p.roadLight, p.road, r.float() * 0.6);
      dOval(A(C(0xFF2A1A10), 0.45), O(o.x - w / 2 - 1.5, o.y - hh / 2 - 1), w + 3, hh + 3);
      dOval(base, O(o.x - w / 2, o.y - hh / 2), w, hh);
      dOval(A(WHITE, 0.28), O(o.x - w * 0.32, o.y - hh * 0.4), w * 0.45, hh * 0.35);
    }
  }
  // enfeites rasteiros
  for (let i = 0; i < 90; i++) {
    const x = r.float() * 9, y = r.float() * 16;
    if (def.path.distanceTo(x, y) < 0.7 || def.slots.some(s => Math.hypot(s.x - x, s.y - y) < 0.6)) continue;
    const o = v.o(x, y), u = v.d(1, y);
    switch (def.theme) {
      case 'PRADARIA': case 'FLORESTA': {
        const col = [C(0xFFFFE082), C(0xFFF48FB1), WHITE, C(0xFFCE93D8)][r.int(4)];
        for (let j = 0; j <= 2; j++) dCircle(col, u * 0.035, O(o.x + (r.float() - 0.5) * u * 0.2, o.y + (r.float() - 0.5) * u * 0.1));
        break;
      }
      case 'DESERTO': dLine(dark(p.grass2, 0.15), o, O(o.x + u * 0.3, o.y + u * 0.05), 2, 'round'); break;
      case 'NEVE': dCircle(WHITE, u * 0.025, o); break;
      case 'SOMBRIO': {
        const glow = C(0xFFFF5722);
        dLine(A(glow, 0.7), o, O(o.x + u * 0.25, o.y + u * 0.06), 2.5, 'round');
        dLine(A(glow, 0.25), o, O(o.x + u * 0.25, o.y + u * 0.06), 7, 'round');
      }
    }
  }
  // bases de pedra dos espaços de torre
  for (const s of def.slots) {
    const o = v.o(s.x, s.y), rw = v.d(0.46, s.y);
    dOval(A(BLACK, 0.25), O(o.x - rw + rw * 0.15, o.y - rw * 0.45 + rw * 0.12), rw * 2, rw * 0.95);
    const w = rw * 0.08, st = C(0xFFCFC2A6);
    inkOval(shadeOf(st), O(o.x - rw, o.y - rw * 0.42), rw * 2, rw * 0.9, w);
    dOval(vert(st, o.y - rw * 0.5, o.y + rw * 0.3), O(o.x - rw, o.y - rw * 0.5), rw * 2, rw * 0.86);
    for (let i = 0; i < 10; i++) {
      const a = i / 10 * 6.283;
      dLine(A(INK, 0.45), O(o.x + Math.cos(a) * rw * 0.62, o.y - rw * 0.07 + Math.sin(a) * rw * 0.27), O(o.x + Math.cos(a) * rw, o.y - rw * 0.07 + Math.sin(a) * rw * 0.43), w * 0.6);
    }
    dOval(A(WHITE, 0.3), O(o.x - rw * 0.7, o.y - rw * 0.46), rw * 0.8, rw * 0.14);
    inkOval(vert(C(0xFFB08C62), o.y - rw * 0.3, o.y + rw * 0.15), O(o.x - rw * 0.6, o.y - rw * 0.33), rw * 1.2, rw * 0.52, w * 0.8);
  }
}

/* ---------- cena de cada quadro ---------- */
function drawScene(e, v, sc, ground, selected, look, now, W, H) {
  const sh = e.shake;
  const dx = sh > 0 ? Math.sin(now * 91) * sh * 14 : 0, dy = sh > 0 ? Math.cos(now * 77) * sh * 10 : 0;
  g.save();
  g.translate(dx, dy);
  if (ground) g.drawImage(ground, 0, 0); else dRect(sc.pal.grass, O(0, 0), W, H);
  if (selected !== null) {
    const s = e.slots[selected], t = e.towers[selected];
    const r = t ? rangeAt(t.kind, t.level) : 2.5;
    drawRangeEllipse(v, s.x, s.y, r);
    const pulse = 0.5 + 0.5 * Math.sin(now * 6), rw = v.d(0.5, s.y), o = v.o(s.x, s.y);
    dOvalS(A(C(0xFFFFE082), 0.5 + 0.4 * pulse), O(o.x - rw, o.y - rw * 0.45), rw * 2, rw * 0.9, 3);
  }
  e.slots.forEach((s, i) => {
    if (e.towers[i]) return;
    const o = v.o(s.x, s.y, 0.02), u = v.d(0.14, s.y), col = A(C(0xFFF3E9D2), i === selected ? 1 : 0.6);
    dLine(col, O(o.x - u, o.y - u * 0.3), O(o.x + u, o.y - u * 0.3), 4, 'round');
    dLine(col, O(o.x, o.y - u * 0.8), O(o.x, o.y + u * 0.2), 4, 'round');
  });
  const list = [];
  for (const p of sc.props) list.push([p.y, () => drawProp(v, sc, p, now)]);
  for (const t of e.towers) if (t) list.push([t.pos.y, () => drawTower(v, t, now)]);
  for (const c of e.corpses) list.push([c.y, () => drawCorpse(v, c, now)]);
  for (const en of e.enemies) if (en.alive) list.push([en.y + (en.kind.flying ? 0.6 : 0), () => drawEnemy(v, en, now)]);
  list.push([e.hero.y, () => drawHero(v, e.hero, now, look)]);
  list.push([Levels.CASTLE.y, () => drawCastle(v, Levels.CASTLE.x, Levels.CASTLE.y, now)]);
  lowDetail = e.enemies.length > 22;
  list.sort((a, b) => a[0] - b[0]);
  for (const [, f] of list) f();
  for (const s of e.shots) drawShot(v, s, now);
  for (const b of e.bolts) drawBolt(v, b);
  for (const b of e.blasts) drawBlast(v, b);
  for (const s of e.strikes) drawStrike(v, s);
  for (const i of e.impacts) drawImpact(v, i);
  for (const p of e.particles) drawParticle(v, p, now);
  drawWeather(v, sc, now);
  drawTexts(v, e);
  g.restore();
  if (e.stormT > 0) drawSpeedLines(now, Math.min(1, e.stormT / 0.4), W, H);
  if (e.stormT > 0) dRect(A(C(0xFF0D1030), clamp(0.35 * Math.min(1, e.stormT / 0.4), 0, 0.35)), O(0, 0), W, H);
  if (e.flash > 0) dRect(A(WHITE, clamp(e.flash * 0.6, 0, 0.6)), O(0, 0), W, H);
}

function drawRangeEllipse(v, x, y, r) {
  const pts = [];
  for (let i = 0; i <= 48; i++) { const a = i / 48 * 6.283; pts.push(v.o(x + Math.cos(a) * r, y + Math.sin(a) * r)); }
  const path = polyPath(pts);
  dPath(path, A(WHITE, 0.12));
  dPathS(path, A(WHITE, 0.6), 3);
}

/* ---------- enfeites ---------- */
function drawProp(v, sc, p, now) {
  const u = v.d(1, p.y) * p.size, o = v.o(p.x, p.y), pal = sc.pal, w = u * 0.045;
  const sway = Math.sin(now * 1.3 + (p.seed % 100)) * u * 0.02;
  const th = sc.def.theme;
  dOval(A(BLACK, 0.25), O(o.x - u * 0.34 + u * 0.1, o.y - u * 0.09), u * 0.74, u * 0.2);
  if (th === 'DESERTO') {
    if (p.type === 0) {
      const c = pal.leaf;
      inkLine(dark(c, 0.05), O(o.x - u * 0.24, o.y - u * 0.52), O(o.x - u * 0.24, o.y - u * 0.3), u * 0.11, w);
      inkLine(dark(c, 0.05), O(o.x - u * 0.24, o.y - u * 0.3), O(o.x - u * 0.05, o.y - u * 0.3), u * 0.11, w);
      inkLine(c, O(o.x + u * 0.22, o.y - u * 0.62), O(o.x + u * 0.22, o.y - u * 0.4), u * 0.11, w);
      inkLine(c, O(o.x + u * 0.22, o.y - u * 0.4), O(o.x + u * 0.05, o.y - u * 0.4), u * 0.11, w);
      inkRound(side(c, o.x - u * 0.1, o.x + u * 0.1), O(o.x - u * 0.1, o.y - u * 0.8), u * 0.2, u * 0.8, u * 0.1, w);
      for (let i = 0; i <= 2; i++) dLine(dark(c, 0.3), O(o.x + (i - 1) * u * 0.05, o.y - u * 0.7), O(o.x + (i - 1) * u * 0.05, o.y - u * 0.05), w * 0.4);
      inkCircle(C(0xFFFF6FA0), u * 0.045, O(o.x, o.y - u * 0.82), w * 0.7);
    } else if (p.type === 1) rock(o, u, C(0xFFD39A5E), w);
    else {
      inkOval(C(0xFFF5EEDC), O(o.x - u * 0.2, o.y - u * 0.14), u * 0.32, u * 0.16, w);
      for (let i = 0; i <= 3; i++) inkLine(C(0xFFEDE3CB), O(o.x - u * 0.15 + i * u * 0.08, o.y - u * 0.1), O(o.x - u * 0.12 + i * u * 0.08, o.y - u * 0.3), u * 0.035, w * 0.7);
    }
    return;
  }
  if (p.type === 0 || p.type === 1) {
    if (th === 'NEVE' || (th === 'FLORESTA' && p.type === 1)) pine(o, u, pal, sway, th === 'NEVE', w);
    else if (th === 'SOMBRIO') deadTree(o, u, sway, w);
    else roundTree(o, u, pal, sway, w, p.seed);
  } else rock(o, u, th === 'SOMBRIO' ? C(0xFF5E5262) : th === 'NEVE' ? C(0xFFA9B6C2) : C(0xFFADA79A), w, th === 'NEVE');
}
function rock(o, u, c, w, snow = false) {
  const r = new Path2D();
  r.moveTo(o.x - u * 0.3, o.y); r.lineTo(o.x - u * 0.26, o.y - u * 0.2); r.lineTo(o.x - u * 0.06, o.y - u * 0.34);
  r.lineTo(o.x + u * 0.18, o.y - u * 0.26); r.lineTo(o.x + u * 0.3, o.y - u * 0.04); r.quadraticCurveTo(o.x, o.y + u * 0.06, o.x - u * 0.3, o.y); r.closePath();
  ink(r, side(c, o.x - u * 0.3, o.x + u * 0.3), w);
  dPath(polyPath([O(o.x - u * 0.22, o.y - u * 0.19), O(o.x - u * 0.06, o.y - u * 0.3), O(o.x + u * 0.14, o.y - u * 0.23), O(o.x - u * 0.02, o.y - u * 0.15)]), light(c, 0.3));
  dLine(shadeOf(c), O(o.x + u * 0.05, o.y - u * 0.15), O(o.x + u * 0.12, o.y - u * 0.02), w * 0.6, 'round');
  if (snow) inkOval(WHITE, O(o.x - u * 0.2, o.y - u * 0.37), u * 0.34, u * 0.13, w * 0.6);
}
function roundTree(o, u, pal, sway, w, seed) {
  const trunk = light(pal.trunk, 0.15);
  inkRound(side(trunk, o.x - u * 0.07, o.x + u * 0.07), O(o.x - u * 0.07, o.y - u * 0.5), u * 0.14, u * 0.5, u * 0.04, w);
  const c = O(o.x + sway, o.y - u * 0.74), leaf = light(pal.leaf, 0.08);
  const blobs = [[-0.2, 0.06, 0.22], [0.2, 0.06, 0.22], [0, -0.14, 0.26], [0, 0.1, 0.24]];
  for (const [bx, by, br] of blobs) dCircle(INK, u * br + w / 2, O(c.x + bx * u, c.y + by * u));
  for (const [bx, by, br] of blobs) dCircle(shadeOf(leaf), u * br, O(c.x + bx * u, c.y + by * u));
  for (const [bx, by, br] of blobs) dCircle(leaf, u * br * 0.86, O(c.x + bx * u - u * br * 0.12, c.y + by * u - u * br * 0.12));
  dCircle(light(leaf, 0.22), u * 0.13, O(c.x - u * 0.06, c.y - u * 0.2));
  dCircle(A(WHITE, 0.45), u * 0.045, O(c.x - u * 0.1, c.y - u * 0.26));
  if (((seed % 3) + 3) % 3 === 0) for (let i = 0; i <= 2; i++) inkCircle(C(0xFFFF5252), u * 0.035, O(c.x + (i - 1) * u * 0.15, c.y + u * (0.05 + (i % 2) * 0.08)), w * 0.6);
}
function pine(o, u, pal, sway, snow, w) {
  inkRound(light(pal.trunk, 0.1), O(o.x - u * 0.06, o.y - u * 0.28), u * 0.12, u * 0.28, u * 0.03, w);
  const leaf = light(pal.leaf, 0.05);
  for (let i = 0; i <= 2; i++) {
    const base = o.y - u * (0.22 + i * 0.27), hw = u * (0.4 - i * 0.09), top = base - u * 0.46, sx = sway * (i + 1) * 0.6;
    const tri = new Path2D();
    tri.moveTo(o.x - hw + sx * 0.3, base); tri.quadraticCurveTo(o.x + sx * 0.3, base + u * 0.08, o.x + hw + sx * 0.3, base);
    tri.lineTo(o.x + sx, top); tri.closePath();
    ink(tri, side(leaf, o.x - hw, o.x + hw), w);
    if (snow) {
      const cap = new Path2D();
      cap.moveTo(o.x - hw * 0.5 + sx * 0.6, base - u * 0.2); cap.lineTo(o.x + sx, top); cap.lineTo(o.x + hw * 0.5 + sx * 0.6, base - u * 0.2);
      cap.quadraticCurveTo(o.x + sx * 0.6, base - u * 0.14, o.x - hw * 0.5 + sx * 0.6, base - u * 0.2); cap.closePath();
      dPath(cap, WHITE);
    } else dLine(A(WHITE, 0.3), O(o.x - hw * 0.5, base - u * 0.06), O(o.x + sx - u * 0.03, top + u * 0.1), w * 0.6, 'round');
  }
}
function deadTree(o, u, sway, w) {
  const c = C(0xFF4A3A44);
  inkLine(c, o, O(o.x + sway, o.y - u * 0.9), u * 0.1, w);
  inkLine(c, O(o.x + sway * 0.5, o.y - u * 0.5), O(o.x - u * 0.3 + sway, o.y - u * 0.8), u * 0.055, w);
  inkLine(c, O(o.x + sway * 0.7, o.y - u * 0.65), O(o.x + u * 0.28 + sway, o.y - u * 1.0), u * 0.055, w);
  inkLine(c, O(o.x - u * 0.3 + sway, o.y - u * 0.8), O(o.x - u * 0.38 + sway, o.y - u * 1.0), u * 0.035, w);
  dLine(light(c, 0.25), O(o.x - u * 0.02, o.y - u * 0.05), O(o.x - u * 0.02 + sway, o.y - u * 0.8), w * 0.6, 'round');
}

/* ---------- castelo ---------- */
const CASTLE_STONE = C(0xFFE3D5B8), ROYAL = C(0xFF3A63C9), GOLD = C(0xFFFFC233);
function flag(px, top, u, w, now, ph, c, len = 0.5) {
  inkLine(C(0xFF6D4C33), O(px, top + u * 0.5), O(px, top), u * 0.04, w * 0.7);
  inkCircle(GOLD, u * 0.05, O(px, top - u * 0.02), w * 0.6);
  const wave = Math.sin(now * 5 + ph) * u * 0.05;
  const fl = new Path2D();
  fl.moveTo(px, top + u * 0.04);
  fl.quadraticCurveTo(px + u * len * 0.5, top + u * 0.04 + wave, px + u * len, top + u * 0.1);
  fl.lineTo(px + u * len * 0.82, top + u * 0.19);
  fl.lineTo(px + u * len, top + u * 0.28);
  fl.quadraticCurveTo(px + u * len * 0.5, top + u * 0.3 - wave, px, top + u * 0.3); fl.closePath();
  ink(fl, vert(c, top, top + u * 0.3), w * 0.7);
  dLine(GOLD, O(px + u * 0.02, top + u * 0.27), O(px + u * len * 0.5, top + u * 0.28 - wave * 0.6), w * 0.5);
}
function merlons(l, r, y, n, u, w, c) {
  const step = (r - l) / n;
  for (let i = 0; i < n; i++) {
    const bx = l + i * step + step * 0.12;
    inkRound(vert(c, y - u * 0.2, y), O(bx, y - u * 0.2), step * 0.76, u * 0.22, u * 0.04, w);
    dRect(A(WHITE, 0.3), O(bx + step * 0.1, y - u * 0.18), step * 0.56, u * 0.035);
  }
}
function drawCastle(v, x, y, now) {
  const u = v.d(1, y), o = v.o(x, y), w = u * 0.05, stone = CASTLE_STONE;
  dOval(A(BLACK, 0.32), O(o.x - u * 1.85, o.y - u * 0.28), u * 3.7, u * 0.64);
  const kb = o.y - u * 0.8, kTop = kb - u * 1.35;
  inkRound(side(dark(stone, 0.06), o.x - u * 0.6, o.x + u * 0.6), O(o.x - u * 0.6, kTop), u * 1.2, kb - kTop + u * 0.1, u * 0.05, w);
  for (let row = 0; row <= 3; row++) dLine(A(shadeOf(stone), 0.5), O(o.x - u * 0.6, kTop + u * (0.3 + row * 0.3)), O(o.x + u * 0.6, kTop + u * (0.3 + row * 0.3)), w * 0.45);
  for (const sx of [-0.25, 0.25]) {
    const wx = o.x + sx * u, gl = 0.75 + 0.25 * Math.sin(now * 3 + sx * 4);
    inkRound(C(0xFF3A2416), O(wx - u * 0.09, kTop + u * 0.35), u * 0.18, u * 0.3, u * 0.09, w * 0.8);
    dRRect(A(C(0xFFFFC75A), gl), O(wx - u * 0.06, kTop + u * 0.39), u * 0.12, u * 0.24, u * 0.06);
  }
  inkRound(vert(GOLD, kTop - u * 0.1, kTop + u * 0.06), O(o.x - u * 0.7, kTop - u * 0.1), u * 1.4, u * 0.16, u * 0.05, w);
  inkCone(o.x, kTop - u * 0.08, kTop - u * 1.15, u * 0.74, ROYAL, w);
  inkCircle(rgrad([WHITE, GOLD, dark(GOLD, 0.3)], O(o.x - u * 0.03, kTop - u * 1.2), u * 0.1), u * 0.08, O(o.x, kTop - u * 1.17), w * 0.7);
  flag(o.x, kTop - u * 1.75, u * 1.1, w, now, 0, C(0xFFE53935), 0.6);
  for (const sx of [-1.5, 1.5]) {
    const tx = o.x + sx * u, rw = u * 0.42, top = o.y - u * 1.75;
    inkCylinder(tx, o.y + u * 0.02, top, rw, stone, w, 5);
    const gl = 0.7 + 0.3 * Math.sin(now * 3 + sx);
    inkRound(C(0xFF3A2416), O(tx - u * 0.08, o.y - u * 1.35), u * 0.16, u * 0.28, u * 0.08, w * 0.8);
    dRRect(A(C(0xFFFFC75A), gl), O(tx - u * 0.05, o.y - u * 1.31), u * 0.1, u * 0.21, u * 0.05);
    inkRound(vert(light(stone, 0.1), top - u * 0.12, top + u * 0.1), O(tx - rw * 1.12, top - u * 0.1), rw * 2.24, u * 0.2, u * 0.05, w);
    merlons(tx - rw * 1.12, tx + rw * 1.12, top - u * 0.08, 4, u, w, light(stone, 0.1));
    inkCone(tx, top - u * 0.2, top - u * 1.15, rw * 1.05, ROYAL, w);
    inkRound(GOLD, O(tx - rw * 1.05, top - u * 0.27), rw * 2.1, u * 0.08, u * 0.04, w * 0.7);
    flag(tx, top - u * 1.6, u, w, now, sx, light(ROYAL, 0.1));
  }
  const wl = o.x - u * 1.2, wr = o.x + u * 1.2, wt = o.y - u * 0.95;
  inkRound(dark(shadeOf(stone), 0.1), O(wl, wt), wr - wl, o.y - wt, u * 0.05, w);
  for (let row = 0; row <= 2; row++) {
    const n = 6, bw = (wr - wl) / n, off = row % 2 === 0 ? 0 : bw * 0.5;
    for (let col = -1; col < n; col++) {
      const l = Math.max(wl + col * bw + off, wl + u * 0.03), r = Math.min(wl + (col + 1) * bw + off, wr - u * 0.03);
      if (r - l < u * 0.08) continue;
      const tt = wt + u * 0.04 + row * u * 0.3;
      const tone = dark(stone, (((row * 7 + col * 3 + 9) % 4 + 4) % 4) * 0.045);
      dRRect(vert(tone, tt, tt + u * 0.26), O(l + u * 0.02, tt), r - l - u * 0.04, u * 0.26, u * 0.06);
      dRRect(A(WHITE, 0.25), O(l + u * 0.06, tt + u * 0.03), (r - l) * 0.5, u * 0.04, u * 0.02);
    }
  }
  merlons(wl, wr, wt + u * 0.02, 7, u, w, stone);
  const gw = u * 0.34, gt = o.y - u * 0.78;
  const gate = new Path2D();
  gate.moveTo(o.x - gw, o.y); gate.lineTo(o.x - gw, gt + gw);
  arcTo(gate, o.x - gw, gt, o.x + gw, gt + gw * 2, 180, 180);
  gate.lineTo(o.x + gw, o.y); gate.closePath();
  dPathS(gate, INK, w * 3.4, 'butt', 'round');
  dPathS(gate, GOLD, w * 2, 'butt', 'round');
  dPath(gate, vert(C(0xFF8A5A33), gt, o.y));
  for (let i = 1; i <= 3; i++) dLine(C(0xFF5A3720), O(o.x - gw + i * gw * 0.5, gt + u * 0.06), O(o.x - gw + i * gw * 0.5, o.y), w * 0.6);
  for (let row = 0; row <= 1; row++) dLine(C(0xFF3B3B44), O(o.x - gw, gt + u * (0.32 + row * 0.26)), O(o.x + gw, gt + u * (0.32 + row * 0.26)), w * 1.1);
  for (let row = 0; row <= 1; row++) for (let i = 0; i <= 2; i++) dCircle(GOLD, w * 0.6, O(o.x - gw * 0.5 + i * gw * 0.5, gt + u * (0.32 + row * 0.26)));
  const sy = wt + u * 0.02;
  const shield = new Path2D();
  shield.moveTo(o.x - u * 0.16, sy - u * 0.1); shield.lineTo(o.x + u * 0.16, sy - u * 0.1); shield.lineTo(o.x + u * 0.16, sy + u * 0.06);
  shield.quadraticCurveTo(o.x + u * 0.14, sy + u * 0.2, o.x, sy + u * 0.26); shield.quadraticCurveTo(o.x - u * 0.14, sy + u * 0.2, o.x - u * 0.16, sy + u * 0.06); shield.closePath();
  ink(shield, vert(ROYAL, sy - u * 0.1, sy + u * 0.26), w);
  dPath(polyPath([O(o.x - u * 0.09, sy + u * 0.08), O(o.x - u * 0.1, sy - u * 0.04), O(o.x - u * 0.045, sy + u * 0.02), O(o.x, sy - u * 0.06),
    O(o.x + u * 0.045, sy + u * 0.02), O(o.x + u * 0.1, sy - u * 0.04), O(o.x + u * 0.09, sy + u * 0.08)]), GOLD);
}

/* ---------- torres ---------- */
function drawTower(v, t, now) {
  const x = t.pos.x, y = t.pos.y, u = v.d(1, y), o = v.o(x, y), w = u * 0.045;
  const grow = cl01(t.built / 0.35), lvl = t.level, baseH = (0.5 + 0.1 * lvl) * grow;
  const stone = C(0xFFD9CCB0), rw = u * 0.38;
  dOval(A(BLACK, 0.3), O(o.x - rw * 1.15 + u * 0.12, o.y - rw * 0.32), rw * 2.4, rw * 0.8);
  inkOval(side(dark(stone, 0.12), o.x - rw * 1.15, o.x + rw * 1.15), O(o.x - rw * 1.15, o.y - rw * 0.42), rw * 2.3, rw * 0.84, w);
  const topY = o.y - u * baseH;
  inkCylinder(o.x, o.y - rw * 0.05, topY, rw, stone, w, Math.max(1, Math.trunc(baseH / 0.16)));
  if (grow < 1) return;
  const top = O(o.x, topY), col = C(t.kind.color), recoil = t.recoil;
  switch (t.kind.id) {
    case 'ARQUEIROS': {
      const wood = C(0xFFA9743F);
      for (const s of [-0.8, 0.8]) inkLine(dark(wood, 0.2), O(o.x + rw * s, top.y - u * 0.25), O(o.x + rw * s, top.y - u * 0.7), u * 0.05, w);
      inkRound(vert(wood, top.y - u * 0.3, top.y), O(o.x - rw * 0.98, top.y - u * 0.28), rw * 1.96, u * 0.28, u * 0.04, w);
      for (let i = 1; i <= 3; i++) dLine(dark(wood, 0.3), O(o.x - rw * 0.98 + i * rw * 0.49, top.y - u * 0.26), O(o.x - rw * 0.98 + i * rw * 0.49, top.y - u * 0.02), w * 0.5);
      const ax = o.x + Math.cos(t.aim) * rw * 0.2, ay = top.y - u * 0.36;
      inkCircle(vert(C(0xFF43A047), ay - u * 0.1, ay + u * 0.1), u * 0.1, O(ax, ay), w);
      inkCircle(C(0xFFFFD2A6), u * 0.085, O(ax, ay - u * 0.16), w);
      dArc(C(0xFF2E7D32), 180, 180, true, O(ax - u * 0.095, ay - u * 0.27), u * 0.19, u * 0.17);
      const dx = Math.cos(t.aim) >= 0 ? 1 : -1;
      dCircle(INK, u * 0.016, O(ax + dx * u * 0.035, ay - u * 0.15));
      const bx = Math.cos(t.aim), by = Math.sin(t.aim) * 0.6;
      const bc = O(ax + bx * u * 0.13, ay + by * u * 0.13);
      const sa = Math.atan2(by, bx) * 180 / Math.PI - 70;
      dArc(INK, sa, 140, false, O(bc.x - u * 0.13, bc.y - u * 0.13), u * 0.26, u * 0.26, u * 0.05);
      dArc(C(0xFF8D5A2B), sa, 140, false, O(bc.x - u * 0.13, bc.y - u * 0.13), u * 0.26, u * 0.26, u * 0.025);
      inkCone(o.x, top.y - u * 0.66, top.y - u * 1.15, rw * 1.2, col, w);
      inkCircle(GOLD, u * 0.05, O(o.x, top.y - u * 1.16), w * 0.7);
      break;
    }
    case 'CANHAO': {
      const metal = C(0xFF6B7380);
      inkRound(vert(metal, top.y - u * 0.22, top.y), O(o.x - rw * 1.02, top.y - u * 0.2), rw * 2.04, u * 0.22, u * 0.05, w);
      merlons(o.x - rw * 1.02, o.x + rw * 1.02, top.y - u * 0.18, 4, u * 0.8, w, light(metal, 0.1));
      dLine(GOLD, O(o.x - rw * 0.98, top.y - u * 0.04), O(o.x + rw * 0.98, top.y - u * 0.04), w * 0.8);
      const c = O(o.x, top.y - u * 0.32), ax = Math.cos(t.aim), ay = Math.sin(t.aim) * 0.55, back = recoil * u * 0.08;
      const tip = O(c.x + ax * (u * 0.44 - back), c.y + ay * (u * 0.44 - back) - u * 0.04);
      const start = O(c.x - ax * back, c.y - ay * back);
      inkLine(C(0xFF37414F), start, tip, u * 0.2, w);
      dLine(C(0xFF7D8A9C), O(start.x, start.y - u * 0.04), O(tip.x, tip.y - u * 0.04), u * 0.05, 'round');
      inkCircle(GOLD, u * 0.1, O(start.x + (tip.x - start.x) * 0.8, start.y + (tip.y - start.y) * 0.8), w * 0.6);
      inkCircle(C(0xFF15151C), u * 0.065, tip, w * 0.6);
      inkCircle(rgrad([C(0xFFB08A6E), C(0xFF5D4037)], O(c.x - u * 0.04, c.y - u * 0.04), u * 0.18), u * 0.13, c, w);
      dCircle(GOLD, u * 0.04, c);
      if (recoil > 0.6) {
        dCircle(A(C(0xFFFFE082), (recoil - 0.6) * 2.5), u * 0.2, tip);
        dCircle(A(C(0xFFFF8F00), (recoil - 0.6) * 2), u * 0.13, tip);
      }
      break;
    }
    case 'MAGO': {
      const purple = C(0xFF7550B8);
      inkRound(side(purple, o.x - rw * 0.66, o.x + rw * 0.66), O(o.x - rw * 0.66, top.y - u * 0.58), rw * 1.32, u * 0.6, u * 0.05, w);
      inkRound(C(0xFF2A1840), O(o.x - u * 0.06, top.y - u * 0.46), u * 0.12, u * 0.2, u * 0.06, w * 0.7);
      dRRect(A(C(0xFFE6C3FF), 0.6 + 0.3 * Math.sin(now * 4)), O(o.x - u * 0.035, top.y - u * 0.43), u * 0.07, u * 0.15, u * 0.035);
      inkRound(GOLD, O(o.x - rw * 0.8, top.y - u * 0.62), rw * 1.6, u * 0.08, u * 0.04, w * 0.7);
      inkCone(o.x, top.y - u * 0.6, top.y - u * 1.4, rw * 0.92, col, w);
      for (let i = 0; i <= 2; i++) dCircle(C(0xFFFFF59D), u * 0.022, O(o.x - rw * 0.3 + i * rw * 0.3, top.y - u * (0.8 + (i % 2) * 0.17)));
      const fl = Math.sin(now * 2.5 + t.slot) * u * 0.06;
      const orb = O(o.x, top.y - u * 1.62 + fl), glow = 0.6 + 0.4 * Math.sin(now * 4 + t.slot);
      dCircle(A(C(0xFFCE93D8), 0.35 * glow), u * 0.32, orb);
      inkCircle(rgrad([WHITE, C(0xFFE1BEE7), C(0xFF8E24AA)], O(orb.x - u * 0.04, orb.y - u * 0.04), u * 0.14), u * 0.11, orb, w);
      dCircle(A(WHITE, 0.8), u * 0.03, O(orb.x - u * 0.04, orb.y - u * 0.04));
      for (let i = 0; i <= 3; i++) {
        const a = now * 1.5 + i * 1.57;
        inkCircle(C(0xFFF3D9FF), u * 0.025, O(orb.x + Math.cos(a) * u * 0.24, orb.y + Math.sin(a) * u * 0.09), w * 0.5);
      }
      break;
    }
    case 'GELO': {
      const glow = 0.5 + 0.5 * Math.sin(now * 2 + t.slot);
      dOval(A(C(0xFFB3E5FC), 0.3 + 0.15 * glow), O(o.x - rw * 1.3, top.y - rw * 0.5), rw * 2.6, rw);
      const crystal = (cx, hgt, cw, lean) => {
        const b = O(cx, top.y), tp = O(cx + lean * u, top.y - hgt * u);
        const p = polyPath([O(b.x - cw * u, b.y), O(tp.x - cw * u * 0.7, tp.y + cw * u * 1.3), tp, O(tp.x + cw * u * 0.7, tp.y + cw * u * 1.3), O(b.x + cw * u, b.y)]);
        ink(p, side(light(col, 0.15), b.x - cw * u, b.x + cw * u), w);
        dPath(polyPath([O(b.x - cw * u * 0.2, b.y), tp, O(tp.x - cw * u * 0.7, tp.y + cw * u * 1.3), O(b.x - cw * u, b.y)]), A(WHITE, 0.35));
      };
      crystal(o.x - rw * 0.5, 0.58 + lvl * 0.05, 0.09, -0.09);
      crystal(o.x + rw * 0.55, 0.52 + lvl * 0.05, 0.08, 0.1);
      crystal(o.x, 0.9 + lvl * 0.08, 0.13, 0);
      const sp = (now * 1.3 + t.slot) % 1;
      dCircle(A(WHITE, 1 - sp), u * 0.03, O(o.x + rw * 0.3, top.y - u * (0.3 + sp * 0.6)));
      break;
    }
  }
  if (lvl >= 2) {
    const fx = o.x + rw * 0.95;
    inkLine(C(0xFF6D4C33), O(fx, topY), O(fx, topY - u * 0.55), u * 0.03, w * 0.6);
    const wv = Math.sin(now * 5 + t.slot) * u * 0.03;
    ink(polyPath([O(fx, topY - u * 0.55), O(fx + u * 0.24, topY - u * 0.49 + wv), O(fx, topY - u * 0.4)]), light(col, 0.1), w * 0.6);
  }
  if (lvl >= 3) inkRound(GOLD, O(o.x - rw, topY + u * 0.04), rw * 2, u * 0.06, u * 0.03, w * 0.6);
  if (lvl >= 4) {
    const gg = 0.6 + 0.4 * Math.sin(now * 5);
    dCircle(A(C(0xFFFFEB3B), 0.45 * gg), u * 0.12, O(o.x, topY + u * 0.22));
    inkCircle(C(0xFFFFF59D), u * 0.045, O(o.x, topY + u * 0.22), w * 0.6);
  }
  if (t.flash > 0) dCircleS(A(C(0xFFFFF59D), cl01(t.flash)), u * 0.7, O(o.x, topY - u * 0.3), u * 0.06);
}

/** ícone de torre num canvas pequeno (botões) */
function drawTowerIcon(cv, k, level = 1) {
  const ctx = cv.getContext('2d'), prev = g;
  setCtx(ctx);
  ctx.clearRect(0, 0, cv.width, cv.height);
  const s = Math.min(cv.width, cv.height) / 1.9;
  const v = new View(s, cv.width / 2, cv.height * 0.92 - s * (VA + VB));
  drawTower(v, { slot: 0, kind: k, pos: { x: 4.5, y: 1 }, level, aim: 0.3, built: 1, recoil: 0, flash: 0 }, 0);
  setCtx(prev);
}

/* ---------- tiros e efeitos ---------- */
function drawShot(v, s, now) {
  const total = Math.max(0.5, Math.hypot(s.tx - s.sx, s.ty - s.sy) + 0.01);
  const f = cl01(s.travelled / total);
  const arc = s.kind.id === 'CANHAO' ? 1.4 : s.kind.id === 'ARQUEIROS' ? 0.5 : 0.2;
  const z = 0.8 * (1 - f) + 0.3 + Math.sin(f * Math.PI) * arc;
  const o = v.o(s.x, s.y, s.hostile ? 0.9 : z), u = v.d(1, s.y);
  if (s.hostile) { dCircle(A(C(0xFFFF6D00), 0.5), u * 0.2, o); dCircle(C(0xFFFFE082), u * 0.09, o); return; }
  switch (s.kind.id) {
    case 'ARQUEIROS': {
      const dx = s.tx - s.x, dy = s.ty - s.y, l = Math.max(0.001, Math.hypot(dx, dy));
      const back = v.o(s.x - dx / l * 0.28, s.y - dy / l * 0.28, z + 0.03);
      dLine(C(0xFF6D4C33), back, o, u * 0.03, 'round');
      dCircle(C(0xFFE0E0E0), u * 0.03, o);
      dCircle(A(WHITE, 0.8), u * 0.025, back);
      break;
    }
    case 'CANHAO':
      dOval(A(BLACK, 0.25), O(v.x(s.x, s.y) - u * 0.08, v.y(s.y) - u * 0.03), u * 0.16, u * 0.06);
      dCircle(rgrad([C(0xFF757575), C(0xFF111111)], O(o.x - u * 0.03, o.y - u * 0.03), u * 0.12), u * 0.09, o);
      break;
    case 'MAGO':
      dCircle(A(C(0xFFCE93D8), 0.45), u * 0.17, o);
      dCircle(C(0xFFF3E5F5), u * 0.07, o);
      break;
    case 'GELO': {
      const sp = now * 10, pts = [];
      for (let i = 0; i <= 3; i++) pts.push(O(o.x + Math.cos(sp + i * 1.57) * u * 0.1, o.y + Math.sin(sp + i * 1.57) * u * 0.1));
      dCircle(A(C(0xFF81D4FA), 0.4), u * 0.15, o);
      dPath(polyPath(pts), WHITE);
    }
  }
}
function drawBolt(v, b) {
  const r = new Rng(b.seed), a = cl01(1 - b.t / 0.25), n = 7, pts = [];
  for (let i = 0; i <= n; i++) {
    const f = i / n, inner = i >= 1 && i < n;
    const x = b.x1 + (b.x2 - b.x1) * f + (inner ? (r.float() - 0.5) * 0.3 : 0);
    const y = b.y1 + (b.y2 - b.y1) * f + (inner ? (r.float() - 0.5) * 0.3 : 0);
    pts.push(v.o(x, y, 0.45));
  }
  const path = polyPath(pts, false);
  dPathS(path, A(C(0xFFFFF176), 0.4 * a), 10, 'round', 'round');
  dPathS(path, A(WHITE, a), 3, 'round', 'round');
}
function drawBlast(v, b) {
  const k = cl01(b.t / 0.4), r = b.r * (0.35 + 0.65 * k), o = v.o(b.x, b.y), rx = v.d(r, b.y), ry = rx * 0.55;
  dOval(A(C(b.color), 0.4 * (1 - k)), O(o.x - rx, o.y - ry), rx * 2, ry * 2);
  dOvalS(A(C(b.color), 0.9 * (1 - k)), O(o.x - rx, o.y - ry), rx * 2, ry * 2, v.d(0.06, b.y));
}
function drawParticle(v, p, now) {
  const k = cl01(p.t / p.life), o = v.o(p.x, p.y, p.z), u = v.d(1, p.y), c = C(p.color);
  switch (p.type) {
    case 'SPARK': dCircle(A(c, 1 - k), u * p.size * 0.6, o); break;
    case 'DUST': dCircle(A(c, 0.45 * (1 - k)), u * p.size * (1 + k * 2), o); break;
    case 'SMOKE': dCircle(A(c, 0.5 * (1 - k)), u * p.size * (1.2 + k * 3), o); break;
    case 'FIRE': dCircle(A(lerpC(C(0xFFFFF176), c, Math.min(1, k * 2)), 0.9 * (1 - k)), u * p.size * (1.3 - k * 0.8), o); break;
    case 'ICE': { const s = u * p.size * 0.8; dPath(polyPath([O(o.x, o.y - s), O(o.x + s * 0.6, o.y), O(o.x, o.y + s), O(o.x - s * 0.6, o.y)]), A(c, 1 - k)); break; }
    case 'MAGIC': dCircle(A(c, 0.35 * (1 - k)), u * p.size * 2, o); dCircle(A(WHITE, 1 - k), u * p.size * 0.6, o); break;
    case 'COIN': {
      const w = Math.abs(Math.cos(p.t * 14));
      dOval(A(C(0xFFFFC107), 1 - k * 0.5), O(o.x - u * p.size * w, o.y - u * p.size), u * p.size * 2 * w + 1, u * p.size * 2);
      dOval(C(0xFFFFF59D), O(o.x - u * p.size * w * 0.5, o.y - u * p.size * 0.6), u * p.size * w + 1, u * p.size * 0.6);
      break;
    }
    case 'HEAL': {
      const s = u * p.size;
      dLine(A(c, 1 - k), O(o.x - s, o.y), O(o.x + s, o.y), s * 0.6);
      dLine(A(c, 1 - k), O(o.x, o.y - s), O(o.x, o.y + s), s * 0.6);
    }
  }
}
function drawWeather(v, sc, now) {
  const th = sc.def.theme, n = th === 'NEVE' ? 70 : th === 'SOMBRIO' ? 40 : 26, seeds = sc.weather;
  const md = (a, b) => ((a % b) + b) % b;
  for (let i = 0; i < Math.min(n, seeds.length); i++) {
    const [speed, x0, ph, sz] = seeds[i];
    if (th === 'NEVE') {
      const y = md(ph + now * speed * 0.08, 1) * 16, x = md(x0 + Math.sin(now * 0.8 + i) * 0.3 + 9, 9);
      dCircle(A(WHITE, 0.85), v.d(0.03 + sz * 0.03, y), v.o(x, y, 0.8));
    } else if (th === 'SOMBRIO') {
      const y = 16 - md(ph + now * speed * 0.06, 1) * 16, x = md(x0 + Math.sin(now + i) * 0.2 + 9, 9), a = 0.5 + 0.5 * Math.sin(now * 4 + i);
      dCircle(A(C(0xFFFF7043), 0.7 * a), v.d(0.025, y), v.o(x, y, 0.5));
    } else if (th === 'DESERTO') {
      const x = md(ph + now * speed * 0.12, 1) * 11 - 1, y = (x0 / 9) * 16;
      dLine(A(C(0xFFFFE0B2), 0.5), v.o(x, y, 0.3), v.o(x - 0.4, y, 0.3), 2, 'round');
    } else if (th === 'FLORESTA') {
      const y = md(ph + now * speed * 0.05, 1) * 16, x = md(x0 + Math.sin(now * 0.7 + i) * 0.5 + 9, 9), rot = now * 2 + i;
      const o = v.o(x, y, 1), s = v.d(0.06, y), cc = Math.abs(Math.cos(rot));
      dOval(A(C(0xFF8BC34A), 0.8), O(o.x - s * cc, o.y - s * 0.5), s * 2 * cc + 1, s);
    } else {
      const y = md(ph + now * speed * 0.03, 1) * 16, x = md(x0 + Math.sin(now * 0.5 + i) * 0.6 + 9, 9);
      dCircle(A(C(0xFFFFF9C4), 0.5 + 0.3 * Math.sin(now * 3 + i)), v.d(0.025, y), v.o(x, y, 1.2));
    }
  }
}
function drawDamage(v, t) {
  const crit = t.kind === 2, life = 1.1;
  const a = t.t < life * 0.65 ? 1 : cl01(1 - (t.t - life * 0.65) / (life * 0.35));
  const slam = t.t < 0.1 ? 1.9 - t.t / 0.1 * 0.9 : 1;
  const wy = clamp(t.y, 0, 16);
  const size = v.d(crit ? 0.62 : 0.4, wy) * slam;
  const q = 1 - Math.min(1, t.t / 0.3);
  const hop = v.d(0.5, wy) * (1 - q * q);
  const o = v.o(t.x, wy, 0.95), y = o.y - hop;
  const stroke = crit ? [120, 10, 0, a] : [20, 10, 30, a * 230 / 255];
  dText(t.text, o.x, y, size, A(C(t.color), a), stroke, size * (crit ? 0.22 : 0.17), true);
  if (crit && t.t < 0.5) dText('CRÍTICO', o.x, y - size * 0.85, size * 0.38, A(WHITE, a), stroke, size * 0.08, true);
}
function drawImpact(v, i) {
  const k = cl01(i.t / 0.22), u = v.d(1, i.y), c = v.o(i.x, i.y, 0.45), r = new Rng(i.seed);
  const base = r.float() * 6.283, L = u * (i.crit ? 0.95 : 0.6) * (0.45 + 0.55 * k), a = 1 - k;
  const glow = i.crit ? C(0xFFFFAB00) : C(0xFFFFF59D);
  dCircle(rgrad([A(WHITE, 0.85 * a), A(glow, 0)], c, L * 0.7), L * 0.7, c);
  for (let j = 0; j < 8; j++) {
    const ang = base + j * 0.785 + (r.float() - 0.5) * 0.3;
    const len = L * (j % 2 === 0 ? 1 : 0.5) * (0.8 + r.float() * 0.4), w = len * 0.09;
    const dx = Math.cos(ang), dy = Math.sin(ang);
    const tip = O(c.x + dx * len, c.y + dy * len * 0.8), sd = O(-dy * w, dx * w);
    dPath(polyPath([O(c.x + sd.x, c.y + sd.y), tip, O(c.x - sd.x, c.y - sd.y)]), A(glow, 0.7 * a));
    dPath(polyPath([O(c.x + sd.x * 0.4, c.y + sd.y * 0.4), tip, O(c.x - sd.x * 0.4, c.y - sd.y * 0.4)]), A(WHITE, a));
  }
  dCircleS(A(WHITE, 0.8 * a), L * (0.3 + k * 0.7), c, u * 0.03 * a + 0.5);
}
function drawLightRays(sc, now, w, h) {
  const col = sc.def.theme === 'SOMBRIO' ? C(0xFFFF8A65) : C(0xFFFFF8E1);
  for (let i = 0; i < 4; i++) {
    const a = Math.max(0, 0.045 + 0.03 * Math.sin(now * 0.4 + i * 1.7));
    const x0 = w * (-0.3 + i * 0.32) + Math.sin(now * 0.15 + i) * w * 0.04, bw = w * (0.1 + 0.05 * (i % 2));
    dPath(polyPath([O(x0, 0), O(x0 + bw, 0), O(x0 + bw + h * 0.55, h), O(x0 + h * 0.55, h)]), vgrad([A(col, a), A(col, a * 0.4), TRANSP], 0, h));
  }
}
function drawSpeedLines(now, k, W, H) {
  const r = new Rng(Math.trunc(now * 24)), c = O(W / 2, H * 0.45), R = Math.max(W, H) * 0.75;
  for (let i = 0; i < 46; i++) {
    const ang = r.float() * 6.283, inner = R * (0.45 + r.float() * 0.25), dx = Math.cos(ang), dy = Math.sin(ang);
    dLine(A(WHITE, (0.12 + r.float() * 0.2) * k), O(c.x + dx * R, c.y + dy * R), O(c.x + dx * inner, c.y + dy * inner), 2 + r.float() * 5, 'round');
  }
}
function drawTexts(v, e) {
  for (const t of e.texts) {
    if (t.kind !== 0) { drawDamage(v, t); continue; }
    const life = t.big ? 2 : 1.1, a = cl01(1 - t.t / life);
    const pop = t.t < 0.12 ? 0.7 + t.t / 0.12 * 0.5 : 1.2 - Math.min(0.2, t.t - 0.12);
    const wy = clamp(t.y, 0, 16);
    const size = v.d(t.big ? 0.75 : 0.34, wy) * pop;
    const o = v.o(t.x, wy, t.big ? 0 : 0.9);
    dText(t.text, o.x, o.y, size, A(C(t.color), a), [0, 0, 0, a * 220 / 255], size * 0.16);
  }
}
function drawStrike(v, s) {
  const u = v.d(1, s.y), ground = v.o(s.x, s.y);
  if (!s.meteor) {
    if (s.t > 0.28) return;
    const a = cl01(1 - s.t / 0.28), rnd = new Rng(s.seed);
    const top = v.o(s.x + (rnd.float() - 0.5) * 0.8, s.y, 9);
    const pts = [top], n = 9;
    for (let i = 1; i < n; i++) { const k = i / n; pts.push(O(top.x + (ground.x - top.x) * k + (rnd.float() - 0.5) * u * 0.6, top.y + (ground.y - top.y) * k)); }
    pts.push(ground);
    const path = polyPath(pts, false);
    dPathS(path, A(C(0xFF82B1FF), 0.45 * a), u * 0.22, 'round', 'round');
    dPathS(path, A(WHITE, a), u * 0.07, 'round', 'round');
    dCircle(rgrad([A(WHITE, 0.9 * a), A(C(0xFF82B1FF), 0)], ground, u * 0.8), u * 0.8, ground);
    return;
  }
  if (s.hit) {
    const a = cl01(1 - (s.t - s.impact) / 0.3);
    dOval(A(C(0xFFFF6D00), 0.55 * a), O(ground.x - u * 0.45, ground.y - u * 0.16), u * 0.9, u * 0.32);
    return;
  }
  const k = cl01(s.t / s.impact), kk = k * k;
  const pos = v.o(s.x - 2.2 * (1 - kk), s.y, 8 * (1 - kk));
  const tail = v.o(s.x - 2.2 * (1 - kk) - 0.9, s.y, 8 * (1 - kk) + 3.2);
  dOval(A(BLACK, 0.3 * k), O(ground.x - u * 0.35 * k, ground.y - u * 0.12 * k), u * 0.7 * k, u * 0.24 * k);
  dLine(lgrad([C(0x00FF6D00), C(0xCCFF9100)], tail, pos), tail, pos, u * 0.3, 'round');
  dLine(lgrad([C(0x00FFE082), C(0xFFFFE082)], tail, pos), mid(tail, pos), pos, u * 0.12, 'round');
  dCircle(rgrad([C(0xFFFFF8E1), C(0xFFFF9100), C(0xFFBF360C)], pos, u * 0.26), u * 0.24, pos);
}
