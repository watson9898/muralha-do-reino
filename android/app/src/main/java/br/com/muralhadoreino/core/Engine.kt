package br.com.muralhadoreino.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class Tower(val slot: Int, val kind: TowerKind, val pos: P) {
    var level = 1
    var cd = 0f
    var invested = kind.cost
    var aim = 0f
    var flash = 0f
    var recoil = 0f
    var built = 0f
}

class Enemy(val kind: EnemyKind, val maxHp: Float, val id: Int) {
    var hp = maxHp
    var dist = 0f
    var x = 0f
    var y = 0f
    var slowT = 0f
    var slowF = 1f
    var burnT = 0f
    var burnDps = 0f
    var blocked = false
    var hitT = 0f
    var alive = true
    var walk = 0f
    var faceLeft = false
    var atk = 0f
    /** animação do ataque (1 -> 0) */
    var atkAnim = 0f
    var special = 0f
    var pushCd = 0f
    /** recuo visual ao apanhar (só desenho) */
    var kbx = 0f
    var kby = 0f
}

class Corpse(val kind: EnemyKind, val x: Float, val y: Float, val faceLeft: Boolean, val id: Int) { var t = 0f }

class Shot(
    val kind: TowerKind,
    var x: Float, var y: Float,
    val target: Enemy?,
    var tx: Float, var ty: Float,
    val damage: Float,
    val slow: Float,
    /** projétil do dragão contra o herói */
    val hostile: Boolean = false,
) {
    var done = false
    val sx = x
    val sy = y
    var travelled = 0f
}

enum class PType { SPARK, DUST, SMOKE, FIRE, ICE, MAGIC, COIN, BOLT, HEAL }

class Particle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val life: Float, val size: Float, val color: Long, val type: PType,
) { var t = 0f }

/** [kind]: 0 aviso, 1 dano, 2 dano crítico. */
class FloatText(var x: Float, var y: Float, val text: String, val color: Long, val big: Boolean = false, val kind: Int = 0, val vx: Float = 0f) { var t = 0f }

/** Estrela de impacto de um golpe (estilo anime). */
class Impact(val x: Float, val y: Float, val crit: Boolean, val seed: Int) { var t = 0f }
class Blast(val x: Float, val y: Float, val r: Float, val color: Long) { var t = 0f }
class Bolt(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val seed: Int) { var t = 0f }

/** Golpe da Tempestade: raio (instantâneo) ou meteoro (cai do céu) sobre um inimigo. */
class Strike(var x: Float, var y: Float, val meteor: Boolean, val target: Enemy?, val seed: Int) {
    var t = 0f
    var hit = false
    val impact get() = if (meteor) 0.55f else 0.1f
}

class Hero(var x: Float, var y: Float, val maxHp: Float, val loadout: Loadout) {
    var hp = maxHp
    var jx = 0f
    var jy = 0f
    var faceX = 1f
    var faceY = 0f
    var faceLeft = false
    var dead = false
    var respawn = 0f
    var specialCd = 0f
    var fighting = false
    var hurtT = 0f
    var sinceHit = 10f
    var walk = 0f
    var speedNow = 0f

    /** golpe atual do combo: 0 parado, 1..3 */
    var combo = 0
    var swingT = 0f
    var swingDur = 0f
    var hitDone = true
    var queued = false
    var comboWindow = 0f
    /** giro do ataque (1 -> 0) */
    var spin = 0f
    var spinT = 1f
    var spinDur = 0f
    var spinHit = true
    /** destino do toque na tela */
    var tx = 0f
    var ty = 0f
    var hasTarget = false
    /** carga da Tempestade (0..CHARGE_MAX) */
    var charge = 0f

    val spinning get() = spinT < spinDur

    val swinging get() = combo > 0 && swingT < swingDur
    val swingProgress get() = if (swingDur <= 0f) 1f else (swingT / swingDur).coerceIn(0f, 1f)
}

enum class Phase { PLAYING, WON, LOST }

class Engine(
    val levelNumber: Int,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val bonus: Bonus = Bonus(),
    val loadout: Loadout = Loadout(),
    seed: Int = levelNumber,
) {
    val def = Levels.get(levelNumber)
    val path = def.path
    val slots = def.slots
    val totalWaves = def.waves.size
    private val rnd = Random(seed)

    var gold = bonus.startGold
    var lives = max(5, bonus.lives + difficulty.extraLives)
    val maxLives = lives
    var phase = Phase.PLAYING
    var time = 0f

    var wavesStarted = 0
    var countdown = FIRST_WAIT
    var killed = 0
    var shake = 0f

    val towers = arrayOfNulls<Tower>(slots.size)
    val enemies = ArrayList<Enemy>()
    val corpses = ArrayList<Corpse>()
    val shots = ArrayList<Shot>()
    val texts = ArrayList<FloatText>()
    val blasts = ArrayList<Blast>()
    val bolts = ArrayList<Bolt>()
    val particles = ArrayList<Particle>()
    val strikes = ArrayList<Strike>()
    /** tempo restante da Tempestade */
    var stormT = 0f
    private var stormAcc = 0f
    private val stormHit = HashSet<Int>()
    /** clarão branco na tela (1 -> 0) */
    var flash = 0f
    val impacts = ArrayList<Impact>()
    /** pausinha de impacto: o jogo congela por um instante ao acertar */
    var hitStop = 0f
    /** golpes seguidos do herói (zera se ficar 2 s sem acertar) */
    var hits = 0
    var hitsT = 0f
    var bestHits = 0

    private val home = path.at(path.length - 1.6f)
    val hero = Hero(home.x + 0.8f, home.y - 0.4f, bonus.heroHp + loadout.hp, loadout)

    val weaponDamage = loadout.weapon.damage * bonus.heroPower
    val reach = 1.05f + loadout.weapon.reach
    private val enemyHit = sqrt(difficulty.hp)

    private class Spawn(val at: Float, val kind: EnemyKind, val wave: Int)
    private val queue = ArrayList<Spawn>()
    private var nextId = 0

    val spawningDone get() = wavesStarted >= totalWaves && queue.isEmpty()
    val canCallWave get() = phase == Phase.PLAYING && wavesStarted < totalWaves
    val bossAlive get() = enemies.firstOrNull { it.alive && it.kind.boss }

    // ---------------- torres ----------------

    fun canBuild(slot: Int, k: TowerKind) = towers[slot] == null && bonus.allows(k) && gold >= k.cost

    fun build(slot: Int, k: TowerKind): Boolean {
        if (!canBuild(slot, k)) return false
        gold -= k.cost
        towers[slot] = Tower(slot, k, slots[slot])
        val p = slots[slot]
        repeat(14) { dust(p.x, p.y, 0.5f) }
        return true
    }

    fun upgradeCost(slot: Int): Int? {
        val t = towers[slot] ?: return null
        if (t.level >= MAX_TOWER_LEVEL) return null
        return t.kind.upgradeCost(t.level + 1)
    }

    fun upgrade(slot: Int): Boolean {
        val t = towers[slot] ?: return false
        val c = upgradeCost(slot) ?: return false
        if (gold < c) return false
        gold -= c
        t.invested += c
        t.level++
        t.flash = 0.6f
        repeat(16) { emit(t.pos.x, t.pos.y, 0.8f, PType.MAGIC, 0xFFFFE082, 0.9f, spread = 0.6f) }
        return true
    }

    fun sellValue(slot: Int) = towers[slot]?.let { (it.invested * 0.6f).toInt() } ?: 0

    fun sell(slot: Int) {
        val t = towers[slot] ?: return
        val v = sellValue(slot)
        gold += v
        towers[slot] = null
        repeat(14) { dust(t.pos.x, t.pos.y, 0.5f) }
        texts += FloatText(t.pos.x, t.pos.y, "+$v", 0xFFFFD54F)
    }

    // ---------------- herói ----------------

    /** Joystick: vetor de -1..1 em cada eixo. */
    fun setJoystick(x: Float, y: Float) {
        val l = hypot(x, y)
        if (l > 1f) { hero.jx = x / l; hero.jy = y / l } else { hero.jx = x; hero.jy = y }
        if (l > 0.12f) hero.hasTarget = false
    }

    /** Toque na tela: o herói anda até o ponto (x, y) do mundo. */
    fun moveTo(x: Float, y: Float) {
        val h = hero
        if (h.dead || phase != Phase.PLAYING) return
        h.tx = x.coerceIn(0.35f, WORLD_W - 0.35f)
        h.ty = y.coerceIn(1.2f, WORLD_H - 0.5f)
        h.hasTarget = true
    }

    /** Botão Atacar: o herói gira com a arma e acerta todos em volta. Segurar repete. */
    fun attack() {
        val h = hero
        if (h.dead || phase != Phase.PLAYING || h.spinning) return
        h.spinDur = SPIN_TIME * loadout.weapon.speed
        h.spinT = 0f
        h.spinHit = false
        h.spin = 1f
    }

    /** Alcance do giro (raio em volta do herói). */
    val spinReach get() = reach + 0.35f

    private fun showDamage(e: Enemy, amount: Float, crit: Boolean) {
        if (amount <= 0f) return
        hits++; hitsT = 2f
        if (hits > bestHits) bestHits = hits
        impacts += Impact(e.x, e.y, crit, rnd.nextInt())
        if (texts.size < 80) texts += FloatText(
            e.x + (rnd.nextFloat() - 0.5f) * 0.3f, e.y - 0.1f,
            if (crit) "${amount.toInt()}!" else "${amount.toInt()}",
            if (crit) 0xFFFFD740 else 0xFFFFFFFF, kind = if (crit) 2 else 1, vx = (rnd.nextFloat() - 0.5f) * 1.2f,
        )
    }

    private fun applySpin() {
        val h = hero
        val dmg = weaponDamage * SPIN_MULT
        val w = loadout.weapon
        var any = false
        var critAny = false
        val r = spinReach
        for (e in enemies) {
            if (!e.alive) continue
            if (hypot(e.x - h.x, e.y - h.y) > r + e.kind.radius) continue
            any = true
            val crit = rnd.nextFloat() < CRIT_CHANCE
            val before = e.hp
            hurt(e, dmg * if (crit) 2f else 1f, magic = false, pierce = if (w.weapon == WeaponShape.MARTELO) 0.5f else 0f, charge = 1f)
            showDamage(e, before - e.hp, crit)
            if (crit) critAny = true
            val dl = hypot(e.x - h.x, e.y - h.y).coerceAtLeast(0.01f)
            e.kbx = (e.x - h.x) / dl * 0.22f; e.kby = (e.y - h.y) / dl * 0.22f
            repeat(6) { emit(e.x, e.y, 0.35f, PType.SPARK, 0xFFFFF59D, 0.35f, spread = 2.5f) }
            when (w.effect) {
                Effect.FOGO -> { e.burnT = 3f; e.burnDps = dmg * 0.25f; repeat(5) { emit(e.x, e.y, 0.3f, PType.FIRE, 0xFFFF7043, 0.6f) } }
                Effect.GELO -> { e.slowT = 2f; e.slowF = min(e.slowF, 0.5f); repeat(5) { emit(e.x, e.y, 0.3f, PType.ICE, 0xFFB3E5FC, 0.6f) } }
                Effect.RAIO -> chain(e, dmg * 0.5f)
                Effect.NENHUM -> {}
            }
            if (e.alive && e.pushCd <= 0f) {
                e.pushCd = 3f
                e.dist = max(0f, e.dist - if (e.kind.boss) 0.08f else 0.3f)
                val p = path.at(e.dist); e.x = p.x; e.y = p.y
            }
        }
        shake = max(shake, if (critAny) 0.3f else if (any) 0.18f else 0.06f)
        if (any) hitStop = max(hitStop, if (critAny) 0.09f else 0.05f)
        for (i in 0 until 14) {
            val a = i / 14f * 6.283f
            particles += Particle(h.x + cos(a) * r * 0.8f, h.y + sin(a) * r * 0.8f, 0.05f, cos(a) * 1.2f, sin(a) * 1.2f, 0.3f, 0.35f, 0.06f, 0xFFD7C4A0, PType.DUST)
        }
    }

    private fun chain(from: Enemy, dmg: Float) {
        var last = from
        val used = hashSetOf(from.id)
        repeat(2) {
            val next = enemies.filter { it.alive && it.id !in used && hypot(it.x - last.x, it.y - last.y) < 2.2f }
                .minByOrNull { hypot(it.x - last.x, it.y - last.y) } ?: return
            bolts += Bolt(last.x, last.y, next.x, next.y, rnd.nextInt())
            hurt(next, dmg, magic = true)
            used += next.id
            last = next
        }
    }

    val specialReady get() = !hero.dead && hero.charge >= CHARGE_MAX && stormT <= 0f

    /** Especial Tempestade: raios e meteoros caem sobre todos os inimigos da arena. */
    fun special(): Boolean {
        if (!specialReady || phase != Phase.PLAYING) return false
        hero.charge = 0f
        stormT = STORM_TIME
        stormAcc = 0f
        stormHit.clear()
        flash = 0.7f
        shake = max(shake, 0.5f)
        texts += FloatText(WORLD_W / 2f, WORLD_H * 0.4f, "TEMPESTADE!", 0xFFFFE082, big = true)
        return true
    }

    private fun updateStorm(dt: Float) {
        if (stormT > 0f) {
            stormT -= dt
            stormAcc += dt
            while (stormAcc >= 0.06f) {
                stormAcc -= 0.06f
                val alvo = enemies.filter { it.alive && it.id !in stormHit }
                if (alvo.isNotEmpty()) {
                    val e = alvo[rnd.nextInt(alvo.size)]
                    stormHit += e.id
                    strikes += Strike(e.x, e.y, rnd.nextFloat() < 0.5f, e, rnd.nextInt())
                } else if (rnd.nextFloat() < 0.6f) {
                    strikes += Strike(0.8f + rnd.nextFloat() * (WORLD_W - 1.6f), 2f + rnd.nextFloat() * (WORLD_H - 3f), rnd.nextFloat() < 0.6f, null, rnd.nextInt())
                }
            }
        }
        for (s in strikes) {
            s.t += dt
            val tg = s.target
            if (!s.hit && tg != null && tg.alive) { s.x = tg.x; s.y = tg.y }
            if (!s.hit && s.t >= s.impact) {
                s.hit = true
                if (tg != null && tg.alive) {
                    val before = tg.hp
                    if (tg.kind.boss) hurt(tg, tg.maxHp * STORM_BOSS, magic = true, charge = 0f)
                    else hurt(tg, tg.hp + 1f, magic = true, charge = 0f)
                    if (texts.size < 80) texts += FloatText(tg.x, tg.y - 0.1f, "${(before - tg.hp).toInt()}!", 0xFFFF9100, kind = 2, vx = (rnd.nextFloat() - 0.5f) * 1.2f)
                    impacts += Impact(tg.x, tg.y, true, rnd.nextInt())
                }
                if (s.meteor) {
                    blasts += Blast(s.x, s.y, 0.9f, 0xFFFF6D00)
                    repeat(8) { emit(s.x, s.y, 0.2f, PType.FIRE, 0xFFFF7043, 0.7f, spread = 1.4f) }
                    repeat(5) { dust(s.x, s.y, 1f) }
                    shake = max(shake, 0.25f)
                } else {
                    blasts += Blast(s.x, s.y, 0.6f, 0xFFB3E5FC)
                    repeat(6) { emit(s.x, s.y, 0.2f, PType.SPARK, 0xFFFFF59D, 0.4f, spread = 2.5f) }
                    flash = max(flash, 0.25f)
                }
            }
        }
        strikes.removeAll { it.hit && it.t > it.impact + 0.3f }
    }

    /** Chama a próxima onda antes da hora; ganha ouro pelo tempo adiantado. */
    fun callWave() {
        if (!canCallWave) return
        val bonusGold = (countdown * 2f).toInt()
        if (bonusGold > 0 && wavesStarted > 0) {
            gold += bonusGold
            texts += FloatText(path.points[1].x.coerceIn(1f, 8f), 2f, "+$bonusGold", 0xFFFFD54F)
        }
        startWave()
    }

    private fun startWave() {
        val w = wavesStarted
        val wave = def.waves[w]
        for (g in wave.groups) {
            val count = if (g.kind.boss) g.count else max(1, Math.round(g.count * difficulty.count))
            val interval = g.interval * g.count / count
            for (i in 0 until count) queue += Spawn(time + g.delay + i * interval, g.kind, w)
        }
        queue.sortBy { it.at }
        wavesStarted++
        countdown = if (wavesStarted < totalWaves) WAVE_GAP + wave.groups.maxOf { it.delay + it.count * it.interval } else 0f
    }

    /** Só para a versão de teste: faz um inimigo aparecer na entrada agora. */
    fun debugSpawn(kind: EnemyKind) {
        val e = Enemy(kind, kind.hp * (if (kind.boss) Levels.bossHpScale(levelNumber) else 1f), nextId++)
        val p = path.at(0f); e.x = p.x; e.y = p.y
        enemies += e
    }

    // ---------------- simulação ----------------

    fun update(dtIn: Float) {
        var left = dtIn
        if (hitStop > 0f && phase == Phase.PLAYING) {
            val c = min(hitStop, left)
            hitStop -= c; left -= c
        }
        while (left > 0f && phase == Phase.PLAYING) {
            val dt = min(left, 1f / 60f)
            step(dt)
            left -= dt
        }
        if (phase != Phase.PLAYING) effects(dtIn)
    }

    private fun step(dt: Float) {
        time += dt

        if (wavesStarted < totalWaves) {
            countdown -= dt
            if (countdown <= 0f) startWave()
        }
        while (queue.isNotEmpty() && queue[0].at <= time) {
            val s = queue.removeAt(0)
            val scale = if (s.kind.boss) Levels.bossHpScale(levelNumber) else Levels.hpScale(levelNumber, s.wave)
            val e = Enemy(s.kind, s.kind.hp * scale * difficulty.hp, nextId++)
            val p = path.at(0f); e.x = p.x; e.y = p.y
            enemies += e
            if (s.kind.boss) {
                shake = 0.6f
                texts += FloatText(4.5f, 4f, s.kind.nome.uppercase() + "!", 0xFFFF5252, big = true)
            }
        }

        updateHero(dt)
        updateEnemies(dt)
        updateTowers(dt)
        updateShots(dt)
        updateStorm(dt)
        if (hitsT > 0f) { hitsT -= dt; if (hitsT <= 0f) hits = 0 }
        effects(dt)

        enemies.removeAll { !it.alive }

        if (lives <= 0) { lives = 0; phase = Phase.LOST }
        else if (spawningDone && enemies.isEmpty()) phase = Phase.WON
    }

    private fun updateHero(dt: Float) {
        val h = hero
        if (h.specialCd > 0f) h.specialCd -= dt
        if (h.hurtT > 0f) h.hurtT -= dt
        h.sinceHit += dt
        if (h.dead) {
            h.respawn -= dt
            if (h.respawn <= 0f) {
                h.dead = false; h.hp = h.maxHp
                h.x = home.x; h.y = home.y
                repeat(20) { emit(h.x, h.y, 0.5f, PType.MAGIC, 0xFF90CAF9, 0.8f, spread = 0.8f) }
            }
            return
        }
        // giro
        if (h.spinning) {
            h.spinT += dt
            h.spin = (1f - h.spinT / h.spinDur).coerceAtLeast(0f)
            if (!h.spinHit && h.spinT >= h.spinDur * 0.35f) { h.spinHit = true; applySpin() }
        } else h.spin = 0f
        // movimento: joystick (testes) ou destino do toque
        var mx = h.jx; var my = h.jy
        var jl = hypot(mx, my)
        var maxStep = Float.MAX_VALUE
        if (jl <= 0.12f && h.hasTarget) {
            val dx = h.tx - h.x; val dy = h.ty - h.y
            val d = hypot(dx, dy)
            if (d < 0.05f) { h.hasTarget = false; jl = 0f }
            else { mx = dx / d; my = dy / d; jl = 1f; maxStep = d }
        }
        if (jl > 0.12f) {
            val sp = HERO_SPEED * jl * if (h.spinning) 0.6f else 1f
            val stp = min(sp * dt, maxStep)
            h.x = (h.x + mx / jl * stp).coerceIn(0.35f, WORLD_W - 0.35f)
            h.y = (h.y + my / jl * stp).coerceIn(1.2f, WORLD_H - 0.5f)
            h.faceX = mx / jl; h.faceY = my / jl
            h.faceLeft = h.faceX < -0.05f || (h.faceLeft && h.faceX < 0.05f)
            h.walk += dt * sp
            h.speedNow = sp
            if (rnd.nextFloat() < dt * 8f) dust(h.x, h.y, 0.15f)
        } else h.speedNow = 0f
        if (!h.fighting && h.sinceHit > 3f) h.hp = min(h.maxHp, h.hp + 12f * dt)
    }

    private fun updateEnemies(dt: Float) {
        val h = hero
        var blocking = 0
        h.fighting = false
        for (e in enemies) {
            if (!e.alive) continue
            if (e.hitT > 0f) e.hitT -= dt
            if (e.kbx != 0f || e.kby != 0f) {
                val k = max(0f, 1f - dt * 10f)
                e.kbx *= k; e.kby *= k
                if (abs(e.kbx) + abs(e.kby) < 0.002f) { e.kbx = 0f; e.kby = 0f }
            }
            if (e.pushCd > 0f) e.pushCd -= dt
            if (e.atkAnim > 0f) e.atkAnim = max(0f, e.atkAnim - dt * 3f)
            if (e.slowT > 0f) { e.slowT -= dt; if (e.slowT <= 0f) e.slowF = 1f }
            if (e.burnT > 0f) {
                e.burnT -= dt
                hurt(e, e.burnDps * dt, magic = true, flash = false)
                if (rnd.nextFloat() < dt * 10f) emit(e.x, e.y, 0.4f, PType.FIRE, 0xFFFF7043, 0.5f, spread = 0.3f)
                if (!e.alive) continue
            }
            // poderes especiais
            e.special += dt
            when (e.kind) {
                EnemyKind.XAMA -> if (e.special > 3f) {
                    e.special = 0f
                    for (o in enemies) if (o.alive && o !== e && hypot(o.x - e.x, o.y - e.y) < 1.6f) {
                        o.hp = min(o.maxHp, o.hp + o.maxHp * if (o.kind.boss) 0.02f else 0.07f)
                        emit(o.x, o.y, 0.5f, PType.HEAL, 0xFF69F0AE, 0.7f, spread = 0.2f)
                    }
                    blasts += Blast(e.x, e.y, 1.6f, 0xFF69F0AE)
                }
                EnemyKind.DRAGAO -> if (e.special > 3f && !h.dead && hypot(h.x - e.x, h.y - e.y) < 3f) {
                    e.special = 0f
                    shots += Shot(TowerKind.CANHAO, e.x, e.y - 0.6f, null, h.x, h.y, 45f * enemyHit, 1f, hostile = true)
                }
                else -> if (e.kind.boss && e.special > 6f && !h.dead && hypot(h.x - e.x, h.y - e.y) < 1.8f) {
                    e.special = 0f
                    e.atkAnim = 1f
                    hurtHero(e.kind.hit * 0.6f * enemyHit)
                    shake = max(shake, 0.5f)
                    blasts += Blast(e.x, e.y, 1.8f, 0xFFBCAAA4)
                    repeat(18) { dust(e.x, e.y, 0.9f) }
                }
            }
            e.blocked = false
            val canBlock = !h.dead && h.speedNow < 0.3f && !e.kind.flying && blocking < 3 && hypot(e.x - h.x, e.y - h.y) < HERO_BLOCK + e.kind.radius * 0.5f
            if (canBlock) {
                e.blocked = true
                blocking++
                h.fighting = true
                e.faceLeft = h.x < e.x
                e.atk += dt
                if (e.atk >= 1f) {
                    e.atk = 0f
                    e.atkAnim = 1f
                    hurtHero(e.kind.hit * enemyHit)
                }
            } else {
                val sp = e.kind.speed * e.slowF * difficulty.speed
                e.dist += sp * dt
                e.walk += dt * sp
                val px = e.x
                val p = path.at(e.dist); e.x = p.x; e.y = p.y
                if (e.x < px - 0.001f) e.faceLeft = true else if (e.x > px + 0.001f) e.faceLeft = false
                if (!e.kind.flying && rnd.nextFloat() < dt * (if (e.kind.boss) 10f else 1.2f)) dust(e.x, e.y, if (e.kind.boss) 0.4f else 0.15f)
                if (e.dist >= path.length) {
                    e.alive = false
                    lives -= e.kind.lifeCost
                    shake = max(shake, 0.2f)
                    texts += FloatText(e.x, e.y - 0.5f, "-${e.kind.lifeCost} ♥", 0xFFFF5252)
                }
            }
        }
        if (!h.dead && h.hp <= 0f) {
            h.dead = true; h.hp = 0f; h.respawn = HERO_RESPAWN; h.hasTarget = false; h.spinT = h.spinDur
            texts += FloatText(h.x, h.y - 0.6f, "Herói caiu!", 0xFFFF8A80)
            repeat(16) { emit(h.x, h.y, 0.4f, PType.SMOKE, 0xFF9E9E9E, 0.9f, spread = 0.8f) }
        }
    }

    private fun hurtHero(dmg: Float) {
        val h = hero
        if (h.dead) return
        h.hp -= dmg * (1f - loadout.defense)
        h.hurtT = 0.18f
        h.sinceHit = 0f
        repeat(3) { emit(h.x, h.y, 0.5f, PType.SPARK, 0xFFFF8A65, 0.3f, spread = 2f) }
    }

    private fun updateTowers(dt: Float) {
        for (t in towers) {
            if (t == null) continue
            if (t.flash > 0f) t.flash -= dt
            if (t.recoil > 0f) t.recoil = max(0f, t.recoil - dt * 5f)
            t.built += dt
            t.cd -= dt
            if (t.cd > 0f) continue
            val range = t.kind.rangeAt(t.level)
            var best: Enemy? = null
            for (e in enemies) {
                if (!e.alive) continue
                if (e.kind.flying && !t.kind.hitsAir) continue
                if (hypot(e.x - t.pos.x, e.y - t.pos.y) > range) continue
                if (best == null || e.dist > best.dist) best = e
            }
            val target = best ?: continue
            t.cd = t.kind.cooldown
            t.recoil = 1f
            t.aim = atan2(target.y - t.pos.y, target.x - t.pos.x)
            var dmg = t.kind.damageAt(t.level) * bonus.towerDamage
            if (t.kind.magic) dmg *= bonus.magicDamage
            val slow = if (t.kind == TowerKind.GELO) bonus.iceSlow - 0.05f * (t.level - 1) else 1f
            val homing = t.kind != TowerKind.CANHAO
            val mz = 1.0f
            shots += Shot(t.kind, t.pos.x, t.pos.y - mz * 0.3f, if (homing) target else null, target.x, target.y, dmg, slow)
            when (t.kind) {
                TowerKind.CANHAO -> { repeat(5) { emit(t.pos.x + cos(t.aim) * 0.35f, t.pos.y + sin(t.aim) * 0.35f, 0.75f, PType.SMOKE, 0xFFBDBDBD, 0.7f, spread = 0.4f) } }
                TowerKind.MAGO -> emit(t.pos.x, t.pos.y, 1.5f, PType.MAGIC, 0xFFE1BEE7, 0.4f, spread = 0.5f)
                else -> {}
            }
        }
    }

    private fun updateShots(dt: Float) {
        for (s in shots) {
            if (s.hostile) {
                val dx = s.tx - s.x; val dy = s.ty - s.y
                val d = hypot(dx, dy); val stp = 5f * dt
                if (rnd.nextFloat() < 0.6f) emit(s.x, s.y, 0.6f, PType.FIRE, 0xFFFF7043, 0.4f, spread = 0.2f)
                if (d <= stp + 0.05f) {
                    s.done = true
                    blasts += Blast(s.tx, s.ty, 0.8f, 0xFFFF7043)
                    if (!hero.dead && hypot(hero.x - s.tx, hero.y - s.ty) < 0.8f) hurtHero(s.damage)
                } else { s.x += dx / d * stp; s.y += dy / d * stp }
                continue
            }
            val tg = s.target
            if (tg != null && tg.alive) { s.tx = tg.x; s.ty = tg.y }
            val dx = s.tx - s.x; val dy = s.ty - s.y
            val d = hypot(dx, dy)
            val stp = s.kind.shotSpeed * dt
            s.travelled += stp
            if (s.kind == TowerKind.MAGO && rnd.nextFloat() < 0.5f) emit(s.x, s.y, 0.5f, PType.MAGIC, 0xFFCE93D8, 0.3f, spread = 0.1f)
            if (s.kind == TowerKind.GELO && rnd.nextFloat() < 0.4f) emit(s.x, s.y, 0.5f, PType.ICE, 0xFFB3E5FC, 0.3f, spread = 0.1f)
            if (d <= stp + 0.05f) {
                s.done = true
                hit(s)
            } else {
                s.x += dx / d * stp; s.y += dy / d * stp
            }
        }
        shots.removeAll { it.done }
    }

    private fun hit(s: Shot) {
        val k = s.kind
        if (k.splash > 0f) {
            blasts += Blast(s.tx, s.ty, k.splash, if (k == TowerKind.GELO) 0xFF81D4FA else 0xFFFF8A3D)
            if (k == TowerKind.CANHAO) {
                shake = max(shake, 0.12f)
                repeat(8) { emit(s.tx, s.ty, 0.2f, PType.FIRE, 0xFFFFB74D, 0.45f, spread = 1.5f) }
                repeat(6) { emit(s.tx, s.ty, 0.3f, PType.SMOKE, 0xFF757575, 0.9f, spread = 0.6f) }
            } else repeat(8) { emit(s.tx, s.ty, 0.2f, PType.ICE, 0xFFE1F5FE, 0.5f, spread = 1.2f) }
            for (e in enemies) {
                if (!e.alive) continue
                if (e.kind.flying && !k.hitsAir) continue
                if (hypot(e.x - s.tx, e.y - s.ty) <= k.splash + e.kind.radius) {
                    hurt(e, s.damage, k.magic)
                    if (s.slow < 1f) { e.slowT = 1.6f; e.slowF = min(e.slowF, max(MIN_SLOW, s.slow)) }
                }
            }
        } else {
            val tg = s.target
            if (tg != null && tg.alive) {
                hurt(tg, s.damage, k.magic)
                if (k == TowerKind.MAGO) repeat(5) { emit(tg.x, tg.y, 0.4f, PType.MAGIC, 0xFFE1BEE7, 0.4f, spread = 1f) }
            }
        }
    }

    /** [charge]: quanto a morte enche a barra da Tempestade (herói 1, torres 0,5). */
    private fun hurt(e: Enemy, dmg: Float, magic: Boolean, pierce: Float = 0f, flash: Boolean = true, charge: Float = 0.5f) {
        if (!e.alive) return
        e.hp -= if (magic) dmg else dmg * (1f - e.kind.armor * (1f - pierce))
        if (flash) e.hitT = 0.12f
        if (e.hp <= 0f) {
            e.alive = false
            gold += e.kind.gold
            killed++
            val h = hero
            if (charge > 0f && h.charge < CHARGE_MAX) {
                h.charge = min(CHARGE_MAX, h.charge + charge)
                if (h.charge >= CHARGE_MAX) texts += FloatText(h.x, h.y - 1.2f, "TEMPESTADE PRONTA!", 0xFFFFE082, big = true)
            }
            corpses += Corpse(e.kind, e.x, e.y, e.faceLeft, e.id)
            texts += FloatText(e.x, e.y - 0.4f, "+${e.kind.gold}", 0xFFFFD54F)
            particles += Particle(e.x, e.y, 0.5f, 0f, 0f, 3f, 0.7f, 0.12f, 0xFFFFD54F, PType.COIN)
            repeat(if (e.kind.boss) 30 else 6) { emit(e.x, e.y, 0.3f, PType.SMOKE, 0xFFE0E0E0, 0.8f, spread = if (e.kind.boss) 1.5f else 0.6f) }
            if (e.kind.boss) shake = 0.8f
        }
    }

    // ---------------- efeitos ----------------

    private fun emit(x: Float, y: Float, z: Float, type: PType, color: Long, life: Float, spread: Float = 0.8f) {
        if (particles.size >= MAX_PARTICLES) return
        val a = rnd.nextFloat() * 6.283f
        val s = rnd.nextFloat() * spread
        val vz = when (type) {
            PType.SMOKE, PType.FIRE, PType.HEAL, PType.MAGIC -> 0.6f + rnd.nextFloat() * 0.8f
            PType.SPARK -> 1f + rnd.nextFloat() * 2f
            else -> rnd.nextFloat() * 0.5f
        }
        particles += Particle(x, y, z, cos(a) * s, sin(a) * s * 0.6f, vz, life * (0.7f + rnd.nextFloat() * 0.6f), 0.05f + rnd.nextFloat() * 0.06f, color, type)
    }

    private fun dust(x: Float, y: Float, spread: Float) = emit(x, y, 0.05f, PType.DUST, 0xFFD7C4A0, 0.6f, spread)

    private fun effects(dt: Float) {
        shake = max(0f, shake - dt * 1.8f)
        this.flash = max(0f, this.flash - dt * 2.5f)
        for (t in texts) {
            t.t += dt
            if (t.kind == 0) t.y -= dt * 0.8f
            else { t.x += t.vx * dt * max(0f, 1f - t.t * 1.5f); t.y -= dt * 0.35f }
        }
        for (i in impacts) i.t += dt
        impacts.removeAll { it.t > 0.22f }
        texts.removeAll { it.t > (if (it.big) 2f else 1.1f) }
        for (b in blasts) b.t += dt
        blasts.removeAll { it.t > 0.4f }
        for (b in bolts) b.t += dt
        bolts.removeAll { it.t > 0.25f }
        for (c in corpses) c.t += dt
        corpses.removeAll { it.t > 1.2f }
        for (p in particles) {
            p.t += dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            when (p.type) {
                PType.SPARK, PType.DUST, PType.ICE -> p.vz -= 6f * dt
                PType.COIN -> p.vz -= 5f * dt
                else -> { p.vx *= 0.97f; p.vy *= 0.97f }
            }
            if (p.z < 0f) { p.z = 0f; p.vz = 0f; p.vx *= 0.7f; p.vy *= 0.7f }
        }
        particles.removeAll { it.t > it.life }
    }

    /** Estrelas da vitória: 3 sem perder quase nada, 2 com metade das vidas, 1 com o resto. */
    fun stars(): Int = when {
        phase != Phase.WON -> 0
        lives >= maxLives * 0.9f -> 3
        lives >= maxLives * 0.5f -> 2
        else -> 1
    }

    /** Coroas ganhas no fim da partida (também se perder, para poder evoluir). */
    fun crowns(): Int = when (phase) {
        Phase.WON -> ((40 + levelNumber * 12 + stars() * 12) * difficulty.reward).toInt()
        Phase.LOST -> ((5 + (wavesStarted - 1).coerceAtLeast(0) * 3) * difficulty.reward).toInt()
        Phase.PLAYING -> 0
    }

    companion object {
        const val FIRST_WAIT = 25f
        const val WAVE_GAP = 8f
        const val HERO_SPEED = 3.3f
        const val HERO_BLOCK = 0.55f
        const val HERO_RESPAWN = 10f
        /** duração do giro (multiplicada pela velocidade da arma) */
        const val SPIN_TIME = 0.4f
        const val SPIN_MULT = 1.45f
        const val CRIT_CHANCE = 0.18f
        /** pontos de morte para encher a Tempestade */
        const val CHARGE_MAX = 25f
        const val STORM_TIME = 2.2f
        /** fração da vida de um chefe tirada pela Tempestade */
        const val STORM_BOSS = 0.3f
        const val MAX_PARTICLES = 220
        /** lentidão máxima: inimigo nunca anda a menos de 35% */
        const val MIN_SLOW = 0.35f
    }
}
