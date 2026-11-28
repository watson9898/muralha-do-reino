package br.com.muralhadoreino

import br.com.muralhadoreino.core.*
import org.junit.Assert.*
import org.junit.Test

class CoreTest {

    @Test fun fiftyLevelsAreValid() {
        for (n in 1..Levels.COUNT) {
            val d = Levels.get(n)
            assertTrue("fase $n espacos=${d.slots.size}", d.slots.size >= 9)
            assertEquals("fase $n termina no castelo", Levels.CASTLE, d.path.points.last())
            for (s in d.slots) assertTrue("fase $n espaco em cima do caminho", d.path.distanceTo(s.x, s.y) >= 0.9f)
            for (s in d.slots) assertFalse("fase $n espaco atras do castelo", s.y > 12.2f && kotlin.math.abs(s.x - Levels.CASTLE.x) < 2.3f)
        }
    }

    @Test fun bossesEveryTenAndMiniEveryFive() {
        assertEquals(EnemyKind.REI_TROLL, Levels.get(10).boss)
        assertEquals(EnemyKind.GOLEM, Levels.get(20).boss)
        assertEquals(EnemyKind.DRAGAO, Levels.get(30).boss)
        assertEquals(EnemyKind.CAVALEIRO_SOMBRIO, Levels.get(40).boss)
        assertEquals(EnemyKind.LORDE_DEMONIO, Levels.get(50).boss)
        assertEquals(EnemyKind.OGRO_CHEFE, Levels.get(15).boss)
        assertNull(Levels.get(7).boss)
    }

    @Test fun migrationKeepsV1StarsAsNormal() {
        val m = migrateStars("3210000000")
        val nd = Difficulty.entries.size
        assertEquals(Levels.COUNT * nd, m.length)
        assertEquals('3', m[0 * nd + Difficulty.NORMAL.ordinal])
        assertEquals('2', m[1 * nd + Difficulty.NORMAL.ordinal])
        assertEquals('1', m[2 * nd + Difficulty.NORMAL.ordinal])
        assertEquals('0', m[0 * nd + Difficulty.FACIL.ordinal])
        assertEquals(Levels.COUNT * nd, migrateStars("").count { it == '0' })
    }

    /** Fase 1: o caminho desce em x=2 de y=4 a y=8 (distância 7 a 11). Inimigo congelado na distância [d]. */
    private fun spawn(e: Engine, d: Float): Enemy {
        e.callWave(); e.update(0.001f)
        val en = e.enemies.last()
        en.slowF = 0f; en.slowT = 999f; en.hp = 1e6f
        en.dist = d
        val p = e.path.at(d); en.x = p.x; en.y = p.y
        return en
    }

    private fun engine(lo: Loadout = Loadout()) = Engine(1, loadout = lo).also { it.hero.x = 2f; it.hero.y = 7.1f }

    @Test fun heroDoesNotAttackAlone() {
        val e = engine(); val en = spawn(e, 9f)
        repeat(30) { e.update(0.1f) }
        assertEquals(1e6f, en.hp, 0.01f)
    }

    @Test fun attackHitsEnemyInReach() {
        val e = engine(); val en = spawn(e, 9f)
        e.attack(); repeat(5) { e.update(0.1f) }
        assertTrue(en.hp < 1e6f)
    }

    @Test fun attackMissesFarEnemy() {
        val e = engine(); val en = spawn(e, 2f)
        e.attack(); repeat(5) { e.update(0.1f) }
        assertEquals(1e6f, en.hp, 0.01f)
    }

    @Test fun spinHitsEnemiesAllAround() {
        val e = engine()
        val front = spawn(e, 9f)      // (2, 6): acima do herói
        val back = spawn(e, 11.8f)    // (2.8, 8): atrás, embaixo à direita
        e.attack(); repeat(5) { e.update(0.1f) }
        assertTrue(front.hp < 1e6f)
        assertTrue(back.hp < 1e6f)
    }

    @Test fun spinPushesBack() {
        val e = engine(); val en = spawn(e, 9f)
        var minDist = en.dist
        repeat(30) { e.attack(); e.update(0.05f); if (en.dist < minDist) minDist = en.dist }
        assertTrue("empurrou: $minDist", minDist < 9f)
    }

    @Test fun tapMovesHeroToTarget() {
        val e = engine()
        e.moveTo(5f, 9f)
        repeat(60) { e.update(0.05f) }
        assertEquals(5f, e.hero.x, 0.06f)
        assertEquals(9f, e.hero.y, 0.06f)
        assertFalse(e.hero.hasTarget)
    }

    @Test fun killsChargeStormThatClearsArena() {
        val e = engine()
        assertFalse(e.specialReady)
        e.callWave(); e.update(0.001f)
        // mata inimigos com o giro até encher a barra
        var guard = 0
        while (!e.specialReady && guard++ < 400) {
            val en = e.enemies.firstOrNull { it.alive } ?: run { e.debugSpawn(EnemyKind.GOBLIN); e.enemies.last() }
            en.hp = 1f; e.hero.x = en.x; e.hero.y = en.y
            e.attack(); e.update(0.25f)
        }
        assertTrue("tempestade carregada", e.specialReady)
        repeat(6) { e.debugSpawn(EnemyKind.ORC) }
        e.debugSpawn(EnemyKind.REI_TROLL)
        val boss = e.enemies.last()
        e.hero.x = 8f; e.hero.y = 12f
        assertTrue(e.special())
        assertFalse(e.specialReady)
        repeat(40) { e.update(0.1f) }
        assertTrue("orcs mortos", e.enemies.none { it.alive && it.kind == EnemyKind.ORC })
        assertTrue("chefe perdeu vida", !boss.alive || boss.hp < boss.maxHp * 0.75f)
    }

    @Test fun fireWeaponBurns() {
        val e = engine(Loadout(weapon = Gear.get("lamina_fogo"))); val en = spawn(e, 9f)
        e.attack(); repeat(4) { e.update(0.1f) }
        assertTrue(en.burnT > 0f)
    }

    @Test fun difficultyChangesEnemyHp() {
        val a = Engine(3, Difficulty.FACIL); a.callWave(); a.update(0.01f)
        val b = Engine(3, Difficulty.PESADELO); b.callWave(); b.update(0.01f)
        assertTrue(b.enemies.first().maxHp > a.enemies.first().maxHp * 2.0f)
    }
}
