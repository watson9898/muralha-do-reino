// Muralha do Reino — regras do jogo (mesmos números do app Android).
'use strict';

/* ---------- sorteio com semente ---------- */
class Rng {
  constructor(seed) { this.s = (seed | 0) ^ 0x5bd1e995; for (let i = 0; i < 3; i++) this.u32(); }
  u32() {
    let t = (this.s = (this.s + 0x6D2B79F5) | 0);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return (t ^ (t >>> 14)) >>> 0;
  }
  float() { return this.u32() / 4294967296; }
  int(n) { return n === undefined ? (this.u32() | 0) : Math.floor(this.float() * n); }
  bool() { return this.float() < 0.5; }
}

const WORLD_W = 9, WORLD_H = 16, MAX_TOWER_LEVEL = 4;
const clamp = (v, a, b) => (v < a ? a : v > b ? b : v);
const hypot = Math.hypot;

/* ---------- torres, inimigos, reino ---------- */
const TOWERS = [
  { id: 'ARQUEIROS', nome: 'Arqueiros', cost: 70, range: 2.7, cooldown: 0.55, damage: 8, splash: 0, magic: false, hitsAir: true, shotSpeed: 11, color: 0xFF3E8E41 },
  { id: 'CANHAO', nome: 'Canhão', cost: 110, range: 2.3, cooldown: 1.7, damage: 28, splash: 0.95, magic: false, hitsAir: false, shotSpeed: 6.5, color: 0xFF6B6B6B },
  { id: 'MAGO', nome: 'Magos', cost: 130, range: 2.5, cooldown: 1.15, damage: 24, splash: 0, magic: true, hitsAir: true, shotSpeed: 9, color: 0xFF7B4BC9 },
  { id: 'GELO', nome: 'Gelo', cost: 90, range: 2.2, cooldown: 1.0, damage: 4, splash: 0.7, magic: true, hitsAir: true, shotSpeed: 8, color: 0xFF4FB3D9 },
];
const TK = Object.fromEntries(TOWERS.map(t => [t.id, t]));
const upgradeCostOf = (k, toLevel) => Math.trunc(k.cost * 0.75 * toLevel);
const damageAt = (k, level) => k.damage * (1 + 0.6 * (level - 1));
const rangeAt = (k, level) => k.range + 0.22 * (level - 1);

function E(id, nome, hp, speed, armor, gold, lifeCost, flying, radius, hit, color, shape, boss = false) {
  return { id, nome, hp, speed, armor, gold, lifeCost, flying, radius, hit, color, shape, boss };
}
const ENEMIES = [
  E('GOBLIN', 'Goblin', 38, 1.1, 0, 5, 1, false, 0.22, 6, 0xFF7CB342, 'HUMANOID'),
  E('LOBO', 'Lobo', 30, 1.9, 0, 5, 1, false, 0.22, 8, 0xFF8D8D8D, 'WOLF'),
  E('ORC', 'Orc', 115, 0.8, 0.3, 11, 1, false, 0.28, 14, 0xFF4E7D3A, 'HUMANOID'),
  E('MORCEGO', 'Morcego', 45, 1.35, 0, 7, 1, true, 0.22, 0, 0xFF5D4A72, 'BAT'),
  E('ESQUELETO', 'Esqueleto', 70, 1.0, 0.5, 8, 1, false, 0.24, 9, 0xFFE8E2CF, 'HUMANOID'),
  E('XAMA', 'Xamã', 90, 0.85, 0.1, 14, 1, false, 0.25, 8, 0xFF8E5BB5, 'HUMANOID'),
  E('OGRO', 'Ogro', 420, 0.55, 0.4, 28, 3, false, 0.38, 30, 0xFFB07A4F, 'HUMANOID'),
  E('OGRO_CHEFE', 'Ogro Chefe', 1500, 0.5, 0.45, 90, 8, false, 0.48, 55, 0xFF9C5B33, 'HUMANOID', true),
  E('REI_TROLL', 'Rei Troll', 2400, 0.38, 0.35, 220, 12, false, 0.55, 80, 0xFF3F6E6E, 'HUMANOID', true),
  E('GOLEM', 'Golem de Pedra', 4200, 0.33, 0.6, 260, 12, false, 0.6, 100, 0xFF8C8577, 'GOLEM', true),
  E('DRAGAO', 'Dragão Jovem', 3600, 0.5, 0.25, 300, 12, true, 0.6, 0, 0xFFC0392B, 'DRAGON', true),
  E('CAVALEIRO_SOMBRIO', 'Cavaleiro Sombrio', 5200, 0.45, 0.55, 340, 12, false, 0.5, 120, 0xFF2C2C3A, 'HUMANOID', true),
  E('LORDE_DEMONIO', 'Lorde Demônio', 7000, 0.4, 0.4, 500, 12, false, 0.65, 150, 0xFF8E1B1B, 'HUMANOID', true),
];
const EK = Object.fromEntries(ENEMIES.map(e => [e.id, e]));

const BUILDINGS = [
  { id: 'FERRARIA', nome: 'Ferraria', descricao: '+10% de dano das torres por nível', maxLevel: 5, icon: '⚒️' },
  { id: 'TORRE_MAGOS', nome: 'Torre dos Magos', descricao: 'Nível 1 libera a torre de Magos; depois +12% de dano mágico', maxLevel: 5, icon: '🔮' },
  { id: 'POCO_GELADO', nome: 'Poço Gelado', descricao: 'Nível 1 libera a torre de Gelo; depois gelo mais forte', maxLevel: 5, icon: '❄️' },
  { id: 'QUARTEL', nome: 'Quartel', descricao: 'Herói com mais vida e mais força', maxLevel: 5, icon: '🛡️' },
  { id: 'TESOURO', nome: 'Tesouro', descricao: '+35 de ouro inicial por nível', maxLevel: 5, icon: '💰' },
  { id: 'MURALHA', nome: 'Muralha', descricao: '+3 vidas por nível', maxLevel: 5, icon: '🧱' },
];
const buildingCost = toLevel => 30 + toLevel * toLevel * 25;

function bonusFrom(levels) {
  const l = i => levels[i] || 0;
  return {
    towerDamage: 1 + 0.10 * l(0),
    magicDamage: 1 + 0.12 * Math.max(0, l(1) - 1),
    mage: l(1) >= 1,
    ice: l(2) >= 1,
    iceSlow: 0.5 - 0.05 * Math.max(0, l(2) - 1),
    heroHp: 260 + 70 * l(3),
    heroPower: 1 + 0.15 * l(3),
    startGold: 240 + 35 * l(4),
    lives: 20 + 3 * l(5),
  };
}
const allows = (b, k) => (k.id === 'MAGO' ? b.mage : k.id === 'GELO' ? b.ice : true);

/* ---------- dificuldade e equipamentos ---------- */
const DIFFS = [
  { id: 'FACIL', nome: 'Fácil', hp: 0.7, speed: 0.9, count: 0.8, extraLives: 10, reward: 0.75, color: 0xFF66BB6A },
  { id: 'NORMAL', nome: 'Normal', hp: 1, speed: 1, count: 1, extraLives: 0, reward: 1, color: 0xFFE8B84A },
  { id: 'DIFICIL', nome: 'Difícil', hp: 1.25, speed: 1.05, count: 1.1, extraLives: 0, reward: 1.6, color: 0xFFEF6C00 },
  { id: 'PESADELO', nome: 'Pesadelo', hp: 1.55, speed: 1.1, count: 1.25, extraLives: 0, reward: 2.5, color: 0xFFC62828 },
];
const SLOTS = [{ id: 'ARMA', nome: 'Armas' }, { id: 'ARMADURA', nome: 'Armaduras' }, { id: 'ELMO', nome: 'Elmos' }, { id: 'CAPA', nome: 'Capas' }];

function I(id, slot, nome, cost, o = {}) {
  return Object.assign({ id, slot, nome, cost, damage: 0, speed: 1, reach: 0, hp: 0, defense: 0, effect: 'NENHUM', weapon: 'ESPADA', helm: 'NENHUM', color: 0xFFCFD8DC, trim: 0xFF6D4C33, desc: '' }, o);
}
const ITEMS = [
  I('espada_curta', 'ARMA', 'Espada Curta', 0, { damage: 16, speed: 1, desc: 'Rápida e confiável' }),
  I('espada_longa', 'ARMA', 'Espada Longa', 250, { damage: 24, speed: 1.05, reach: 0.2, weapon: 'ESPADA_LONGA', desc: 'Mais dano e alcance' }),
  I('machado', 'ARMA', 'Machado de Guerra', 450, { damage: 36, speed: 1.3, weapon: 'MACHADO', color: 0xFFB0BEC5, desc: 'Lento, mas pesado' }),
  I('lanca', 'ARMA', 'Lança', 600, { damage: 26, speed: 0.95, reach: 0.55, weapon: 'LANCA', desc: 'Acerta de longe' }),
  I('martelo', 'ARMA', 'Martelo de Guerra', 900, { damage: 52, speed: 1.45, reach: 0.1, weapon: 'MARTELO', color: 0xFF90A4AE, desc: 'Esmaga armaduras' }),
  I('lamina_fogo', 'ARMA', 'Lâmina Flamejante', 1400, { damage: 40, speed: 1, reach: 0.25, effect: 'FOGO', weapon: 'ESPADA_LONGA', color: 0xFFFF7043, trim: 0xFF4E342E, desc: 'Queima os inimigos' }),
  I('lamina_gelo', 'ARMA', 'Lâmina de Gelo', 1600, { damage: 38, speed: 0.95, reach: 0.25, effect: 'GELO', weapon: 'ESPADA_LONGA', color: 0xFF81D4FA, trim: 0xFF37474F, desc: 'Congela e deixa lento' }),
  I('martelo_raio', 'ARMA', 'Martelo do Trovão', 2400, { damage: 70, speed: 1.3, reach: 0.2, effect: 'RAIO', weapon: 'MARTELO', color: 0xFFFFF176, trim: 0xFF283593, desc: 'Raios saltam entre inimigos' }),
  I('espada_rei', 'ARMA', 'Espada do Rei', 3600, { damage: 85, speed: 0.9, reach: 0.35, effect: 'FOGO', weapon: 'ESPADA_LONGA', color: 0xFFFFD54F, trim: 0xFF8E24AA, desc: 'A lâmina lendária' }),
  I('tunica', 'ARMADURA', 'Túnica', 0, { desc: 'Roupa simples de pano', color: 0xFF1E5AA8 }),
  I('couro', 'ARMADURA', 'Couro Batido', 200, { hp: 80, defense: 0.08, color: 0xFF8D6E63, desc: 'Leve e resistente' }),
  I('malha', 'ARMADURA', 'Cota de Malha', 500, { hp: 160, defense: 0.16, color: 0xFF9EA7AD, desc: 'Anéis de aço' }),
  I('placas', 'ARMADURA', 'Armadura de Placas', 1000, { hp: 280, defense: 0.25, color: 0xFFCFD8DC, desc: 'Aço polido' }),
  I('real', 'ARMADURA', 'Armadura Real', 1800, { hp: 420, defense: 0.32, color: 0xFFE0E0E0, trim: 0xFFFFC107, desc: 'Placas com ouro' }),
  I('dragao', 'ARMADURA', 'Escamas de Dragão', 3000, { hp: 600, defense: 0.4, color: 0xFFB71C1C, trim: 0xFFFFB300, desc: 'Feita de escamas' }),
  I('sem_elmo', 'ELMO', 'Sem elmo', 0, { helm: 'NENHUM' }),
  I('capuz', 'ELMO', 'Capuz', 60, { hp: 20, helm: 'CAPUZ', color: 0xFF4E342E, desc: 'Ar de caçador' }),
  I('elmo', 'ELMO', 'Elmo de Ferro', 220, { hp: 60, defense: 0.05, helm: 'SIMPLES', color: 0xFFB0BEC5 }),
  I('plumas', 'ELMO', 'Elmo com Plumas', 500, { hp: 100, defense: 0.08, helm: 'PLUMAS', color: 0xFFCFD8DC, trim: 0xFFE53935 }),
  I('chifres', 'ELMO', 'Elmo Viking', 800, { hp: 140, defense: 0.1, helm: 'CHIFRES', color: 0xFF9E9E9E, trim: 0xFFFFF8E1 }),
  I('coroa', 'ELMO', 'Coroa de Guerra', 1500, { hp: 200, defense: 0.12, helm: 'COROA', color: 0xFFFFC107, trim: 0xFFE53935 }),
  I('sem_capa', 'CAPA', 'Sem capa', 0),
  I('capa', 'CAPA', 'Capa de Viagem', 50, { hp: 10, desc: 'Esvoaça ao correr' }),
  I('capa_longa', 'CAPA', 'Manto Longo', 300, { hp: 40, desc: 'Manto até o chão' }),
  I('capa_real', 'CAPA', 'Manto Real', 900, { hp: 80, trim: 0xFFFFC107, desc: 'Com barra dourada' }),
];
const Gear = {
  get: id => ITEMS.find(i => i.id === id) || ITEMS[0],
  of: slot => ITEMS.filter(i => i.slot === slot),
  def: slot => ITEMS.find(i => i.slot === slot && i.cost === 0),
  colors: [['Azul', 0xFF1E5AA8], ['Vermelho', 0xFFC62828], ['Verde', 0xFF2E7D32], ['Roxo', 0xFF6A1B9A], ['Preto', 0xFF263238], ['Branco', 0xFFECEFF1],
    ['Dourado', 0xFFFFB300], ['Laranja', 0xFFEF6C00], ['Rosa', 0xFFD81B60], ['Turquesa', 0xFF00897B], ['Marrom', 0xFF5D4037], ['Cinza', 0xFF757575]],
  COLOR_COST: 40,
};
function makeLoadout(o = {}) {
  const lo = Object.assign({ weapon: Gear.def('ARMA'), armor: Gear.def('ARMADURA'), helm: Gear.def('ELMO'), cape: Gear.def('CAPA'), armorColor: 0xFF1E5AA8, capeColor: 0xFFC62828 }, o);
  lo.hp = lo.armor.hp + lo.helm.hp + lo.cape.hp;
  lo.defense = Math.min(0.6, lo.armor.defense + lo.helm.defense);
  return lo;
}

/* ---------- fases ---------- */
class Path {
  constructor(points) {
    this.points = points;
    this.seg = [];
    for (let i = 0; i < points.length - 1; i++) this.seg.push(hypot(points[i + 1].x - points[i].x, points[i + 1].y - points[i].y));
    this.length = this.seg.reduce((a, b) => a + b, 0);
  }
  at(d) {
    let rest = clamp(d, 0, this.length);
    const seg = this.seg, last = seg.length - 1;
    for (let i = 0; i < seg.length; i++) {
      if (rest <= seg[i] || i === last) {
        const t = seg[i] === 0 ? 0 : clamp(rest / seg[i], 0, 1);
        const a = this.points[i], b = this.points[i + 1];
        return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t };
      }
      rest -= seg[i];
    }
    return this.points[this.points.length - 1];
  }
  distanceTo(x, y) {
    let best = Infinity;
    for (let i = 0; i < this.seg.length; i++) {
      const a = this.points[i], b = this.points[i + 1];
      const dx = b.x - a.x, dy = b.y - a.y, l2 = dx * dx + dy * dy;
      const t = l2 === 0 ? 0 : clamp(((x - a.x) * dx + (y - a.y) * dy) / l2, 0, 1);
      best = Math.min(best, hypot(x - (a.x + dx * t), y - (a.y + dy * t)));
    }
    return best;
  }
}
const pdist = (a, x, y) => hypot(a.x - x, a.y - y);

const THEMES = [{ id: 'PRADARIA', nome: 'Pradaria' }, { id: 'FLORESTA', nome: 'Floresta' }, { id: 'DESERTO', nome: 'Deserto' }, { id: 'NEVE', nome: 'Neve' }, { id: 'SOMBRIO', nome: 'Terras Sombrias' }];

const Levels = {
  COUNT: 50,
  CASTLE: { x: 4.5, y: 15.2 },
  nomes: [
    'Vale Verde', 'Ponte Velha', 'Campos de Trigo', 'Moinho Quieto', 'Toca do Ogro', 'Colinas Ventosas', 'Vila Queimada', 'Passagem Estreita', 'Serpente de Pedra', 'Fúria do Rei Troll',
    'Trilha dos Cervos', 'Bosque Sombrio', 'Raízes Antigas', 'Clareira da Lua', 'Ninho do Ogro', 'Rio de Musgo', 'Carvalho Oco', 'Teia Escura', 'Coração da Mata', 'Despertar do Golem',
    'Dunas Douradas', 'Oásis Perdido', 'Ruínas do Sol', 'Vale dos Ossos', 'Arena de Areia', 'Cânion Vermelho', 'Tempestade Seca', 'Templo Enterrado', 'Mar de Areia', 'Asas de Fogo',
    'Pico Gelado', 'Lago Congelado', 'Vila do Inverno', 'Passo da Nevasca', 'Caverna de Gelo', 'Fortaleza Branca', 'Uivo do Norte', 'Geleira Rachada', 'Ponte de Gelo', 'Cavaleiro Sombrio',
    'Portão Negro', 'Pântano Maldito', 'Torres em Ruína', 'Campo de Cinzas', 'Cripta Antiga', 'Rio de Lava', 'Castelo Caído', 'Trono Partido', 'Último Bastião', 'Lorde Demônio',
  ],
  handmade: [
    [[4.5, -0.5], [4.5, 4], [2, 4], [2, 8], [7, 8], [7, 12], [4.5, 12], [4.5, 15.2]],
    [[1.5, -0.5], [1.5, 5], [7.5, 5], [7.5, 9], [1.5, 9], [1.5, 13], [4.5, 13], [4.5, 15.2]],
    [[7.5, -0.5], [7.5, 3], [1.5, 3], [1.5, 6.5], [7.5, 6.5], [7.5, 10], [1.5, 10], [1.5, 13.5], [4.5, 13.5], [4.5, 15.2]],
    [[4.5, -0.5], [4.5, 2.5], [1.5, 5], [7.5, 8], [1.5, 11], [4.5, 13.5], [4.5, 15.2]],
    [[1.5, -0.5], [1.5, 11.5], [4.5, 11.5], [4.5, 3.5], [7.5, 3.5], [7.5, 13.5], [4.5, 13.5], [4.5, 15.2]],
    [[9.5, 2.5], [2, 2.5], [2, 6], [6.5, 6], [6.5, 9.5], [2.5, 9.5], [2.5, 13], [4.5, 13], [4.5, 15.2]],
    [[-0.5, 3], [6, 3], [6, 5.5], [3, 5.5], [3, 8], [7.5, 8], [7.5, 11], [1.5, 11], [1.5, 14], [4.5, 14], [4.5, 15.2]],
    [[4.5, -0.5], [4.5, 6], [1.5, 9], [4.5, 12], [4.5, 15.2]],
    [[1, -0.5], [1, 3], [8, 3], [8, 6], [1, 6], [1, 9], [8, 9], [8, 12], [4.5, 12], [4.5, 15.2]],
    [[-0.5, 2], [7.5, 2], [7.5, 5], [1.5, 5], [1.5, 8], [7.5, 8], [7.5, 11], [1.5, 11], [1.5, 13.5], [4.5, 13.5], [4.5, 15.2]],
  ],
  cache: new Map(),
  get(n) {
    if (this.cache.has(n)) return this.cache.get(n);
    let path, slots;
    if (n <= this.handmade.length) {
      path = new Path(this.handmade[n - 1].map(([x, y]) => ({ x, y })));
      slots = this.slotsFor(path);
    } else {
      let seed = n * 7349 + 11;
      for (;;) {
        path = this.generatePath(new Rng(seed));
        slots = this.slotsFor(path);
        if (slots.length >= 10 && path.length >= 24 && path.length <= 48) break;
        seed += 101;
      }
    }
    const boss = n % 10 === 0 ? ['REI_TROLL', 'GOLEM', 'DRAGAO', 'CAVALEIRO_SOMBRIO', 'LORDE_DEMONIO'][n / 10 - 1] : n % 10 === 5 ? 'OGRO_CHEFE' : null;
    const def = { number: n, nome: this.nomes[n - 1], theme: THEMES[Math.floor((n - 1) / 10)].id, path, slots, waves: this.wavesFor(n, boss ? EK[boss] : null), boss: boss ? EK[boss] : null };
    this.cache.set(n, def);
    return def;
  },
  generatePath(r) {
    const rows = 3 + r.int(3);
    const top = 2 + r.float();
    const bottom = 12.2 + r.float() * 1.2;
    const ys = [];
    for (let i = 0; i < rows; i++) ys.push(top + (bottom - top) * i / (rows - 1) + (r.float() - 0.5) * 0.5);
    const edge = left => (left ? 0.9 + r.float() : 7.1 + r.float());
    let ltr = r.bool();
    const pts = [];
    let x;
    switch (r.int(3)) {
      case 0: x = edge(ltr); pts.push({ x, y: -0.5 }); break;
      case 1: x = ltr ? -0.5 : 9.5; pts.push({ x, y: ys[0] }); break;
      default: pts.push({ x: 2 + r.float() * 5, y: -0.5 }); x = edge(ltr); pts.push({ x, y: ys[0] - 1.2 });
    }
    for (let i = 0; i < rows; i++) {
      const y = ys[i];
      pts.push({ x, y });
      const endX = edge(!ltr);
      if (r.float() < 0.3 && i < rows - 1) pts.push({ x: (x + endX) / 2, y: y + 0.9 });
      pts.push({ x: endX, y });
      x = endX;
      ltr = !ltr;
    }
    pts.push({ x: 4.5, y: pts[pts.length - 1].y });
    if (pts[pts.length - 1].y < 14) pts.push({ x: 4.5, y: 14.2 });
    pts.push({ ...this.CASTLE });
    const clean = [];
    for (const p of pts) if (!clean.length || pdist(clean[clean.length - 1], p.x, p.y) > 0.05) clean.push(p);
    return new Path(clean);
  },
  slotsFor(path) {
    const cands = [];
    for (let iy = 0; iy <= 48; iy++) {
      const y = 1.9 + iy * 0.25;
      for (let ix = 0; ; ix++) {
        const x = 0.75 + ix * 0.25;
        if (x > WORLD_W - 0.75 + 1e-6) break;
        const d = path.distanceTo(x, y);
        if (d >= 0.95 && d <= 1.55) cands.push({ p: { x, y }, d });
      }
    }
    cands.sort((a, b) => a.d - b.d || a.p.y - b.p.y || a.p.x - b.p.x);
    const out = [];
    for (const { p } of cands) {
      if (!out.some(o => pdist(o, p.x, p.y) < 1.35)) out.push(p);
      if (out.length >= 18) break;
    }
    return out.filter(s => !(s.y > 12.2 && Math.abs(s.x - this.CASTLE.x) < 2.3)).sort((a, b) => a.y - b.y || a.x - b.x);
  },
  wavesFor(level, boss) {
    const n = Math.min(16, 6 + Math.floor(level / 4));
    const c = Math.min(level, 20);
    const waves = [];
    for (let w = 0; w < n; w++) {
      const gs = [];
      let t = 0;
      const add = (k, count, interval) => {
        if (count <= 0) return;
        gs.push({ kind: k, count, interval, delay: t });
        t += count * interval + 1.5;
      };
      const q = (a, b) => Math.floor(a / b);
      add(EK.GOBLIN, 5 + w * 2 + q(c, 2), Math.max(0.4, 0.9 - c * 0.025));
      if (level >= 2 && w % 2 === 1) add(EK.LOBO, 3 + w + q(c, 3), 0.45);
      if (w >= 2) add(EK.ORC, (w - 1) + q(c, 3), 1.3);
      if (level >= 8 && w % 3 === 2) add(EK.ESQUELETO, 3 + q(w, 2) + q(c, 4), 0.8);
      if (level >= 3 && w >= 3 && w % 2 === 0) add(EK.MORCEGO, 3 + q(w, 2) + q(c, 4), 0.7);
      if (level >= 12 && w >= 3 && w % 3 === 0) add(EK.XAMA, 1 + q(w, 4), 2);
      if (level >= 4 && w >= 4) add(EK.OGRO, 1 + q(w - 4, 3) + q(c, 8), 3);
      if (w === n - 1) {
        if (level === 1) add(EK.OGRO, 1, 1);
        if (boss) add(boss, 1, 10);
      }
      waves.push(gs);
    }
    return waves;
  },
  hpScale(level, wave) {
    const base = 1 + 0.28 * (Math.min(level, 10) - 1) + 0.17 * clamp(level - 10, 0, 20) + 0.32 * Math.max(0, level - 30);
    return base * (1 + 0.05 * wave);
  },
  bossHpScale(level) { return Math.pow(this.hpScale(level, 0), 0.75); },
};

/* ---------- partida ---------- */
const FIRST_WAIT = 25, WAVE_GAP = 8, HERO_SPEED = 3.3, HERO_BLOCK = 0.55, HERO_RESPAWN = 10, SPIN_TIME = 0.4, SPIN_MULT = 1.45,
  CRIT_CHANCE = 0.18, CHARGE_MAX = 25, STORM_TIME = 2.2, STORM_BOSS = 0.3, MAX_PARTICLES = 220, MIN_SLOW = 0.35;

class Engine {
  constructor(levelNumber, difficulty = DIFFS[1], bonus = bonusFrom([]), loadout = makeLoadout(), seed = levelNumber) {
    this.levelNumber = levelNumber; this.difficulty = difficulty; this.bonus = bonus; this.loadout = loadout;
    const def = this.def = Levels.get(levelNumber);
    this.path = def.path; this.slots = def.slots; this.totalWaves = def.waves.length;
    this.rnd = new Rng(seed);
    this.gold = bonus.startGold;
    this.lives = Math.max(5, bonus.lives + difficulty.extraLives);
    this.maxLives = this.lives;
    this.phase = 'PLAYING'; this.time = 0;
    this.wavesStarted = 0; this.countdown = FIRST_WAIT; this.killed = 0; this.shake = 0;
    this.towers = new Array(this.slots.length).fill(null);
    this.enemies = []; this.corpses = []; this.shots = []; this.texts = []; this.blasts = []; this.bolts = []; this.particles = []; this.strikes = []; this.impacts = [];
    this.stormT = 0; this.stormAcc = 0; this.stormHit = new Set(); this.flash = 0; this.hitStop = 0;
    this.hits = 0; this.hitsT = 0; this.bestHits = 0;
    this.home = this.path.at(this.path.length - 1.6);
    const mh = bonus.heroHp + loadout.hp;
    this.hero = {
      x: this.home.x + 0.8, y: this.home.y - 0.4, maxHp: mh, hp: mh, loadout, jx: 0, jy: 0, faceX: 1, faceY: 0, faceLeft: false, dead: false, respawn: 0,
      specialCd: 0, fighting: false, hurtT: 0, sinceHit: 10, walk: 0, speedNow: 0, combo: 0, swingT: 0, swingDur: 0, hitDone: true, queued: false, comboWindow: 0,
      spin: 0, spinT: 1, spinDur: 0, spinHit: true, tx: 0, ty: 0, hasTarget: false, charge: 0,
      get spinning() { return this.spinT < this.spinDur; },
    };
    this.weaponDamage = loadout.weapon.damage * bonus.heroPower;
    this.reach = 1.05 + loadout.weapon.reach;
    this.enemyHit = Math.sqrt(difficulty.hp);
    this.queue = []; this.nextId = 0;
  }
  get spawningDone() { return this.wavesStarted >= this.totalWaves && this.queue.length === 0; }
  get canCallWave() { return this.phase === 'PLAYING' && this.wavesStarted < this.totalWaves; }
  get bossAlive() { return this.enemies.find(e => e.alive && e.kind.boss) || null; }
  get spinReach() { return this.reach + 0.35; }
  get specialReady() { return !this.hero.dead && this.hero.charge >= CHARGE_MAX && this.stormT <= 0; }

  canBuild(slot, k) { return this.towers[slot] === null && allows(this.bonus, k) && this.gold >= k.cost; }
  build(slot, k) {
    if (!this.canBuild(slot, k)) return false;
    this.gold -= k.cost;
    const p = this.slots[slot];
    this.towers[slot] = { slot, kind: k, pos: p, level: 1, cd: 0, invested: k.cost, aim: 0, flash: 0, recoil: 0, built: 0 };
    for (let i = 0; i < 14; i++) this.dust(p.x, p.y, 0.5);
    return true;
  }
  upgradeCost(slot) {
    const t = this.towers[slot];
    if (!t || t.level >= MAX_TOWER_LEVEL) return null;
    return upgradeCostOf(t.kind, t.level + 1);
  }
  upgrade(slot) {
    const t = this.towers[slot]; if (!t) return false;
    const c = this.upgradeCost(slot); if (c === null || this.gold < c) return false;
    this.gold -= c; t.invested += c; t.level++; t.flash = 0.6;
    for (let i = 0; i < 16; i++) this.emit(t.pos.x, t.pos.y, 0.8, 'MAGIC', 0xFFFFE082, 0.9, 0.6);
    return true;
  }
  sellValue(slot) { const t = this.towers[slot]; return t ? Math.trunc(t.invested * 0.6) : 0; }
  sell(slot) {
    const t = this.towers[slot]; if (!t) return;
    const v = this.sellValue(slot);
    this.gold += v; this.towers[slot] = null;
    for (let i = 0; i < 14; i++) this.dust(t.pos.x, t.pos.y, 0.5);
    this.texts.push(this.ft(t.pos.x, t.pos.y, '+' + v, 0xFFFFD54F));
  }
  ft(x, y, text, color, big = false, kind = 0, vx = 0) { return { x, y, text, color, big, kind, vx, t: 0 }; }

  setJoystick(x, y) {
    const l = hypot(x, y), h = this.hero;
    if (l > 1) { h.jx = x / l; h.jy = y / l; } else { h.jx = x; h.jy = y; }
    if (l > 0.12) h.hasTarget = false;
  }
  moveTo(x, y) {
    const h = this.hero;
    if (h.dead || this.phase !== 'PLAYING') return;
    h.tx = clamp(x, 0.35, WORLD_W - 0.35); h.ty = clamp(y, 1.2, WORLD_H - 0.5); h.hasTarget = true;
  }
  attack() {
    const h = this.hero;
    if (h.dead || this.phase !== 'PLAYING' || h.spinning) return;
    h.spinDur = SPIN_TIME * this.loadout.weapon.speed; h.spinT = 0; h.spinHit = false; h.spin = 1;
  }
  showDamage(e, amount, crit) {
    if (amount <= 0) return;
    this.hits++; this.hitsT = 2;
    if (this.hits > this.bestHits) this.bestHits = this.hits;
    this.impacts.push({ x: e.x, y: e.y, crit, seed: this.rnd.int(), t: 0 });
    if (this.texts.length < 80) this.texts.push(this.ft(e.x + (this.rnd.float() - 0.5) * 0.3, e.y - 0.1, crit ? Math.trunc(amount) + '!' : '' + Math.trunc(amount),
      crit ? 0xFFFFD740 : 0xFFFFFFFF, false, crit ? 2 : 1, (this.rnd.float() - 0.5) * 1.2));
  }
  applySpin() {
    const h = this.hero, dmg = this.weaponDamage * SPIN_MULT, w = this.loadout.weapon, r = this.spinReach;
    let any = false, critAny = false;
    for (const e of this.enemies) {
      if (!e.alive) continue;
      if (hypot(e.x - h.x, e.y - h.y) > r + e.kind.radius) continue;
      any = true;
      const crit = this.rnd.float() < CRIT_CHANCE;
      const before = e.hp;
      this.hurt(e, dmg * (crit ? 2 : 1), false, w.weapon === 'MARTELO' ? 0.5 : 0, true, 1);
      this.showDamage(e, before - e.hp, crit);
      if (crit) critAny = true;
      const dl = Math.max(0.01, hypot(e.x - h.x, e.y - h.y));
      e.kbx = (e.x - h.x) / dl * 0.22; e.kby = (e.y - h.y) / dl * 0.22;
      for (let i = 0; i < 6; i++) this.emit(e.x, e.y, 0.35, 'SPARK', 0xFFFFF59D, 0.35, 2.5);
      switch (w.effect) {
        case 'FOGO': e.burnT = 3; e.burnDps = dmg * 0.25; for (let i = 0; i < 5; i++) this.emit(e.x, e.y, 0.3, 'FIRE', 0xFFFF7043, 0.6); break;
        case 'GELO': e.slowT = 2; e.slowF = Math.min(e.slowF, 0.5); for (let i = 0; i < 5; i++) this.emit(e.x, e.y, 0.3, 'ICE', 0xFFB3E5FC, 0.6); break;
        case 'RAIO': this.chain(e, dmg * 0.5); break;
      }
      if (e.alive && e.pushCd <= 0) {
        e.pushCd = 3;
        e.dist = Math.max(0, e.dist - (e.kind.boss ? 0.08 : 0.3));
        const p = this.path.at(e.dist); e.x = p.x; e.y = p.y;
      }
    }
    this.shake = Math.max(this.shake, critAny ? 0.3 : any ? 0.18 : 0.06);
    if (any) this.hitStop = Math.max(this.hitStop, critAny ? 0.09 : 0.05);
    for (let i = 0; i < 14; i++) {
      const a = i / 14 * 6.283;
      this.particles.push(this.mkP(h.x + Math.cos(a) * r * 0.8, h.y + Math.sin(a) * r * 0.8, 0.05, Math.cos(a) * 1.2, Math.sin(a) * 1.2, 0.3, 0.35, 0.06, 0xFFD7C4A0, 'DUST'));
    }
  }
  chain(from, dmg) {
    let last = from;
    const used = new Set([from.id]);
    for (let k = 0; k < 2; k++) {
      let next = null, nd = Infinity;
      for (const it of this.enemies) {
        if (!it.alive || used.has(it.id)) continue;
        const d = hypot(it.x - last.x, it.y - last.y);
        if (d < 2.2 && d < nd) { nd = d; next = it; }
      }
      if (!next) return;
      this.bolts.push({ x1: last.x, y1: last.y, x2: next.x, y2: next.y, seed: this.rnd.int(), t: 0 });
      this.hurt(next, dmg, true);
      used.add(next.id); last = next;
    }
  }
  special() {
    if (!this.specialReady || this.phase !== 'PLAYING') return false;
    this.hero.charge = 0; this.stormT = STORM_TIME; this.stormAcc = 0; this.stormHit.clear();
    this.flash = 0.7; this.shake = Math.max(this.shake, 0.5);
    this.texts.push(this.ft(WORLD_W / 2, WORLD_H * 0.4, 'TEMPESTADE!', 0xFFFFE082, true));
    return true;
  }
  updateStorm(dt) {
    const rnd = this.rnd;
    if (this.stormT > 0) {
      this.stormT -= dt; this.stormAcc += dt;
      while (this.stormAcc >= 0.06) {
        this.stormAcc -= 0.06;
        const alvo = this.enemies.filter(e => e.alive && !this.stormHit.has(e.id));
        if (alvo.length) {
          const e = alvo[rnd.int(alvo.length)];
          this.stormHit.add(e.id);
          this.strikes.push(this.mkStrike(e.x, e.y, rnd.float() < 0.5, e, rnd.int()));
        } else if (rnd.float() < 0.6) {
          this.strikes.push(this.mkStrike(0.8 + rnd.float() * (WORLD_W - 1.6), 2 + rnd.float() * (WORLD_H - 3), rnd.float() < 0.6, null, rnd.int()));
        }
      }
    }
    for (const s of this.strikes) {
      s.t += dt;
      const tg = s.target;
      if (!s.hit && tg && tg.alive) { s.x = tg.x; s.y = tg.y; }
      if (!s.hit && s.t >= s.impact) {
        s.hit = true;
        if (tg && tg.alive) {
          const before = tg.hp;
          if (tg.kind.boss) this.hurt(tg, tg.maxHp * STORM_BOSS, true, 0, true, 0);
          else this.hurt(tg, tg.hp + 1, true, 0, true, 0);
          if (this.texts.length < 80) this.texts.push(this.ft(tg.x, tg.y - 0.1, Math.trunc(before - tg.hp) + '!', 0xFFFF9100, false, 2, (rnd.float() - 0.5) * 1.2));
          this.impacts.push({ x: tg.x, y: tg.y, crit: true, seed: rnd.int(), t: 0 });
        }
        if (s.meteor) {
          this.blasts.push({ x: s.x, y: s.y, r: 0.9, color: 0xFFFF6D00, t: 0 });
          for (let i = 0; i < 8; i++) this.emit(s.x, s.y, 0.2, 'FIRE', 0xFFFF7043, 0.7, 1.4);
          for (let i = 0; i < 5; i++) this.dust(s.x, s.y, 1);
          this.shake = Math.max(this.shake, 0.25);
        } else {
          this.blasts.push({ x: s.x, y: s.y, r: 0.6, color: 0xFFB3E5FC, t: 0 });
          for (let i = 0; i < 6; i++) this.emit(s.x, s.y, 0.2, 'SPARK', 0xFFFFF59D, 0.4, 2.5);
          this.flash = Math.max(this.flash, 0.25);
        }
      }
    }
    this.strikes = this.strikes.filter(s => !(s.hit && s.t > s.impact + 0.3));
  }
  mkStrike(x, y, meteor, target, seed) { return { x, y, meteor, target, seed, t: 0, hit: false, impact: meteor ? 0.55 : 0.1 }; }

  callWave() {
    if (!this.canCallWave) return;
    const bonusGold = Math.trunc(this.countdown * 2);
    if (bonusGold > 0 && this.wavesStarted > 0) {
      this.gold += bonusGold;
      this.texts.push(this.ft(clamp(this.path.points[1].x, 1, 8), 2, '+' + bonusGold, 0xFFFFD54F));
    }
    this.startWave();
  }
  startWave() {
    const w = this.wavesStarted, wave = this.def.waves[w];
    for (const g of wave) {
      const count = g.kind.boss ? g.count : Math.max(1, Math.round(g.count * this.difficulty.count));
      const interval = g.interval * g.count / count;
      for (let i = 0; i < count; i++) this.queue.push({ at: this.time + g.delay + i * interval, kind: g.kind, wave: w });
    }
    this.queue.sort((a, b) => a.at - b.at);
    this.wavesStarted++;
    this.countdown = this.wavesStarted < this.totalWaves ? WAVE_GAP + Math.max(...wave.map(g => g.delay + g.count * g.interval)) : 0;
  }
  newEnemy(kind, maxHp) {
    return { kind, maxHp, id: this.nextId++, hp: maxHp, dist: 0, x: 0, y: 0, slowT: 0, slowF: 1, burnT: 0, burnDps: 0, blocked: false, hitT: 0, alive: true,
      walk: 0, faceLeft: false, atk: 0, atkAnim: 0, special: 0, pushCd: 0, kbx: 0, kby: 0 };
  }

  update(dtIn) {
    let left = dtIn;
    if (this.hitStop > 0 && this.phase === 'PLAYING') { const c = Math.min(this.hitStop, left); this.hitStop -= c; left -= c; }
    while (left > 0 && this.phase === 'PLAYING') { const dt = Math.min(left, 1 / 60); this.step(dt); left -= dt; }
    if (this.phase !== 'PLAYING') this.effects(dtIn);
  }
  step(dt) {
    this.time += dt;
    if (this.wavesStarted < this.totalWaves) { this.countdown -= dt; if (this.countdown <= 0) this.startWave(); }
    while (this.queue.length && this.queue[0].at <= this.time) {
      const s = this.queue.shift();
      const scale = s.kind.boss ? Levels.bossHpScale(this.levelNumber) : Levels.hpScale(this.levelNumber, s.wave);
      const e = this.newEnemy(s.kind, s.kind.hp * scale * this.difficulty.hp);
      const p = this.path.at(0); e.x = p.x; e.y = p.y;
      this.enemies.push(e);
      if (s.kind.boss) { this.shake = 0.6; this.texts.push(this.ft(4.5, 4, s.kind.nome.toUpperCase() + '!', 0xFFFF5252, true)); }
    }
    this.updateHero(dt); this.updateEnemies(dt); this.updateTowers(dt); this.updateShots(dt); this.updateStorm(dt);
    if (this.hitsT > 0) { this.hitsT -= dt; if (this.hitsT <= 0) this.hits = 0; }
    this.effects(dt);
    this.enemies = this.enemies.filter(e => e.alive);
    if (this.lives <= 0) { this.lives = 0; this.phase = 'LOST'; }
    else if (this.spawningDone && this.enemies.length === 0) this.phase = 'WON';
  }
  updateHero(dt) {
    const h = this.hero;
    if (h.specialCd > 0) h.specialCd -= dt;
    if (h.hurtT > 0) h.hurtT -= dt;
    h.sinceHit += dt;
    if (h.dead) {
      h.respawn -= dt;
      if (h.respawn <= 0) {
        h.dead = false; h.hp = h.maxHp; h.x = this.home.x; h.y = this.home.y;
        for (let i = 0; i < 20; i++) this.emit(h.x, h.y, 0.5, 'MAGIC', 0xFF90CAF9, 0.8, 0.8);
      }
      return;
    }
    if (h.spinning) {
      h.spinT += dt;
      h.spin = Math.max(0, 1 - h.spinT / h.spinDur);
      if (!h.spinHit && h.spinT >= h.spinDur * 0.35) { h.spinHit = true; this.applySpin(); }
    } else h.spin = 0;
    let mx = h.jx, my = h.jy, jl = hypot(mx, my), maxStep = Infinity;
    if (jl <= 0.12 && h.hasTarget) {
      const dx = h.tx - h.x, dy = h.ty - h.y, d = hypot(dx, dy);
      if (d < 0.05) { h.hasTarget = false; jl = 0; } else { mx = dx / d; my = dy / d; jl = 1; maxStep = d; }
    }
    if (jl > 0.12) {
      const sp = HERO_SPEED * jl * (h.spinning ? 0.6 : 1);
      const stp = Math.min(sp * dt, maxStep);
      h.x = clamp(h.x + mx / jl * stp, 0.35, WORLD_W - 0.35);
      h.y = clamp(h.y + my / jl * stp, 1.2, WORLD_H - 0.5);
      h.faceX = mx / jl; h.faceY = my / jl;
      h.faceLeft = h.faceX < -0.05 || (h.faceLeft && h.faceX < 0.05);
      h.walk += dt * sp; h.speedNow = sp;
      if (this.rnd.float() < dt * 8) this.dust(h.x, h.y, 0.15);
    } else h.speedNow = 0;
    if (!h.fighting && h.sinceHit > 3) h.hp = Math.min(h.maxHp, h.hp + 12 * dt);
  }
  updateEnemies(dt) {
    const h = this.hero, rnd = this.rnd;
    let blocking = 0;
    h.fighting = false;
    for (const e of this.enemies) {
      if (!e.alive) continue;
      if (e.hitT > 0) e.hitT -= dt;
      if (e.kbx !== 0 || e.kby !== 0) {
        const k = Math.max(0, 1 - dt * 10);
        e.kbx *= k; e.kby *= k;
        if (Math.abs(e.kbx) + Math.abs(e.kby) < 0.002) { e.kbx = 0; e.kby = 0; }
      }
      if (e.pushCd > 0) e.pushCd -= dt;
      if (e.atkAnim > 0) e.atkAnim = Math.max(0, e.atkAnim - dt * 3);
      if (e.slowT > 0) { e.slowT -= dt; if (e.slowT <= 0) e.slowF = 1; }
      if (e.burnT > 0) {
        e.burnT -= dt;
        this.hurt(e, e.burnDps * dt, true, 0, false);
        if (rnd.float() < dt * 10) this.emit(e.x, e.y, 0.4, 'FIRE', 0xFFFF7043, 0.5, 0.3);
        if (!e.alive) continue;
      }
      e.special += dt;
      if (e.kind.id === 'XAMA') {
        if (e.special > 3) {
          e.special = 0;
          for (const o of this.enemies) if (o.alive && o !== e && hypot(o.x - e.x, o.y - e.y) < 1.6) {
            o.hp = Math.min(o.maxHp, o.hp + o.maxHp * (o.kind.boss ? 0.02 : 0.07));
            this.emit(o.x, o.y, 0.5, 'HEAL', 0xFF69F0AE, 0.7, 0.2);
          }
          this.blasts.push({ x: e.x, y: e.y, r: 1.6, color: 0xFF69F0AE, t: 0 });
        }
      } else if (e.kind.id === 'DRAGAO') {
        if (e.special > 3 && !h.dead && hypot(h.x - e.x, h.y - e.y) < 3) {
          e.special = 0;
          this.shots.push(this.mkShot(TK.CANHAO, e.x, e.y - 0.6, null, h.x, h.y, 45 * this.enemyHit, 1, true));
        }
      } else if (e.kind.boss && e.special > 6 && !h.dead && hypot(h.x - e.x, h.y - e.y) < 1.8) {
        e.special = 0; e.atkAnim = 1;
        this.hurtHero(e.kind.hit * 0.6 * this.enemyHit);
        this.shake = Math.max(this.shake, 0.5);
        this.blasts.push({ x: e.x, y: e.y, r: 1.8, color: 0xFFBCAAA4, t: 0 });
        for (let i = 0; i < 18; i++) this.dust(e.x, e.y, 0.9);
      }
      e.blocked = false;
      const canBlock = !h.dead && h.speedNow < 0.3 && !e.kind.flying && blocking < 3 && hypot(e.x - h.x, e.y - h.y) < HERO_BLOCK + e.kind.radius * 0.5;
      if (canBlock) {
        e.blocked = true; blocking++; h.fighting = true;
        e.faceLeft = h.x < e.x;
        e.atk += dt;
        if (e.atk >= 1) { e.atk = 0; e.atkAnim = 1; this.hurtHero(e.kind.hit * this.enemyHit); }
      } else {
        const sp = e.kind.speed * e.slowF * this.difficulty.speed;
        e.dist += sp * dt; e.walk += dt * sp;
        const px = e.x;
        const p = this.path.at(e.dist); e.x = p.x; e.y = p.y;
        if (e.x < px - 0.001) e.faceLeft = true; else if (e.x > px + 0.001) e.faceLeft = false;
        if (!e.kind.flying && rnd.float() < dt * (e.kind.boss ? 10 : 1.2)) this.dust(e.x, e.y, e.kind.boss ? 0.4 : 0.15);
        if (e.dist >= this.path.length) {
          e.alive = false;
          this.lives -= e.kind.lifeCost;
          this.shake = Math.max(this.shake, 0.2);
          this.texts.push(this.ft(e.x, e.y - 0.5, '-' + e.kind.lifeCost + ' ♥', 0xFFFF5252));
        }
      }
    }
    if (!h.dead && h.hp <= 0) {
      h.dead = true; h.hp = 0; h.respawn = HERO_RESPAWN; h.hasTarget = false; h.spinT = h.spinDur;
      this.texts.push(this.ft(h.x, h.y - 0.6, 'Herói caiu!', 0xFFFF8A80));
      for (let i = 0; i < 16; i++) this.emit(h.x, h.y, 0.4, 'SMOKE', 0xFF9E9E9E, 0.9, 0.8);
    }
  }
  hurtHero(dmg) {
    const h = this.hero;
    if (h.dead) return;
    h.hp -= dmg * (1 - this.loadout.defense);
    h.hurtT = 0.18; h.sinceHit = 0;
    for (let i = 0; i < 3; i++) this.emit(h.x, h.y, 0.5, 'SPARK', 0xFFFF8A65, 0.3, 2);
  }
  mkShot(kind, x, y, target, tx, ty, damage, slow, hostile = false) { return { kind, x, y, target, tx, ty, damage, slow, hostile, done: false, sx: x, sy: y, travelled: 0 }; }
  updateTowers(dt) {
    for (const t of this.towers) {
      if (!t) continue;
      if (t.flash > 0) t.flash -= dt;
      if (t.recoil > 0) t.recoil = Math.max(0, t.recoil - dt * 5);
      t.built += dt; t.cd -= dt;
      if (t.cd > 0) continue;
      const range = rangeAt(t.kind, t.level);
      let best = null;
      for (const e of this.enemies) {
        if (!e.alive) continue;
        if (e.kind.flying && !t.kind.hitsAir) continue;
        if (hypot(e.x - t.pos.x, e.y - t.pos.y) > range) continue;
        if (!best || e.dist > best.dist) best = e;
      }
      if (!best) continue;
      const target = best;
      t.cd = t.kind.cooldown; t.recoil = 1;
      t.aim = Math.atan2(target.y - t.pos.y, target.x - t.pos.x);
      let dmg = damageAt(t.kind, t.level) * this.bonus.towerDamage;
      if (t.kind.magic) dmg *= this.bonus.magicDamage;
      const slow = t.kind.id === 'GELO' ? this.bonus.iceSlow - 0.05 * (t.level - 1) : 1;
      const homing = t.kind.id !== 'CANHAO';
      this.shots.push(this.mkShot(t.kind, t.pos.x, t.pos.y - 0.3, homing ? target : null, target.x, target.y, dmg, slow));
      if (t.kind.id === 'CANHAO') for (let i = 0; i < 5; i++) this.emit(t.pos.x + Math.cos(t.aim) * 0.35, t.pos.y + Math.sin(t.aim) * 0.35, 0.75, 'SMOKE', 0xFFBDBDBD, 0.7, 0.4);
      else if (t.kind.id === 'MAGO') this.emit(t.pos.x, t.pos.y, 1.5, 'MAGIC', 0xFFE1BEE7, 0.4, 0.5);
    }
  }
  updateShots(dt) {
    const rnd = this.rnd;
    for (const s of this.shots) {
      if (s.hostile) {
        const dx = s.tx - s.x, dy = s.ty - s.y, d = hypot(dx, dy), stp = 5 * dt;
        if (rnd.float() < 0.6) this.emit(s.x, s.y, 0.6, 'FIRE', 0xFFFF7043, 0.4, 0.2);
        if (d <= stp + 0.05) {
          s.done = true;
          this.blasts.push({ x: s.tx, y: s.ty, r: 0.8, color: 0xFFFF7043, t: 0 });
          if (!this.hero.dead && hypot(this.hero.x - s.tx, this.hero.y - s.ty) < 0.8) this.hurtHero(s.damage);
        } else { s.x += dx / d * stp; s.y += dy / d * stp; }
        continue;
      }
      const tg = s.target;
      if (tg && tg.alive) { s.tx = tg.x; s.ty = tg.y; }
      const dx = s.tx - s.x, dy = s.ty - s.y, d = hypot(dx, dy), stp = s.kind.shotSpeed * dt;
      s.travelled += stp;
      if (s.kind.id === 'MAGO' && rnd.float() < 0.5) this.emit(s.x, s.y, 0.5, 'MAGIC', 0xFFCE93D8, 0.3, 0.1);
      if (s.kind.id === 'GELO' && rnd.float() < 0.4) this.emit(s.x, s.y, 0.5, 'ICE', 0xFFB3E5FC, 0.3, 0.1);
      if (d <= stp + 0.05) { s.done = true; this.hit(s); } else { s.x += dx / d * stp; s.y += dy / d * stp; }
    }
    this.shots = this.shots.filter(s => !s.done);
  }
  hit(s) {
    const k = s.kind;
    if (k.splash > 0) {
      this.blasts.push({ x: s.tx, y: s.ty, r: k.splash, color: k.id === 'GELO' ? 0xFF81D4FA : 0xFFFF8A3D, t: 0 });
      if (k.id === 'CANHAO') {
        this.shake = Math.max(this.shake, 0.12);
        for (let i = 0; i < 8; i++) this.emit(s.tx, s.ty, 0.2, 'FIRE', 0xFFFFB74D, 0.45, 1.5);
        for (let i = 0; i < 6; i++) this.emit(s.tx, s.ty, 0.3, 'SMOKE', 0xFF757575, 0.9, 0.6);
      } else for (let i = 0; i < 8; i++) this.emit(s.tx, s.ty, 0.2, 'ICE', 0xFFE1F5FE, 0.5, 1.2);
      for (const e of this.enemies) {
        if (!e.alive) continue;
        if (e.kind.flying && !k.hitsAir) continue;
        if (hypot(e.x - s.tx, e.y - s.ty) <= k.splash + e.kind.radius) {
          this.hurt(e, s.damage, k.magic);
          if (s.slow < 1) { e.slowT = 1.6; e.slowF = Math.min(e.slowF, Math.max(MIN_SLOW, s.slow)); }
        }
      }
    } else {
      const tg = s.target;
      if (tg && tg.alive) {
        this.hurt(tg, s.damage, k.magic);
        if (k.id === 'MAGO') for (let i = 0; i < 5; i++) this.emit(tg.x, tg.y, 0.4, 'MAGIC', 0xFFE1BEE7, 0.4, 1);
      }
    }
  }
  hurt(e, dmg, magic, pierce = 0, flash = true, charge = 0.5) {
    if (!e.alive) return;
    e.hp -= magic ? dmg : dmg * (1 - e.kind.armor * (1 - pierce));
    if (flash) e.hitT = 0.12;
    if (e.hp <= 0) {
      e.alive = false;
      this.gold += e.kind.gold;
      this.killed++;
      const h = this.hero;
      if (charge > 0 && h.charge < CHARGE_MAX) {
        h.charge = Math.min(CHARGE_MAX, h.charge + charge);
        if (h.charge >= CHARGE_MAX) this.texts.push(this.ft(h.x, h.y - 1.2, 'TEMPESTADE PRONTA!', 0xFFFFE082, true));
      }
      this.corpses.push({ kind: e.kind, x: e.x, y: e.y, faceLeft: e.faceLeft, id: e.id, t: 0 });
      this.texts.push(this.ft(e.x, e.y - 0.4, '+' + e.kind.gold, 0xFFFFD54F));
      this.particles.push(this.mkP(e.x, e.y, 0.5, 0, 0, 3, 0.7, 0.12, 0xFFFFD54F, 'COIN'));
      const n = e.kind.boss ? 30 : 6;
      for (let i = 0; i < n; i++) this.emit(e.x, e.y, 0.3, 'SMOKE', 0xFFE0E0E0, 0.8, e.kind.boss ? 1.5 : 0.6);
      if (e.kind.boss) this.shake = 0.8;
    }
  }
  mkP(x, y, z, vx, vy, vz, life, size, color, type) { return { x, y, z, vx, vy, vz, life, size, color, type, t: 0 }; }
  emit(x, y, z, type, color, life, spread = 0.8) {
    if (this.particles.length >= MAX_PARTICLES) return;
    const r = this.rnd;
    const a = r.float() * 6.283, s = r.float() * spread;
    const vz = (type === 'SMOKE' || type === 'FIRE' || type === 'HEAL' || type === 'MAGIC') ? 0.6 + r.float() * 0.8 : type === 'SPARK' ? 1 + r.float() * 2 : r.float() * 0.5;
    this.particles.push(this.mkP(x, y, z, Math.cos(a) * s, Math.sin(a) * s * 0.6, vz, life * (0.7 + r.float() * 0.6), 0.05 + r.float() * 0.06, color, type));
  }
  dust(x, y, spread) { this.emit(x, y, 0.05, 'DUST', 0xFFD7C4A0, 0.6, spread); }
  effects(dt) {
    this.shake = Math.max(0, this.shake - dt * 1.8);
    this.flash = Math.max(0, this.flash - dt * 2.5);
    for (const t of this.texts) {
      t.t += dt;
      if (t.kind === 0) t.y -= dt * 0.8;
      else { t.x += t.vx * dt * Math.max(0, 1 - t.t * 1.5); t.y -= dt * 0.35; }
    }
    for (const i of this.impacts) i.t += dt;
    this.impacts = this.impacts.filter(i => i.t <= 0.22);
    this.texts = this.texts.filter(t => t.t <= (t.big ? 2 : 1.1));
    for (const b of this.blasts) b.t += dt;
    this.blasts = this.blasts.filter(b => b.t <= 0.4);
    for (const b of this.bolts) b.t += dt;
    this.bolts = this.bolts.filter(b => b.t <= 0.25);
    for (const c of this.corpses) c.t += dt;
    this.corpses = this.corpses.filter(c => c.t <= 1.2);
    for (const p of this.particles) {
      p.t += dt;
      p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt;
      if (p.type === 'SPARK' || p.type === 'DUST' || p.type === 'ICE') p.vz -= 6 * dt;
      else if (p.type === 'COIN') p.vz -= 5 * dt;
      else { p.vx *= 0.97; p.vy *= 0.97; }
      if (p.z < 0) { p.z = 0; p.vz = 0; p.vx *= 0.7; p.vy *= 0.7; }
    }
    this.particles = this.particles.filter(p => p.t <= p.life);
  }
  stars() {
    if (this.phase !== 'WON') return 0;
    if (this.lives >= this.maxLives * 0.9) return 3;
    if (this.lives >= this.maxLives * 0.5) return 2;
    return 1;
  }
  crowns() {
    if (this.phase === 'WON') return Math.trunc((40 + this.levelNumber * 12 + this.stars() * 12) * this.difficulty.reward);
    if (this.phase === 'LOST') return Math.trunc((5 + Math.max(0, this.wavesStarted - 1) * 3) * this.difficulty.reward);
    return 0;
  }
}

if (typeof module !== 'undefined') module.exports = { Rng, Engine, Levels, TOWERS, TK, ENEMIES, EK, DIFFS, ITEMS, Gear, makeLoadout, bonusFrom, BUILDINGS, buildingCost, WORLD_W, WORLD_H, CHARGE_MAX };
