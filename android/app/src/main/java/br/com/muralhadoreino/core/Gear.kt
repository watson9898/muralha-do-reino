package br.com.muralhadoreino.core

enum class Difficulty(
    val nome: String,
    val hp: Float,
    val speed: Float,
    val count: Float,
    val extraLives: Int,
    val reward: Float,
    val color: Long,
) {
    FACIL("Fácil", 0.7f, 0.9f, 0.8f, 10, 0.75f, 0xFF66BB6A),
    NORMAL("Normal", 1f, 1f, 1f, 0, 1f, 0xFFE8B84A),
    DIFICIL("Difícil", 1.25f, 1.05f, 1.1f, 0, 1.6f, 0xFFEF6C00),
    PESADELO("Pesadelo", 1.55f, 1.1f, 1.25f, 0, 2.5f, 0xFFC62828),
}

enum class GearSlot(val nome: String) { ARMA("Armas"), ARMADURA("Armaduras"), ELMO("Elmos"), CAPA("Capas") }

enum class Effect { NENHUM, FOGO, GELO, RAIO }

/** Formato da arma no desenho. */
enum class WeaponShape { ESPADA, ESPADA_LONGA, MACHADO, LANCA, MARTELO }

/** Formato do elmo no desenho. */
enum class HelmShape { NENHUM, CAPUZ, SIMPLES, PLUMAS, CHIFRES, COROA }

/**
 * Item da loja. Armas: dano, velocidade (multiplica o tempo do golpe; menor é mais rápido), alcance extra.
 * Armaduras/elmos: vida extra e defesa (fração do dano bloqueada). Capas: só visual (e um pouco de vida).
 */
class Item(
    val id: String,
    val slot: GearSlot,
    val nome: String,
    val cost: Int,
    val damage: Float = 0f,
    val speed: Float = 1f,
    val reach: Float = 0f,
    val hp: Float = 0f,
    val defense: Float = 0f,
    val effect: Effect = Effect.NENHUM,
    val weapon: WeaponShape = WeaponShape.ESPADA,
    val helm: HelmShape = HelmShape.NENHUM,
    /** cor principal do item (lâmina, metal, tecido) */
    val color: Long = 0xFFCFD8DC,
    /** cor de detalhe (cabo, enfeites) */
    val trim: Long = 0xFF6D4C33,
    val desc: String = "",
)

object Gear {
    val items: List<Item> = listOf(
        // armas
        Item("espada_curta", GearSlot.ARMA, "Espada Curta", 0, damage = 16f, speed = 1f, desc = "Rápida e confiável"),
        Item("espada_longa", GearSlot.ARMA, "Espada Longa", 250, damage = 24f, speed = 1.05f, reach = 0.2f, weapon = WeaponShape.ESPADA_LONGA, desc = "Mais dano e alcance"),
        Item("machado", GearSlot.ARMA, "Machado de Guerra", 450, damage = 36f, speed = 1.3f, weapon = WeaponShape.MACHADO, color = 0xFFB0BEC5, desc = "Lento, mas pesado"),
        Item("lanca", GearSlot.ARMA, "Lança", 600, damage = 26f, speed = 0.95f, reach = 0.55f, weapon = WeaponShape.LANCA, desc = "Acerta de longe"),
        Item("martelo", GearSlot.ARMA, "Martelo de Guerra", 900, damage = 52f, speed = 1.45f, reach = 0.1f, weapon = WeaponShape.MARTELO, color = 0xFF90A4AE, desc = "Esmaga armaduras"),
        Item("lamina_fogo", GearSlot.ARMA, "Lâmina Flamejante", 1400, damage = 40f, speed = 1f, reach = 0.25f, effect = Effect.FOGO, weapon = WeaponShape.ESPADA_LONGA, color = 0xFFFF7043, trim = 0xFF4E342E, desc = "Queima os inimigos"),
        Item("lamina_gelo", GearSlot.ARMA, "Lâmina de Gelo", 1600, damage = 38f, speed = 0.95f, reach = 0.25f, effect = Effect.GELO, weapon = WeaponShape.ESPADA_LONGA, color = 0xFF81D4FA, trim = 0xFF37474F, desc = "Congela e deixa lento"),
        Item("martelo_raio", GearSlot.ARMA, "Martelo do Trovão", 2400, damage = 70f, speed = 1.3f, reach = 0.2f, effect = Effect.RAIO, weapon = WeaponShape.MARTELO, color = 0xFFFFF176, trim = 0xFF283593, desc = "Raios saltam entre inimigos"),
        Item("espada_rei", GearSlot.ARMA, "Espada do Rei", 3600, damage = 85f, speed = 0.9f, reach = 0.35f, effect = Effect.FOGO, weapon = WeaponShape.ESPADA_LONGA, color = 0xFFFFD54F, trim = 0xFF8E24AA, desc = "A lâmina lendária"),
        // armaduras
        Item("tunica", GearSlot.ARMADURA, "Túnica", 0, desc = "Roupa simples de pano", color = 0xFF1E5AA8),
        Item("couro", GearSlot.ARMADURA, "Couro Batido", 200, hp = 80f, defense = 0.08f, color = 0xFF8D6E63, desc = "Leve e resistente"),
        Item("malha", GearSlot.ARMADURA, "Cota de Malha", 500, hp = 160f, defense = 0.16f, color = 0xFF9EA7AD, desc = "Anéis de aço"),
        Item("placas", GearSlot.ARMADURA, "Armadura de Placas", 1000, hp = 280f, defense = 0.25f, color = 0xFFCFD8DC, desc = "Aço polido"),
        Item("real", GearSlot.ARMADURA, "Armadura Real", 1800, hp = 420f, defense = 0.32f, color = 0xFFE0E0E0, trim = 0xFFFFC107, desc = "Placas com ouro"),
        Item("dragao", GearSlot.ARMADURA, "Escamas de Dragão", 3000, hp = 600f, defense = 0.4f, color = 0xFFB71C1C, trim = 0xFFFFB300, desc = "Feita de escamas"),
        // elmos
        Item("sem_elmo", GearSlot.ELMO, "Sem elmo", 0, helm = HelmShape.NENHUM),
        Item("capuz", GearSlot.ELMO, "Capuz", 60, hp = 20f, helm = HelmShape.CAPUZ, color = 0xFF4E342E, desc = "Ar de caçador"),
        Item("elmo", GearSlot.ELMO, "Elmo de Ferro", 220, hp = 60f, defense = 0.05f, helm = HelmShape.SIMPLES, color = 0xFFB0BEC5),
        Item("plumas", GearSlot.ELMO, "Elmo com Plumas", 500, hp = 100f, defense = 0.08f, helm = HelmShape.PLUMAS, color = 0xFFCFD8DC, trim = 0xFFE53935),
        Item("chifres", GearSlot.ELMO, "Elmo Viking", 800, hp = 140f, defense = 0.1f, helm = HelmShape.CHIFRES, color = 0xFF9E9E9E, trim = 0xFFFFF8E1),
        Item("coroa", GearSlot.ELMO, "Coroa de Guerra", 1500, hp = 200f, defense = 0.12f, helm = HelmShape.COROA, color = 0xFFFFC107, trim = 0xFFE53935),
        // capas
        Item("sem_capa", GearSlot.CAPA, "Sem capa", 0),
        Item("capa", GearSlot.CAPA, "Capa de Viagem", 50, hp = 10f, desc = "Esvoaça ao correr"),
        Item("capa_longa", GearSlot.CAPA, "Manto Longo", 300, hp = 40f, desc = "Manto até o chão"),
        Item("capa_real", GearSlot.CAPA, "Manto Real", 900, hp = 80f, trim = 0xFFFFC107, desc = "Com barra dourada"),
    )

    private val byId = items.associateBy { it.id }
    fun get(id: String): Item = byId[id] ?: items.first()
    fun of(slot: GearSlot) = items.filter { it.slot == slot }
    fun default(slot: GearSlot) = of(slot).first { it.cost == 0 }

    /** Cores para armadura e capa (compradas uma vez, valem para as duas). */
    val colors: List<Pair<String, Long>> = listOf(
        "Azul" to 0xFF1E5AA8, "Vermelho" to 0xFFC62828, "Verde" to 0xFF2E7D32, "Roxo" to 0xFF6A1B9A,
        "Preto" to 0xFF263238, "Branco" to 0xFFECEFF1, "Dourado" to 0xFFFFB300, "Laranja" to 0xFFEF6C00,
        "Rosa" to 0xFFD81B60, "Turquesa" to 0xFF00897B, "Marrom" to 0xFF5D4037, "Cinza" to 0xFF757575,
    )
    const val COLOR_COST = 40
}

/** O que o herói está usando. */
data class Loadout(
    val weapon: Item = Gear.default(GearSlot.ARMA),
    val armor: Item = Gear.default(GearSlot.ARMADURA),
    val helm: Item = Gear.default(GearSlot.ELMO),
    val cape: Item = Gear.default(GearSlot.CAPA),
    /** cor da roupa/detalhes da armadura */
    val armorColor: Long = 0xFF1E5AA8,
    val capeColor: Long = 0xFFC62828,
) {
    val hp get() = armor.hp + helm.hp + cape.hp
    val defense get() = (armor.defense + helm.defense).coerceAtMost(0.6f)
}
