// Muralha do Reino — telas e partida (versão web).
'use strict';

/* ---------- progresso salvo no aparelho ---------- */
const KEY = 'muralhaDoReino.v1';
const ND = DIFFS.length;
const Store = {
  d: null,
  load() {
    let d = null;
    try { d = JSON.parse(localStorage.getItem(KEY)); } catch (e) { d = null; }
    d = Object.assign({ stars: [], buildings: [0, 0, 0, 0, 0, 0], crowns: 0, owned: [], colors: [], eq: {}, armorColor: 0xFF1E5AA8, capeColor: 0xFFC62828, fast: false }, d || {});
    while (d.stars.length < Levels.COUNT * ND) d.stars.push(0);
    for (const s of SLOTS) if (!d.owned.includes(Gear.def(s.id).id)) d.owned.push(Gear.def(s.id).id);
    for (const c of [0xFF1E5AA8, 0xFFC62828]) if (!d.colors.includes(c)) d.colors.push(c);
    this.d = d;
  },
  save() { try { localStorage.setItem(KEY, JSON.stringify(this.d)); } catch (e) { /* sem espaço */ } },
  get crowns() { return this.d.crowns; },
  stars(lv, di) { return this.d.stars[(lv - 1) * ND + di]; },
  bestStars(lv) { let m = 0; for (let i = 0; i < ND; i++) m = Math.max(m, this.stars(lv, i)); return m; },
  totalStars() { let t = 0; for (let l = 1; l <= Levels.COUNT; l++) t += this.bestStars(l); return t; },
  unlocked(lv) { return lv === 1 || this.bestStars(lv - 1) > 0; },
  bonus() { return bonusFrom(this.d.buildings); },
  record(lv, di, s, earned) {
    const i = (lv - 1) * ND + di;
    if (s > this.d.stars[i]) this.d.stars[i] = s;
    this.d.crowns += earned;
    this.save();
  },
  canUpgrade(bi) { const l = this.d.buildings[bi]; return l < BUILDINGS[bi].maxLevel && this.d.crowns >= buildingCost(l + 1); },
  upgrade(bi) {
    if (!this.canUpgrade(bi)) return false;
    const l = this.d.buildings[bi];
    this.d.crowns -= buildingCost(l + 1); this.d.buildings[bi] = l + 1; this.save();
    return true;
  },
  owns(item) { return this.d.owned.includes(item.id); },
  ownsColor(c) { return this.d.colors.includes(c); },
  equipped(slot) {
    const id = this.d.eq[slot];
    const it = Gear.of(slot).find(i => i.id === id && this.owns(i));
    return it || Gear.def(slot);
  },
  get loadout() {
    return makeLoadout({ weapon: this.equipped('ARMA'), armor: this.equipped('ARMADURA'), helm: this.equipped('ELMO'), cape: this.equipped('CAPA'), armorColor: this.d.armorColor, capeColor: this.d.capeColor });
  },
  buy(item) {
    if (this.owns(item) || this.d.crowns < item.cost) return false;
    this.d.crowns -= item.cost; this.d.owned.push(item.id); this.equip(item);
    return true;
  },
  equip(item) { if (!this.owns(item)) return; this.d.eq[item.slot] = item.id; this.save(); },
  buyColor(c) {
    if (this.ownsColor(c) || this.d.crowns < Gear.COLOR_COST) return false;
    this.d.crowns -= Gear.COLOR_COST; this.d.colors.push(c); this.save();
    return true;
  },
  setColors(armor, cape) { if (armor != null) this.d.armorColor = armor; if (cape != null) this.d.capeColor = cape; this.save(); },
};
Store.load();

/* ---------- utilidades ---------- */
const $app = document.getElementById('app');
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
const starsTxt = n => [1, 2, 3].map(i => (i <= n ? '★' : '☆')).join('');
const hex = n => '#' + (n % 16777216).toString(16).padStart(6, '0');
const fmt1 = x => x.toFixed(1).replace('.', ',');
const DPR = () => Math.min(2, window.devicePixelRatio || 1);
const btn = (label, cls = '', attrs = '') => `<button class="gbtn ${cls}" ${attrs}><span class="ol">${label}</span></button>`;
const header = (title, back = true) => `<div class="head">${back ? '<button class="back" data-back>‹</button>' : ''}<h1 class="ol">${esc(title)}</h1><div class="panel crowns ol">👑 ${Store.crowns}</div></div>`;

/** herói parado ou animado (menu e loja) num canvas */
function drawHeroPreview(cv, lo, t, animate, swingEvery = 2.6) {
  const ctx = cv.getContext('2d'), prev = g;
  setCtx(ctx);
  ctx.clearRect(0, 0, cv.width, cv.height);
  const look = heroLook(lo);
  const h = cv.height, s = h * 0.78 / (look.h * UNIT_SCALE * 1.05);
  const v = new View(s, cv.width / 2, h * 0.9 - s * (VA * 8 + VB * 64));
  let swing = 0, prog = 0;
  const cyc = t % swingEvery, dur = 0.3 * lo.weapon.speed * 1.35;
  if (animate && cyc < dur * 3) { swing = Math.floor(cyc / dur) + 1; prog = cl01((cyc % dur) / dur); }
  drawHumanoid(v, 4.5, 8, 0, look, mkPose({ swing, prog, time: t }));
  setCtx(prev);
}
function sizeCanvas(cv) {
  const r = cv.getBoundingClientRect(), d = DPR();
  cv.width = Math.max(1, Math.round(r.width * d)); cv.height = Math.max(1, Math.round(r.height * d));
}

/* ---------- navegação (botão voltar do aparelho) ---------- */
let screen = null, cameFrom = 'map', lastDiff = 1, cleanup = null, onBack = null;
function show(name, arg, push = true) {
  if (cleanup) { cleanup(); cleanup = null; }
  onBack = null;
  screen = name;
  if (push) history.pushState({ s: name }, '');
  ({ menu: showMenu, map: showMap, kingdom: showKingdom, shop: showShop, play: showPlay })[name](arg);
}
window.addEventListener('popstate', () => {
  if (onBack) { const keep = onBack(); if (keep) { history.pushState({ s: screen }, ''); return; } }
  if (screen === 'map') show('menu', null, false);
  else if (screen === 'kingdom' || screen === 'shop') show(cameFrom, null, false);
  else if (screen === 'play') show('map', null, false);
  else history.pushState({ s: 'menu' }, '');
});
function back() { history.back(); }
function bindBack(root) { root.querySelectorAll('[data-back]').forEach(b => b.addEventListener('click', back)); }

/* ---------- menu ---------- */
function showMenu() {
  $app.innerHTML = `<div class="screen menu">
    <div class="hero-ring"><canvas></canvas></div>
    <h1>Muralha do Reino</h1><div class="sub">Defenda o castelo com a sua espada</div>
    ${btn('Jogar', '', 'id="bPlay" style="font-size:22px"')}
    ${btn('⚔ Loja do Herói', 'blue', 'id="bShop"')}
    ${btn('🏰 Reino', 'blue', 'id="bKing"')}
    <div class="foot">★ ${Store.totalStars()} de ${Levels.COUNT * 3}    👑 ${Store.crowns}<small>Sem anúncios • funciona sem internet</small></div></div>`;
  document.getElementById('bPlay').onclick = () => show('map');
  document.getElementById('bShop').onclick = () => { cameFrom = 'menu'; show('shop'); };
  document.getElementById('bKing').onclick = () => { cameFrom = 'menu'; show('kingdom'); };
  const cv = $app.querySelector('canvas');
  sizeCanvas(cv);
  const lo = Store.loadout;
  let raf, t = 0, last = 0;
  const loop = n => {
    if (last) t += Math.min(0.1, (n - last) / 1000);
    last = n;
    drawHeroPreview(cv, lo, t, true);
    raf = requestAnimationFrame(loop);
  };
  raf = requestAnimationFrame(loop);
  cleanup = () => cancelAnimationFrame(raf);
}

/* ---------- mapa de fases ---------- */
const THEME_COLOR = { PRADARIA: '#5E9E45', FLORESTA: '#2E6B35', DESERTO: '#D2A05C', NEVE: '#8FB3C9', SOMBRIO: '#8E2C2C' };
function showMap() {
  let html = `<div class="screen">${header('Fases')}<div class="scroll" id="sc">`;
  THEMES.forEach((t, ti) => {
    html += `<div class="chap" id="ch${ti}"><i style="background:${THEME_COLOR[t.id]}"></i>${t.nome}</div>`;
    for (let row = 0; row <= 1; row++) {
      html += '<div class="lvrow">';
      for (let c = 0; c <= 4; c++) {
        const lv = ti * 10 + 1 + row * 5 + c, open = Store.unlocked(lv), d = Levels.get(lv), best = Store.bestStars(lv);
        const boss = d.boss;
        html += `<button class="lv panel ${boss ? 'boss' : ''} ${open ? '' : 'lock'}" ${open ? `data-lv="${lv}"` : 'disabled'}>
          <div class="dot ol" style="--dc:${open ? THEME_COLOR[t.id] : '#3A63C9'}">${open ? lv : '🔒'}</div>
          <div class="st">${boss && open ? (boss.id === 'OGRO_CHEFE' ? '☠' : '👑') : starsTxt(best)}</div>
          ${boss && open ? `<div class="st2">${starsTxt(best)}</div>` : ''}</button>`;
      }
      html += '</div>';
    }
  });
  html += `<div style="height:8px"></div></div><div class="bottom-bar">${btn('⚔ Loja', 'blue', 'id="bShop"')}${btn('🏰 Reino', 'blue', 'id="bKing"')}</div></div>`;
  $app.innerHTML = html;
  bindBack($app);
  document.getElementById('bShop').onclick = () => { cameFrom = 'map'; show('shop'); };
  document.getElementById('bKing').onclick = () => { cameFrom = 'map'; show('kingdom'); };
  $app.querySelectorAll('[data-lv]').forEach(b => (b.onclick = () => diffDialog(+b.dataset.lv)));
  let next = 1;
  for (let l = 1; l <= Levels.COUNT; l++) if (Store.unlocked(l)) next = l;
  const ch = document.getElementById('ch' + Math.floor((next - 1) / 10));
  const sc = document.getElementById('sc');
  sc.scrollTop = Math.max(0, ch.offsetTop - sc.offsetTop - 8);
}
const DIFF_TXT = ['Inimigos mais fracos, +10 vidas', 'O desafio da fase', 'Inimigos mais fortes, rápidos e numerosos', 'Brutal: inimigos bem mais fortes, rápidos e numerosos'];
function diffDialog(lv) {
  const d = Levels.get(lv);
  const ov = document.createElement('div');
  ov.className = 'overlay';
  ov.innerHTML = `<div class="dlg panel" style="text-align:center">
    <div class="dim" style="font-size:14px">Fase ${lv}</div>
    <h2 class="ol" style="font-size:26px">${esc(d.nome)}</h2>
    <div class="dim" style="font-size:14px">${THEMES.find(t => t.id === d.theme).nome} • ${d.waves.length} ondas</div>
    ${d.boss ? `<div class="red" style="font-weight:700;font-size:15px">Chefe: ${d.boss.nome}</div>` : ''}
    <div style="font-weight:700;margin:14px 0 4px">Escolha a dificuldade</div>
    ${DIFFS.map((df, i) => {
      const bg = css(lerpC(dark(C(0xFF3A63C9), 0.25), C(df.color), 0.18));
      return `<button class="diff panel" data-d="${i}" style="background:${bg}"><div><b class="ol" style="color:${css(light(C(df.color), 0.15))}">${df.nome}</b><small>${DIFF_TXT[i]}</small></div>
        <div class="r">${starsTxt(Store.stars(lv, i))}<small>x${String(df.reward).replace('.', ',')} 👑</small></div></button>`;
    }).join('')}
    <button class="link" data-x>Cancelar</button></div>`;
  $app.firstElementChild.appendChild(ov);
  const close = () => { ov.remove(); onBack = null; };
  onBack = () => { close(); return true; };
  ov.addEventListener('click', e => { if (e.target === ov || e.target.closest('[data-x]')) close(); });
  ov.querySelectorAll('[data-d]').forEach(b => (b.onclick = () => { lastDiff = +b.dataset.d; close(); show('play', { level: lv, diff: lastDiff }); }));
}

/* ---------- reino ---------- */
function showKingdom() {
  const render = () => {
    const sc = document.getElementById('sc'), keep = sc ? sc.scrollTop : 0;
    $app.innerHTML = `<div class="screen">${header('Reino')}<p class="note">Ganhe coroas nas fases (até perdendo) e evolua as construções.</p><div class="scroll" id="sc">
      ${BUILDINGS.map((b, i) => {
        const lv = Store.d.buildings[i];
        const cost = buildingCost(lv + 1);
        return `<div class="bcard"><div class="top">${b.icon} ${b.nome}<span>${Array.from({ length: b.maxLevel }, (_, k) => (k < lv ? '●' : '○')).join(' ')}</span></div><p>${b.descricao}</p>
          ${lv < b.maxLevel ? btn(`Evoluir para nível ${lv + 1} • 👑 ${cost}`, '', `data-b="${i}" ${Store.crowns >= cost ? '' : 'disabled'}`) : '<b class="gold" style="font-size:14px">Nível máximo</b>'}</div>`;
      }).join('')}</div><div class="bottom-bar">${btn('Voltar', '', 'data-back')}</div></div>`;
    bindBack($app);
    document.getElementById('sc').scrollTop = keep;
    $app.querySelectorAll('[data-b]').forEach(b => (b.onclick = () => { if (Store.upgrade(+b.dataset.b)) render(); }));
  };
  render();
}

/* ---------- loja ---------- */
let shopTab = 0;
function showShop() {
  let raf = 0;
  const render = () => {
    cancelAnimationFrame(raf);
    const sc = document.getElementById('sc'), keep = sc ? sc.scrollTop : 0;
    const lo = Store.loadout, bonus = Store.bonus(), w = lo.weapon;
    const speed = w.speed <= 0.92 ? 'Muito rápida' : w.speed <= 1.05 ? 'Rápida' : w.speed <= 1.3 ? 'Média' : 'Lenta';
    const power = { FOGO: '🔥 Fogo', GELO: '❄ Gelo', RAIO: '⚡ Raio' }[w.effect];
    const tabs = SLOTS.map(s => s.nome).concat('Cores');
    let list = '';
    if (shopTab < SLOTS.length) {
      const slot = SLOTS[shopTab].id;
      list = Gear.of(slot).map(item => {
        const eq = Store.equipped(slot).id === item.id, owned = Store.owns(item);
        const st = [];
        if (item.damage > 0) st.push('Dano ' + Math.trunc(item.damage));
        if (item.reach > 0) st.push('Alcance +' + fmt1(item.reach));
        if (slot === 'ARMA') st.push(item.speed < 1 ? 'rápida' : item.speed > 1.2 ? 'lenta' : 'normal');
        if (item.hp > 0) st.push('Vida +' + Math.trunc(item.hp));
        if (item.defense > 0) st.push('Defesa ' + Math.round(item.defense * 100) + '%');
        const act = eq ? '<span class="using">Usando</span>' : owned ? btn('Usar', 'blue sm', `data-use="${item.id}"`) : btn('👑 ' + item.cost, 'sm', `data-buy="${item.id}" ${Store.crowns >= item.cost ? '' : 'disabled'}`);
        return `<div class="item ${eq ? 'eq' : ''}"><div class="th"><canvas data-pv="${item.id}"></canvas></div><div class="tx"><b>${item.nome}</b>${item.desc ? `<small>${item.desc}</small>` : ''}${st.length ? `<small class="s">${st.join(' • ')}</small>` : ''}</div>${act}</div>`;
      }).join('');
    } else {
      const picker = (title, cur, kind) => `<div class="colors"><b>${title}</b><div class="cgrid">${Gear.colors.map(([n, c]) => {
        const owned = Store.ownsColor(c);
        return `<button data-c="${c}" data-k="${kind}"><i class="${c === cur ? 'cur' : ''}" style="background:${hex(c)}">${owned ? '' : '🔒'}</i>${owned ? n : '👑' + Gear.COLOR_COST}</button>`;
      }).join('')}</div></div>`;
      list = picker('Cor da roupa / armadura', lo.armorColor, 'a') + picker('Cor da capa', lo.capeColor, 'c') + `<p class="dim" style="font-size:12px">Cada cor custa 👑 ${Gear.COLOR_COST} uma vez e vale para roupa e capa.</p>`;
    }
    $app.innerHTML = `<div class="screen">${header('Loja do Herói')}
      <div class="vitrine"><div class="pv"><canvas id="pv"></canvas></div><div>
        <div class="stat">Dano: <b>${Math.trunc(w.damage * bonus.heroPower)}</b></div><div class="stat">Velocidade: <b>${speed}</b></div>
        <div class="stat">Alcance: <b>${fmt1(1.05 + w.reach)}</b></div><div class="stat">Vida: <b>${Math.trunc(bonus.heroHp + lo.hp)}</b></div>
        <div class="stat">Defesa: <b>${Math.round(lo.defense * 100)}%</b></div>${power ? `<div class="stat">Poder: <b>${power}</b></div>` : ''}</div></div>
      <div class="tabs">${tabs.map((n, i) => `<button data-tab="${i}" class="${i === shopTab ? 'on' : ''}">${n}</button>`).join('')}</div>
      <div class="scroll" id="sc">${list}<div style="height:16px"></div></div></div>`;
    bindBack($app);
    document.getElementById('sc').scrollTop = keep;
    $app.querySelectorAll('[data-tab]').forEach(b => (b.onclick = () => { shopTab = +b.dataset.tab; document.getElementById('sc').scrollTop = 0; render(); }));
    $app.querySelectorAll('[data-use]').forEach(b => (b.onclick = () => { Store.equip(Gear.get(b.dataset.use)); render(); }));
    $app.querySelectorAll('[data-buy]').forEach(b => (b.onclick = () => { if (Store.buy(Gear.get(b.dataset.buy))) render(); }));
    $app.querySelectorAll('[data-c]').forEach(b => (b.onclick = () => {
      const c = +b.dataset.c, armor = b.dataset.k === 'a';
      if (Store.ownsColor(c) || Store.buyColor(c)) { Store.setColors(armor ? c : null, armor ? null : c); render(); }
    }));
    // miniaturas: o herói usando cada item
    $app.querySelectorAll('[data-pv]').forEach(cv => {
      sizeCanvas(cv);
      const it = Gear.get(cv.dataset.pv);
      const key = { ARMA: 'weapon', ARMADURA: 'armor', ELMO: 'helm', CAPA: 'cape' }[it.slot];
      drawHeroPreview(cv, makeLoadout(Object.assign({}, lo, { [key]: it })), 0, false);
    });
    const pv = document.getElementById('pv');
    sizeCanvas(pv);
    let t = 0, last = 0;
    const loop = n => {
      if (last) t += Math.min(0.1, (n - last) / 1000);
      last = n;
      drawHeroPreview(pv, lo, t, true);
      raf = requestAnimationFrame(loop);
    };
    raf = requestAnimationFrame(loop);
  };
  render();
  cleanup = () => cancelAnimationFrame(raf);
}

/* ---------- partida ---------- */
function showPlay({ level, diff }) {
  let run = 0, engine, scenery, look, view, ground = null, selected = null, paused = false, recorded = false, endT = 0, stopped = false;
  let leaving = false, fast = Store.d.fast, attackHeld = false, raf = 0, last = 0, lastHud = 0, overlayShown = false;
  $app.innerHTML = `<div class="screen play">
    <canvas class="world" id="cv"></canvas>
    <div class="hud" id="hud"></div>
    <div class="combo" id="combo" hidden><b></b><span>HITS!</span></div>
    <div class="tip" id="tip" hidden>Toque no chão para andar • GIRAR para lutar<br>Mate inimigos para carregar a TEMPESTADE<br>Toque nos círculos de pedra para construir torres</div>
    <div class="controls" id="ctl">
      <button class="btn-storm" id="storm"><canvas></canvas><div class="in"><span>⚡</span><b class="ol"></b></div></button>
      <button class="gbtn red btn-spin" id="spin"><span class="e">🌀</span><span class="l ol">GIRAR</span></button>
    </div>
    <div id="panel"></div><div id="ov"></div></div>`;
  const cv = document.getElementById('cv'), hud = document.getElementById('hud'), ctl = document.getElementById('ctl'), panel = document.getElementById('panel'), ovEl = document.getElementById('ov');
  const comboEl = document.getElementById('combo'), tipEl = document.getElementById('tip');
  const stormBtn = document.getElementById('storm'), stormCv = stormBtn.querySelector('canvas'), stormLbl = stormBtn.querySelector('b');
  const spinBtn = document.getElementById('spin'), spinLbl = spinBtn.querySelector('.l');
  const ctx = cv.getContext('2d');

  const start = () => {
    engine = new Engine(level, DIFFS[diff], Store.bonus(), Store.loadout, level * 131 + run);
    scenery = new Scenery(engine.def);
    look = heroLook(Store.loadout);
    selected = null; paused = false; recorded = false; endT = 0; overlayShown = false; attackHeld = false;
    ovEl.innerHTML = ''; panel.innerHTML = '';
    resize();
    if (stopped) { stopped = false; last = 0; raf = requestAnimationFrame(frame); }
  };
  const resize = () => {
    sizeCanvas(cv);
    view = View.fit(cv.width, cv.height);
    ground = buildGround(engine.def, scenery, view, cv.width, cv.height);
    sizeCanvas(stormCv);
  };

  hud.innerHTML = `<div class="row"><div class="panel chip ol red" data-h="lives"></div><div class="panel chip ol gold" data-h="gold"></div><div class="panel chip ol" data-h="wave"></div>
    <div class="sp"></div>${btn('1x', 'blue sbtn', 'data-fast')}${btn('II', 'blue sbtn', 'data-pause')}</div>
    <div class="bossbar" data-h="boss" hidden><b></b><div class="bar"><i></i></div></div><div class="wave" data-h="call" hidden>${btn('', '', 'data-wave')}</div>`;
  const H = k => hud.querySelector(`[data-h="${k}"]`);
  const hLives = H('lives'), hGold = H('gold'), hWave = H('wave'), hBoss = H('boss'), hCall = H('call');
  const hFast = hud.querySelector('[data-fast] span'), hCallTxt = hCall.querySelector('span');
  const setTxt = (el, t) => { if (el.textContent !== t) el.textContent = t; };
  const renderHud = () => {
    const e = engine, boss = e.bossAlive;
    setTxt(hLives, '♥ ' + e.lives); setTxt(hGold, '🪙 ' + e.gold); setTxt(hWave, `Onda ${e.wavesStarted}/${e.totalWaves}`); setTxt(hFast, fast ? '2x' : '1x');
    hBoss.hidden = !boss;
    if (boss) { setTxt(hBoss.querySelector('b'), boss.kind.nome); hBoss.querySelector('i').style.width = cl01(boss.hp / boss.maxHp) * 100 + '%'; }
    hCall.hidden = !!boss || !e.canCallWave;
    if (!hCall.hidden) setTxt(hCallTxt, e.wavesStarted === 0 ? `▶ Começar onda (${Math.trunc(e.countdown) + 1}s)` : `▶ Próxima onda em ${Math.trunc(e.countdown) + 1}s  +${Math.trunc(e.countdown * 2)}🪙`);
    // combo
    if (e.hits >= 2 && e.phase === 'PLAYING') {
      const since = clamp(2 - e.hitsT, 0, 2), scale = since < 0.12 ? 1.6 - since / 0.12 * 0.6 : 1, fade = cl01(e.hitsT / 0.5);
      comboEl.hidden = false;
      comboEl.style.transform = `scale(${scale})`; comboEl.style.opacity = fade;
      const b = comboEl.querySelector('b');
      b.textContent = e.hits;
      b.style.color = e.hits >= 30 ? '#FF5252' : e.hits >= 15 ? '#FF9100' : '#FFD740';
    } else comboEl.hidden = true;
    tipEl.hidden = !(level === 1 && e.time < 14 && e.phase === 'PLAYING');
    // controles
    const playing = e.phase === 'PLAYING';
    ctl.hidden = !(playing && selected === null);
    if (!ctl.hidden) {
      const ready = e.specialReady, k = cl01(e.hero.charge / CHARGE_MAX);
      stormLbl.textContent = ready ? 'SOLTAR' : Math.trunc(k * 100) + '%';
      stormBtn.style.opacity = ready || e.stormT > 0 ? 1 : 0.85;
      drawStorm(ready, k);
      spinLbl.textContent = e.hero.dead ? Math.trunc(e.hero.respawn) + 1 + 's' : 'GIRAR';
    }
    if (playing && selected !== null) renderPanel(); else if (panel.innerHTML) panel.innerHTML = '';
  };
  const drawStorm = (ready, k) => {
    const prev = g; setCtx(stormCv.getContext('2d'));
    const W = stormCv.width, r = W / 2, c = O(W / 2, W / 2);
    g.clearRect(0, 0, W, W);
    if (ready) dCircle(A(C(0xFFFFE082), 0.35 * (0.5 + 0.5 * Math.sin(engine.time * 6))), r, c);
    dCircle(ready ? rgrad([C(0xFFB3E5FC), C(0xFF3949AB)], c, r) : rgrad([C(0xFF5C6BC0), C(0xFF1A237E)], c, r), r * 0.86, c);
    dCircleS(A(BLACK, 0.4), r * 0.86, c, r * 0.12);
    if (k > 0) dArc(C(0xFFFFD54F), -90, 360 * k, false, O(c.x - r * 0.86, c.y - r * 0.86), r * 1.72, r * 1.72, r * 0.12, 'round');
    setCtx(prev);
  };
  let panelKey = '';
  const renderPanel = () => {
    const e = engine, slot = selected, t = e.towers[slot];
    const key = t ? `t${slot}:${t.level}:${e.gold >= (e.upgradeCost(slot) ?? 1e9)}` : `b${slot}:${TOWERS.map(k => e.canBuild(slot, k)).join()}`;
    if (key === panelKey && panel.innerHTML) return;
    panelKey = key;
    if (!t) {
      panel.innerHTML = `<div class="tpanel panel"><div class="t"><b>Construir torre</b><button class="x" data-close>✕</button></div><div class="kinds">
        ${TOWERS.map((k, i) => `<button data-k="${i}" ${e.canBuild(slot, k) ? '' : 'disabled'}><canvas></canvas>${k.nome}${allows(e.bonus, k) ? `<small>🪙 ${k.cost}</small>` : '<small class="lk">🔒 Reino</small>'}</button>`).join('')}
        </div><div class="hint">Arqueiros acertam voadores • Canhão faz área • Magos furam armadura • Gelo deixa lento</div></div>`;
      panel.querySelectorAll('[data-k]').forEach(b => {
        const c = b.querySelector('canvas'); sizeCanvas(c); drawTowerIcon(c, TOWERS[+b.dataset.k]);
        b.onclick = () => { if (e.build(slot, TOWERS[+b.dataset.k])) closeSel(); };
      });
    } else {
      const up = e.upgradeCost(slot);
      const dmg = damageAt(t.kind, t.level) * e.bonus.towerDamage * (t.kind.magic ? e.bonus.magicDamage : 1);
      panel.innerHTML = `<div class="tpanel panel"><div class="t"><canvas class="ic"></canvas><div class="info"><b>${t.kind.nome} • nível ${t.level}/${MAX_TOWER_LEVEL}</b><small>Dano ${Math.trunc(dmg)} • Alcance ${fmt1(rangeAt(t.kind, t.level))}</small></div><button class="x" data-close>✕</button></div>
        <div class="acts">${btn(up === null ? 'Nível máximo' : 'Melhorar 🪙 ' + up, '', `data-up ${up !== null && e.gold >= up ? '' : 'disabled'}`)}${btn('Vender +' + e.sellValue(slot), 'blue', 'data-sell')}</div></div>`;
      const ic = panel.querySelector('canvas.ic'); sizeCanvas(ic); drawTowerIcon(ic, t.kind, t.level);
      panel.querySelector('[data-up]').onclick = () => { e.upgrade(slot); panelKey = ''; renderPanel(); };
      panel.querySelector('[data-sell]').onclick = () => { e.sell(slot); closeSel(); };
    }
    panel.querySelector('[data-close]').onclick = closeSel;
  };
  const closeSel = () => { selected = null; panelKey = ''; panel.innerHTML = ''; renderHud(); };
  const select = s => { selected = s; panelKey = ''; engine.setJoystick(0, 0); attackHeld = false; renderHud(); };

  hud.addEventListener('click', ev => {
    if (ev.target.closest('[data-pause]')) setPaused(true);
    else if (ev.target.closest('[data-fast]')) { fast = !fast; Store.d.fast = fast; Store.save(); renderHud(); }
    else if (ev.target.closest('[data-wave]')) { engine.callWave(); renderHud(); }
  });
  // toque no mapa: torre/espaço ou andar
  let down = null;
  cv.addEventListener('pointerdown', ev => { down = { x: ev.clientX, y: ev.clientY, t: performance.now() }; });
  cv.addEventListener('pointerup', ev => {
    if (!down) return;
    const moved = Math.hypot(ev.clientX - down.x, ev.clientY - down.y);
    down = null;
    if (moved > 24 || engine.phase !== 'PLAYING' || paused) return;
    const r = cv.getBoundingClientRect(), d = cv.width / r.width;
    const ox = (ev.clientX - r.left) * d, oy = (ev.clientY - r.top) * d;
    let best = -1, bd = Infinity;
    engine.slots.forEach((s, i) => {
      const a = view.o(s.x, s.y, 0), b = view.o(s.x, s.y, 0.7);
      const dd = Math.min(Math.hypot(ox - a.x, oy - a.y), Math.hypot(ox - b.x, oy - b.y));
      if (dd < bd) { bd = dd; best = i; }
    });
    if (best >= 0 && bd < view.d(0.55, engine.slots[best].y)) { if (selected === best) closeSel(); else select(best); }
    else if (selected !== null) closeSel();
    else {
      const wy = view.toWorldY(oy);
      if (!isNaN(wy)) engine.moveTo(view.toWorldX(ox, wy), wy);
    }
  });
  // girar: segurar repete
  spinBtn.addEventListener('pointerdown', ev => { ev.preventDefault(); try { spinBtn.setPointerCapture(ev.pointerId); } catch (e) { /* ok */ } engine.attack(); attackHeld = true; });
  const release = () => { attackHeld = false; };
  spinBtn.addEventListener('pointerup', release); spinBtn.addEventListener('pointercancel', release); spinBtn.addEventListener('lostpointercapture', release);
  spinBtn.addEventListener('contextmenu', ev => ev.preventDefault());
  stormBtn.addEventListener('click', () => { if (engine.specialReady) engine.special(); });

  const setPaused = p => {
    if (engine.phase !== 'PLAYING') return;
    paused = p; attackHeld = false; engine.setJoystick(0, 0);
    if (p) {
      ovEl.innerHTML = `<div class="overlay"><div class="dlg panel"><h2 class="ol">Pausado</h2><div class="dim">${esc(engine.def.nome)} • ${DIFFS[diff].nome}</div><div style="height:8px"></div>
        ${btn('Continuar', '', 'data-go')}<br>${btn('Recomeçar', 'blue', 'data-re')}<br>${btn('Sair da fase', 'blue', 'data-out')}</div></div>`;
      ovEl.querySelector('[data-go]').onclick = () => setPaused(false);
      ovEl.querySelector('[data-re]').onclick = () => { run++; start(); };
      ovEl.querySelector('[data-out]').onclick = () => { leaving = true; back(); };
    } else { ovEl.innerHTML = ''; last = 0; }
  };
  onBack = () => { if (!leaving && engine.phase === 'PLAYING') { setPaused(!paused); return true; } return false; };

  const showEnd = () => {
    overlayShown = true;
    const e = engine, won = e.phase === 'WON';
    ovEl.innerHTML = `<div class="overlay"><div class="dlg panel"><h2 class="ol">${won ? 'Vitória!' : 'A muralha caiu'}</h2><div class="dim">${esc(e.def.nome)} • ${DIFFS[diff].nome}</div>
      ${won ? `<div class="big-stars">${starsTxt(e.stars())}</div>` : `<div class="dim" style="font-size:16px;margin-top:8px">Chegou até a onda ${e.wavesStarted} de ${e.totalWaves}</div>`}
      <div class="dim" style="font-size:14px">Inimigos derrotados: ${e.killed}</div>
      <div class="gold" style="font-size:20px;font-weight:700;margin-top:8px">+${e.crowns()} 👑 coroas</div>
      ${won ? '' : '<div class="dim" style="font-size:14px">Compre equipamentos, evolua o reino<br>ou tente uma dificuldade menor</div>'}
      <div style="height:8px"></div>
      ${won && level < Levels.COUNT ? btn('Próxima fase', '', 'data-next') + '<br>' : ''}
      ${btn(won ? 'Jogar de novo' : 'Tentar de novo', won ? 'blue' : '', 'data-again')}<br>${btn('Mapa', 'blue', 'data-map')}</div></div>`;
    const nx = ovEl.querySelector('[data-next]');
    if (nx) nx.onclick = () => show('play', { level: level + 1, diff: lastDiff }, false);
    ovEl.querySelector('[data-again]').onclick = () => { run++; start(); };
    ovEl.querySelector('[data-map]').onclick = back;
  };

  const frame = n => {
    if (paused) { last = 0; raf = requestAnimationFrame(frame); return; }
    if (last) {
      const raw = Math.min(0.05, (n - last) / 1000);
      if (attackHeld) engine.attack();
      engine.update(raw * (fast ? 2 : 1));
      if (engine.phase !== 'PLAYING') endT += raw;
    }
    last = n;
    setCtx(ctx);
    drawScene(engine, view, scenery, ground, selected, look, engine.time, cv.width, cv.height);
    if (engine.phase !== 'PLAYING' && !recorded) {
      recorded = true; attackHeld = false;
      Store.record(level, diff, engine.stars(), engine.crowns());
      renderHud(); showEnd();
    }
    if (n - lastHud > 50) { lastHud = n; renderHud(); }
    if (engine.phase !== 'PLAYING' && endT > 2.5) { stopped = true; return; }
    raf = requestAnimationFrame(frame);
  };
  const onVis = () => { if (document.hidden) setPaused(true); };
  const onResize = () => { resize(); };
  document.addEventListener('visibilitychange', onVis);
  window.addEventListener('resize', onResize);
  start();
  renderHud();
  raf = requestAnimationFrame(frame);
  cleanup = () => { cancelAnimationFrame(raf); document.removeEventListener('visibilitychange', onVis); window.removeEventListener('resize', onResize); };
}

history.replaceState({ s: 'menu' }, '');
show('menu', null, false);
