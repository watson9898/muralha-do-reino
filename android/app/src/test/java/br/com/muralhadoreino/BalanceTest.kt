package br.com.muralhadoreino

import br.com.muralhadoreino.core.*
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Jogador automático: constrói torres, melhora, e o herói luta perto do meio do caminho.
 */
class BalanceTest {

    fun play(level: Int, d: Difficulty, b: IntArray, lo: Loadout): Engine {
        val e = Engine(level, d, Bonus.from(b), lo)
        val guard = e.path.at(e.path.length * 0.6f)
        val order = e.slots.indices.sortedByDescending { i ->
            val s = e.slots[i]
            (0..200).count { k -> e.path.at(e.path.length * k / 200f).dist(s) < 2.4f }
        }
        val kinds = listOf(TowerKind.ARQUEIROS, TowerKind.CANHAO, TowerKind.MAGO, TowerKind.GELO, TowerKind.ARQUEIROS, TowerKind.MAGO)
            .filter { e.bonus.allows(it) }
        var built = 0
        var t = 0f
        val maxTowers = minOf(12, order.size)
        while (e.phase == Phase.PLAYING && t < 4000f) {
            var acted = true
            while (acted) {
                acted = false
                if (built < maxTowers) {
                    if (e.build(order[built], kinds[built % kinds.size])) { built++; acted = true }
                } else {
                    val slot = order.take(built).filter { e.upgradeCost(it) != null }.minByOrNull { e.upgradeCost(it)!! }
                    if (slot != null && e.upgrade(slot)) acted = true
                }
            }
            val h = e.hero
            val target = e.enemies.filter { it.alive && hypot(it.x - guard.x, it.y - guard.y) < 3f }.maxByOrNull { it.dist }
            val gx = target?.x ?: guard.x
            val gy = target?.y ?: guard.y
            val dx = gx - h.x
            val dy = gy - h.y
            val dl = hypot(dx, dy)
            if (dl > 0.5f) e.setJoystick(dx / dl, dy / dl) else e.setJoystick(0f, 0f)
            if (target != null && dl < e.reach) e.attack()
            if (e.specialReady && e.enemies.count { it.alive && hypot(it.x - h.x, it.y - h.y) < 1.9f } >= 4) e.special()
            e.update(0.05f)
            t += 0.05f
        }
        return e
    }

    /** reino de quem chega na fase N jogando normalmente */
    fun expectedKingdom(level: Int) = IntArray(Building.entries.size) { ((level + 2) / 6).coerceAtMost(5) }

    /** equipamento de quem chega na fase N jogando normalmente */
    fun expectedLoadout(level: Int): Loadout {
        val weapons = Gear.of(GearSlot.ARMA)
        val armors = Gear.of(GearSlot.ARMADURA)
        val helms = Gear.of(GearSlot.ELMO)
        val tier = level / 6
        return Loadout(
            weapon = weapons[tier.coerceAtMost(weapons.lastIndex)],
            armor = armors[(tier * 2 / 3).coerceAtMost(armors.lastIndex)],
            helm = helms[(tier / 2).coerceAtMost(helms.lastIndex)],
        )
    }

    private val best = Loadout(Gear.get("espada_rei"), Gear.get("dragao"), Gear.get("coroa"))
    private val maxB = IntArray(Building.entries.size) { 5 }

    @Test fun stuckProbe() {
        val n = play(44, Difficulty.DIFICIL, maxB, best)
        println("PROBE " + n.phase + stuck(n))
    }

    @Test fun report() {
        val sb = StringBuilder()
        for (lv in 1..Levels.COUNT) {
            val d = Levels.get(lv)
            val n = play(lv, Difficulty.NORMAL, expectedKingdom(lv), expectedLoadout(lv))
            val dif = play(lv, Difficulty.DIFICIL, maxB, best)
            val pes = play(lv, Difficulty.PESADELO, maxB, best)
            sb.append("fase $lv ${d.theme.nome} [${d.nome}] esp=${d.slots.size} ondas=${d.waves.size} cam=${d.path.length.toInt()} | ")
            sb.append("normal=${n.phase}/${n.lives}(${n.stars()}) dificilMax=${dif.phase}/${dif.lives} pesadeloMax=${pes.phase}/${pes.lives}\n")
        }
        println(sb)
    }

    private fun stuck(e: Engine) = if (e.phase != Phase.PLAYING) "" else
        " [preso: ondas=${e.wavesStarted} inimigos=" + e.enemies.joinToString { "${it.kind.name}:${it.hp.toInt()}/${it.maxHp.toInt()} d=${"%.1f".format(it.dist)} b=${it.blocked}" } + " heroi=${e.hero.hp.toInt()} morto=${e.hero.dead}]"

    @Test fun level1EasyWithNothing() {
        assertTrue(play(1, Difficulty.FACIL, IntArray(Building.entries.size), Loadout()).phase == Phase.WON)
    }

    @Test fun allLevelsWinnableOnNormal() {
        // vence com o reino esperado, ou depois de evoluir um nível a mais (jogando fases antigas)
        val lost = (1..Levels.COUNT).filter { lv ->
            play(lv, Difficulty.NORMAL, expectedKingdom(lv), expectedLoadout(lv)).phase != Phase.WON &&
                play(lv, Difficulty.NORMAL, expectedKingdom(lv).map { (it + 1).coerceAtMost(5) }.toIntArray(), expectedLoadout(lv + 6)).phase != Phase.WON
        }
        assertTrue("perdeu: $lost", lost.isEmpty())
    }

    @Test fun hardAndNightmareWinnableWithNormalProgress() {
        // com o reino e o equipamento de quem joga no Normal, Difícil e Pesadelo têm que dar para vencer
        val lost = ArrayList<String>()
        for (lv in listOf(3, 6, 8, 10, 12, 15, 20, 25, 30, 40, 50)) for (d in listOf(Difficulty.DIFICIL, Difficulty.PESADELO)) {
            if (play(lv, d, expectedKingdom(lv), expectedLoadout(lv)).phase != Phase.WON) lost += "$lv/${d.name}"
        }
        assertTrue("perdeu: $lost", lost.isEmpty())
    }
}
