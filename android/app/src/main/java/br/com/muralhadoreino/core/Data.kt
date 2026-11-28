package br.com.muralhadoreino.core

/** Mundo em unidades: 9 de largura x 16 de altura (retrato). y cresce para baixo; o castelo fica embaixo. */
const val WORLD_W = 9f
const val WORLD_H = 16f
const val MAX_TOWER_LEVEL = 4

enum class TowerKind(
    val nome: String,
    val cost: Int,
    val range: Float,
    val cooldown: Float,
    val damage: Float,
    /** raio da explosão; 0 = alvo único */
    val splash: Float,
    /** dano mágico ignora armadura */
    val magic: Boolean,
    val hitsAir: Boolean,
    val shotSpeed: Float,
    val color: Long,
) {
    ARQUEIROS("Arqueiros", 70, 2.7f, 0.55f, 8f, 0f, false, true, 11f, 0xFF3E8E41),
    CANHAO("Canhão", 110, 2.3f, 1.7f, 28f, 0.95f, false, false, 6.5f, 0xFF6B6B6B),
    MAGO("Magos", 130, 2.5f, 1.15f, 24f, 0f, true, true, 9f, 0xFF7B4BC9),
    GELO("Gelo", 90, 2.2f, 1.0f, 4f, 0.7f, true, true, 8f, 0xFF4FB3D9);

    fun upgradeCost(toLevel: Int) = (cost * 0.75f * toLevel).toInt()
    fun damageAt(level: Int) = damage * (1f + 0.6f * (level - 1))
    fun rangeAt(level: Int) = range + 0.22f * (level - 1)
}

/** Como o inimigo é desenhado. */
enum class Body { HUMANOID, WOLF, BAT, GOLEM, DRAGON }

enum class EnemyKind(
    val nome: String,
    val hp: Float,
    val speed: Float,
    val armor: Float,
    val gold: Int,
    val lifeCost: Int,
    val flying: Boolean,
    val radius: Float,
    /** dano de cada ataque no herói quando bloqueado (1 ataque por segundo) */
    val hit: Float,
    val color: Long,
    val shape: Body,
    val boss: Boolean = false,
) {
    GOBLIN("Goblin", 38f, 1.1f, 0f, 5, 1, false, 0.22f, 6f, 0xFF7CB342, Body.HUMANOID),
    LOBO("Lobo", 30f, 1.9f, 0f, 5, 1, false, 0.22f, 8f, 0xFF8D8D8D, Body.WOLF),
    ORC("Orc", 115f, 0.8f, 0.3f, 11, 1, false, 0.28f, 14f, 0xFF4E7D3A, Body.HUMANOID),
    MORCEGO("Morcego", 45f, 1.35f, 0f, 7, 1, true, 0.22f, 0f, 0xFF5D4A72, Body.BAT),
    ESQUELETO("Esqueleto", 70f, 1.0f, 0.5f, 8, 1, false, 0.24f, 9f, 0xFFE8E2CF, Body.HUMANOID),
    XAMA("Xamã", 90f, 0.85f, 0.1f, 14, 1, false, 0.25f, 8f, 0xFF8E5BB5, Body.HUMANOID),
    OGRO("Ogro", 420f, 0.55f, 0.4f, 28, 3, false, 0.38f, 30f, 0xFFB07A4F, Body.HUMANOID),
    OGRO_CHEFE("Ogro Chefe", 1500f, 0.5f, 0.45f, 90, 8, false, 0.48f, 55f, 0xFF9C5B33, Body.HUMANOID, boss = true),
    REI_TROLL("Rei Troll", 2400f, 0.38f, 0.35f, 220, 12, false, 0.55f, 80f, 0xFF3F6E6E, Body.HUMANOID, boss = true),
    GOLEM("Golem de Pedra", 4200f, 0.33f, 0.6f, 260, 12, false, 0.6f, 100f, 0xFF8C8577, Body.GOLEM, boss = true),
    DRAGAO("Dragão Jovem", 3600f, 0.5f, 0.25f, 300, 12, true, 0.6f, 0f, 0xFFC0392B, Body.DRAGON, boss = true),
    CAVALEIRO_SOMBRIO("Cavaleiro Sombrio", 5200f, 0.45f, 0.55f, 340, 12, false, 0.5f, 120f, 0xFF2C2C3A, Body.HUMANOID, boss = true),
    LORDE_DEMONIO("Lorde Demônio", 7000f, 0.4f, 0.4f, 500, 12, false, 0.65f, 150f, 0xFF8E1B1B, Body.HUMANOID, boss = true),
}

/** Construções do reino, compradas com coroas entre as fases. */
enum class Building(val nome: String, val descricao: String, val maxLevel: Int) {
    FERRARIA("Ferraria", "+10% de dano das torres por nível", 5),
    TORRE_MAGOS("Torre dos Magos", "Nível 1 libera a torre de Magos; depois +12% de dano mágico", 5),
    POCO_GELADO("Poço Gelado", "Nível 1 libera a torre de Gelo; depois gelo mais forte", 5),
    QUARTEL("Quartel", "Herói com mais vida e mais força", 5),
    TESOURO("Tesouro", "+35 de ouro inicial por nível", 5),
    MURALHA("Muralha", "+3 vidas por nível", 5);

    fun cost(toLevel: Int) = 30 + toLevel * toLevel * 25
}

/** Bônus calculados a partir dos níveis das construções. */
data class Bonus(
    val towerDamage: Float = 1f,
    val magicDamage: Float = 1f,
    val mage: Boolean = false,
    val ice: Boolean = false,
    val iceSlow: Float = 0.5f,
    val heroHp: Float = 260f,
    val heroPower: Float = 1f,
    val startGold: Int = 240,
    val lives: Int = 20,
) {
    fun allows(k: TowerKind) = when (k) {
        TowerKind.MAGO -> mage
        TowerKind.GELO -> ice
        else -> true
    }

    companion object {
        fun from(levels: IntArray): Bonus {
            fun l(b: Building) = levels[b.ordinal]
            return Bonus(
                towerDamage = 1f + 0.10f * l(Building.FERRARIA),
                magicDamage = 1f + 0.12f * (l(Building.TORRE_MAGOS) - 1).coerceAtLeast(0),
                mage = l(Building.TORRE_MAGOS) >= 1,
                ice = l(Building.POCO_GELADO) >= 1,
                iceSlow = 0.5f - 0.05f * (l(Building.POCO_GELADO) - 1).coerceAtLeast(0),
                heroHp = 260f + 70f * l(Building.QUARTEL),
                heroPower = 1f + 0.15f * l(Building.QUARTEL),
                startGold = 240 + 35 * l(Building.TESOURO),
                lives = 20 + 3 * l(Building.MURALHA),
            )
        }
    }
}
