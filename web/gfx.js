// Muralha do Reino — base de desenho: cores, pincéis, câmera inclinada e formas "com contorno".
'use strict';

/* ---------- cores: [r, g, b, a] com r,g,b 0..255 e a 0..1 ---------- */
const C = n => [Math.floor(n / 65536) % 256, Math.floor(n / 256) % 256, n % 256, (Math.floor(n / 16777216) % 256) / 255];
const WHITE = [255, 255, 255, 1], BLACK = [0, 0, 0, 1], TRANSP = [0, 0, 0, 0];
const cl01 = v => (v < 0 ? 0 : v > 1 ? 1 : v);
const lerpC = (a, b, t) => { t = cl01(t); return [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, a[3] + (b[3] - a[3]) * t]; };
const light = (c, t) => lerpC(c, WHITE, t);
const dark = (c, t) => lerpC(c, BLACK, t);
/** cor com alfa trocado */
const A = (c, a) => [c[0], c[1], c[2], cl01(a)];
/** cor com alfa multiplicado */
const AM = (c, a) => [c[0], c[1], c[2], cl01(c[3] * a)];
const SHADE_TINT = C(0xFF3A2380);
const shadeOf = c => lerpC(dark(c, 0.28), A(SHADE_TINT, c[3]), 0.22);
const css = c => `rgba(${c[0] | 0},${c[1] | 0},${c[2] | 0},${c[3]})`;
const INK = C(0xFF1C1230);

/* ---------- pincéis (degradês) ---------- */
const vgrad = (cols, t, b) => ({ k: 'l', x0: 0, y0: t, x1: 0, y1: b, cols });
const hgrad = (cols, l, r) => ({ k: 'l', x0: l, y0: 0, x1: r, y1: 0, cols });
const lgrad = (cols, a, b) => ({ k: 'l', x0: a.x, y0: a.y, x1: b.x, y1: b.y, cols });
const rgrad = (cols, c, r) => ({ k: 'r', x: c.x, y: c.y, r: Math.max(0.01, r), cols });

let g = null; // contexto 2D atual
function setCtx(ctx) { g = ctx; }
function paint(p) {
  if (Array.isArray(p)) return css(p);
  let gr;
  if (p.k === 'l') {
    if (p.x0 === p.x1 && p.y0 === p.y1) return css(p.cols[p.cols.length - 1]);
    gr = g.createLinearGradient(p.x0, p.y0, p.x1, p.y1);
  } else gr = g.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r);
  const n = p.cols.length - 1;
  p.cols.forEach((c, i) => gr.addColorStop(n ? i / n : 0, css(c)));
  return gr;
}

/* ---------- formas (mesma ideia do DrawScope do Compose) ---------- */
const O = (x, y) => ({ x, y });
const TAU = Math.PI * 2;
function dCircle(p, r, c) { if (r <= 0) return; g.fillStyle = paint(p); g.beginPath(); g.arc(c.x, c.y, r, 0, TAU); g.fill(); }
function dCircleS(p, r, c, w) { if (r <= 0) return; g.strokeStyle = paint(p); g.lineWidth = w; g.beginPath(); g.arc(c.x, c.y, r, 0, TAU); g.stroke(); }
function dOval(p, tl, w, h) { if (w <= 0 || h <= 0) return; g.fillStyle = paint(p); g.beginPath(); g.ellipse(tl.x + w / 2, tl.y + h / 2, w / 2, h / 2, 0, 0, TAU); g.fill(); }
function dOvalS(p, tl, w, h, sw) { if (w <= 0 || h <= 0) return; g.strokeStyle = paint(p); g.lineWidth = sw; g.beginPath(); g.ellipse(tl.x + w / 2, tl.y + h / 2, w / 2, h / 2, 0, 0, TAU); g.stroke(); }
function dLine(p, a, b, w, cap = 'butt') { g.strokeStyle = paint(p); g.lineWidth = Math.max(0.01, w); g.lineCap = cap; g.beginPath(); g.moveTo(a.x, a.y); g.lineTo(b.x, b.y); g.stroke(); }
function dPath(path, p) { g.fillStyle = paint(p); g.fill(path); }
function dPathS(path, p, w, cap = 'butt', join = 'miter') { g.strokeStyle = paint(p); g.lineWidth = w; g.lineCap = cap; g.lineJoin = join; g.stroke(path); g.lineJoin = 'miter'; }
function dRect(p, tl, w, h) { g.fillStyle = paint(p); g.fillRect(tl.x, tl.y, w, h); }
function dRRect(p, tl, w, h, r) {
  if (w <= 0 || h <= 0) return;
  g.fillStyle = paint(p); g.beginPath();
  r = Math.max(0, Math.min(r, w / 2, h / 2));
  g.roundRect ? g.roundRect(tl.x, tl.y, w, h, r) : g.rect(tl.x, tl.y, w, h);
  g.fill();
}
/** arco em graus (0 = direita, positivo = horário), como drawArc do Compose */
function dArc(p, start, sweep, useCenter, tl, w, h, strokeW = 0, cap = 'butt') {
  if (w <= 0 || h <= 0) return;
  const cx = tl.x + w / 2, cy = tl.y + h / 2, a0 = start * Math.PI / 180, a1 = (start + sweep) * Math.PI / 180;
  g.beginPath();
  if (useCenter) g.moveTo(cx, cy);
  g.ellipse(cx, cy, w / 2, h / 2, 0, a0, a1, sweep < 0);
  if (useCenter) g.closePath();
  if (strokeW > 0) { g.strokeStyle = paint(p); g.lineWidth = strokeW; g.lineCap = cap; g.stroke(); } else { g.fillStyle = paint(p); g.fill(); }
}
function clip(path, fn) { g.save(); g.clip(path); fn(); g.restore(); }

/** Path2D com os nomes do Compose */
function PathB() { return new Path2D(); }
/** arcTo(Rect, início, varredura) do Compose: liga com linha ao começo do arco */
function arcTo(path, l, t, r, b, start, sweep) {
  const a0 = start * Math.PI / 180, a1 = (start + sweep) * Math.PI / 180;
  path.ellipse((l + r) / 2, (t + b) / 2, Math.abs(r - l) / 2, Math.abs(b - t) / 2, 0, a0, a1, sweep < 0);
}
function polyPath(pts, close = true) {
  const p = new Path2D();
  pts.forEach((q, i) => (i ? p.lineTo(q.x, q.y) : p.moveTo(q.x, q.y)));
  if (close) p.closePath();
  return p;
}

/* ---------- câmera inclinada ---------- */
const VA = 0.86, VB = (1 - VA) / 16, KMAX = VA + 2 * VB * 16;
class View {
  constructor(s, cx, oy) { this.s = s; this.cx = cx; this.oy = oy; }
  k(wy) { return VA + 2 * VB * wy; }
  x(wx, wy) { return this.cx + (wx - 9 / 2) * this.s * this.k(wy); }
  y(wy, z = 0) { return this.oy + this.s * (VA * wy + VB * wy * wy) - z * this.s * this.k(wy); }
  o(wx, wy, z = 0) { return { x: this.x(wx, wy), y: this.y(wy, z) }; }
  d(w, wy) { return w * this.s * this.k(wy); }
  toWorldY(py) { const v = (py - this.oy) / this.s; return (-VA + Math.sqrt(VA * VA + 4 * VB * v)) / (2 * VB); }
  toWorldX(px, wy) { return 9 / 2 + (px - this.cx) / (this.s * this.k(wy)); }
  static fit(w, h, topPad = 0) {
    const s = Math.min(w / (9 * KMAX), (h - topPad) / 16);
    return new View(s, w / 2, topPad + (h - topPad - 16 * s) / 2);
  }
}

/* ---------- desenho "com contorno" ---------- */
const inkC = a => (a >= 1 ? INK : A(INK, a));
function ink(path, fill, w, a = 1) { dPathS(path, inkC(a), w, 'round', 'round'); dPath(path, fill); }
function inkCircle(fill, r, c, w, a = 1) { dCircle(inkC(a), r + w / 2, c); dCircle(fill, r, c); }
function inkOval(fill, tl, sw, sh, w, a = 1) { dOval(inkC(a), O(tl.x - w / 2, tl.y - w / 2), sw + w, sh + w); dOval(fill, tl, sw, sh); }
function inkRound(fill, tl, sw, sh, r, w, a = 1) { dRRect(inkC(a), O(tl.x - w / 2, tl.y - w / 2), sw + w, sh + w, r + w / 2); dRRect(fill, tl, sw, sh, r); }
function inkLine(c, a0, b0, width, w, a = 1) { dLine(inkC(a), a0, b0, width + w, 'round'); dLine(c, a0, b0, width, 'round'); }
const side = (c, l, r) => hgrad([light(c, 0.28), c, c, shadeOf(c)], l, r);
const vert = (c, t, b) => vgrad([light(c, 0.25), c, shadeOf(c)], t, b);

function inkCylinder(cx, bot, top, rw, c, w, rows = 0) {
  const eh = rw * 0.36;
  const p = new Path2D();
  p.moveTo(cx - rw, top); p.lineTo(cx - rw, bot);
  arcTo(p, cx - rw, bot - eh, cx + rw, bot + eh, 180, -180);
  p.lineTo(cx + rw, top);
  arcTo(p, cx - rw, top - eh, cx + rw, top + eh, 0, -180);
  p.closePath();
  ink(p, side(c, cx - rw, cx + rw), w);
  if (rows > 0) {
    const seam = A(shadeOf(c), 0.55);
    const step = (bot - top) / rows;
    for (let i = 1; i < rows + 1; i++) {
      const yy = top + i * step - step * 0.05;
      dArc(seam, 0, 180, false, O(cx - rw, yy - eh), rw * 2, eh * 2, w * 0.45);
      for (let k = 0; k <= 2; k++) {
        const f = i % 2 === 0 ? -0.55 + k * 0.55 : -0.28 + k * 0.55;
        if (f > 0.9) continue;
        const sx = cx + rw * f;
        const dy = eh * Math.sqrt(Math.max(0, 1 - f * f));
        dLine(seam, O(sx, yy + dy - step), O(sx, yy + dy), w * 0.45);
      }
    }
  }
  dRect(A(WHITE, 0.16), O(cx - rw * 0.72, top), rw * 0.2, bot - top);
  inkOval(light(c, 0.18), O(cx - rw, top - eh), rw * 2, eh * 2, w);
}

function inkCone(cx, base, apex, rw, c, w) {
  const eh = rw * 0.3;
  const p = new Path2D();
  p.moveTo(cx - rw, base); p.quadraticCurveTo(cx, base + eh * 2, cx + rw, base); p.lineTo(cx, apex); p.closePath();
  ink(p, side(c, cx - rw, cx + rw), w);
  for (let i = 1; i <= 2; i++) {
    const t = i / 3, yy = base + (apex - base) * t, hw = rw * (1 - t);
    dArc(A(shadeOf(c), 0.6), 0, 180, false, O(cx - hw, yy - eh * (1 - t)), hw * 2, eh * 2 * (1 - t), w * 0.5);
  }
  dLine(A(WHITE, 0.4), O(cx - rw * 0.55, base - (base - apex) * 0.08), O(cx - rw * 0.08, apex + (base - apex) * 0.15), w * 0.7, 'round');
}

/** texto com contorno (y = linha de base) */
function dText(text, x, y, size, fill, stroke, strokeW, italic = false) {
  g.font = `${italic ? 'italic ' : ''}900 ${size}px system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif`;
  g.textAlign = 'center'; g.textBaseline = 'alphabetic';
  if (stroke) { g.lineJoin = 'round'; g.strokeStyle = css(stroke); g.lineWidth = strokeW; g.strokeText(text, x, y); g.lineJoin = 'miter'; }
  g.fillStyle = css(fill); g.fillText(text, x, y);
}
