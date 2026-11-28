package br.com.muralhadoreino.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Estrelas da v1 (uma por fase, 10 fases) viram estrelas no Normal da v2 (4 por fase). */
fun migrateStars(v1: String): String {
    val nd = Difficulty.entries.size
    val out = CharArray(Levels.COUNT * nd) { '0' }
    for (i in v1.indices) if (i < Levels.COUNT) out[i * nd + Difficulty.NORMAL.ordinal] = v1[i]
    return String(out)
}

/** Progresso local: estrelas por fase e dificuldade, coroas, reino e equipamentos. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("muralha_reino", Context.MODE_PRIVATE)
    private val nd = Difficulty.entries.size
    private val stars = IntArray(Levels.COUNT * nd)
    val buildings = IntArray(Building.entries.size)
    private val owned = HashSet<String>()
    private val ownedColors = HashSet<Long>()

    private var crownsState by mutableIntStateOf(prefs.getInt("coroas", 0))

    /** Coroas: estado do Compose (as telas se atualizam sozinhas) e salvo no aparelho. */
    var crowns: Int
        get() = crownsState
        set(v) { crownsState = v; prefs.edit().putInt("coroas", v).apply() }

    /** Muda a cada compra/evolução; as telas leem para se redesenhar. */
    var version by mutableIntStateOf(0)
        private set

    var fast: Boolean
        get() = prefs.getBoolean("rapido", false)
        set(v) { prefs.edit().putBoolean("rapido", v).apply() }

    var loadout: Loadout by mutableStateOf(Loadout())
        private set

    init {
        var s = prefs.getString("estrelas2", null)
        if (s == null) {
            s = migrateStars(prefs.getString("estrelas", "") ?: "")
            prefs.edit().putString("estrelas2", s).apply()
        }
        for (i in s.indices) if (i < stars.size) stars[i] = (s[i] - '0').coerceIn(0, 3)
        val b = prefs.getString("reino", "") ?: ""
        for (i in b.indices) if (i < buildings.size) buildings[i] = (b[i] - '0').coerceIn(0, 9)
        owned += (prefs.getString("itens", "") ?: "").split(',').filter { it.isNotBlank() }
        GearSlot.entries.forEach { owned += Gear.default(it).id }
        ownedColors += (prefs.getString("cores", "") ?: "").split(',').mapNotNull { it.toLongOrNull() }
        ownedColors += 0xFF1E5AA8
        ownedColors += 0xFFC62828
        loadout = Loadout(
            weapon = saved(GearSlot.ARMA),
            armor = saved(GearSlot.ARMADURA),
            helm = saved(GearSlot.ELMO),
            cape = saved(GearSlot.CAPA),
            armorColor = prefs.getLong("cor_armadura", 0xFF1E5AA8),
            capeColor = prefs.getLong("cor_capa", 0xFFC62828),
        )
    }

    private fun saved(slot: GearSlot): Item {
        val id = prefs.getString("eq_${slot.name}", null)
        return Gear.of(slot).firstOrNull { it.id == id && it.id in owned } ?: Gear.default(slot)
    }

    fun stars(level: Int, d: Difficulty) = stars[(level - 1) * nd + d.ordinal]
    fun bestStars(level: Int) = Difficulty.entries.maxOf { stars(level, it) }
    fun totalStars() = (1..Levels.COUNT).sumOf { bestStars(it) }
    fun unlocked(level: Int) = level == 1 || bestStars(level - 1) > 0
    fun bonus() = Bonus.from(buildings)

    fun record(level: Int, d: Difficulty, s: Int, earned: Int) {
        val i = (level - 1) * nd + d.ordinal
        if (s > stars[i]) {
            stars[i] = s
            prefs.edit().putString("estrelas2", stars.joinToString("")).apply()
        }
        crowns += earned
    }

    fun canUpgrade(b: Building): Boolean {
        val l = buildings[b.ordinal]
        return l < b.maxLevel && crowns >= b.cost(l + 1)
    }

    fun upgrade(b: Building): Boolean {
        if (!canUpgrade(b)) return false
        val l = buildings[b.ordinal]
        crowns -= b.cost(l + 1)
        buildings[b.ordinal] = l + 1
        prefs.edit().putString("reino", buildings.joinToString("")).apply()
        version++
        return true
    }

    /** Só na versão de teste: libera todas as fases e dá coroas. */
    fun debugUnlock() {
        if (prefs.getBoolean("teste_liberado", false)) return
        for (lv in 1..Levels.COUNT) stars[(lv - 1) * nd + Difficulty.NORMAL.ordinal] = 1
        prefs.edit().putString("estrelas2", stars.joinToString("")).putBoolean("teste_liberado", true).apply()
        crowns = 99999
    }

    // ---------------- loja ----------------

    fun owns(item: Item) = item.id in owned
    fun ownsColor(c: Long) = c in ownedColors

    fun buy(item: Item): Boolean {
        if (owns(item) || crowns < item.cost) return false
        crowns -= item.cost
        owned += item.id
        prefs.edit().putString("itens", owned.joinToString(",")).apply()
        version++
        equip(item)
        return true
    }

    fun equip(item: Item) {
        if (!owns(item)) return
        loadout = when (item.slot) {
            GearSlot.ARMA -> loadout.copy(weapon = item)
            GearSlot.ARMADURA -> loadout.copy(armor = item)
            GearSlot.ELMO -> loadout.copy(helm = item)
            GearSlot.CAPA -> loadout.copy(cape = item)
        }
        prefs.edit().putString("eq_${item.slot.name}", item.id).apply()
    }

    fun buyColor(c: Long): Boolean {
        if (ownsColor(c) || crowns < Gear.COLOR_COST) return false
        crowns -= Gear.COLOR_COST
        ownedColors += c
        prefs.edit().putString("cores", ownedColors.joinToString(",")).apply()
        version++
        return true
    }

    fun setColors(armor: Long = loadout.armorColor, cape: Long = loadout.capeColor) {
        loadout = loadout.copy(armorColor = armor, capeColor = cape)
        prefs.edit().putLong("cor_armadura", armor).putLong("cor_capa", cape).apply()
    }
}
