package br.com.muralhadoreino.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.muralhadoreino.core.*

/** Herói animado (respira e dá um golpe de vez em quando) para menu e loja. */
@Composable
fun HeroPreview(lo: Loadout, modifier: Modifier = Modifier, swingEvery: Float = 2.6f, animate: Boolean = true) {
    // parado: mostra o golpe no meio, para ver a arma
    var t by remember { mutableFloatStateOf(0f) }
    if (animate) LaunchedEffect(Unit) {
        var last = 0L
        var acc = 0f
        // 30 quadros por segundo bastam para a vitrine
        while (true) withFrameNanos { n ->
            if (last != 0L) { acc += (n - last) / 1e9f; if (acc >= 0.033f) { t += acc; acc = 0f } }
            last = n
        }
    }
    val look = remember(lo) { heroLook(lo) }
    Canvas(modifier.clipToBounds()) {
        val h = size.height
        val s = h * 0.78f / (look.h * UNIT_SCALE * 1.05f)
        val v = View(s, size.width / 2f, h * 0.9f - s * (View.A * 8f + View.B * 64f))
        val hero = Hero(WORLD_W / 2f, 8f, 100f, lo)
        val cyc = t % swingEvery
        val dur = 0.3f * lo.weapon.speed * 1.35f
        if (animate && cyc < dur * 3f) {
            hero.combo = (cyc / dur).toInt() + 1
            hero.swingDur = dur
            hero.swingT = cyc % dur
        }
        hero.faceLeft = false
        drawHumanoid(
            v, hero.x, hero.y, 0f, look,
            Pose(swing = if (hero.combo > 0) hero.combo else 0, prog = hero.swingProgress, time = t, faceLeft = false),
        )
    }
}

@Composable
fun ShopScreen(store: Store, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    tick.let { }
    store.version.let { }
    val lo = store.loadout
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        Header(store, "Loja do Herói", onBack)
        // vitrine
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(150.dp).background(Brush.radialGradient(listOf(Color(0xFF4E7A44), Color(0xFF1F2A1C))), RoundedCornerShape(20.dp))) {
                key(tick) { HeroPreview(lo, Modifier.fillMaxSize()) }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                val bonus = store.bonus()
                Stat("Dano", "${(lo.weapon.damage * bonus.heroPower).toInt()}")
                Stat("Velocidade", when { lo.weapon.speed <= 0.92f -> "Muito rápida"; lo.weapon.speed <= 1.05f -> "Rápida"; lo.weapon.speed <= 1.3f -> "Média"; else -> "Lenta" })
                Stat("Alcance", "${java.lang.String.format(java.util.Locale("pt", "BR"), "%.1f", 1.05f + lo.weapon.reach)}")
                Stat("Vida", "${(bonus.heroHp + lo.hp).toInt()}")
                Stat("Defesa", "${(lo.defense * 100).toInt()}%")
                if (lo.weapon.effect != Effect.NENHUM) Stat("Poder", when (lo.weapon.effect) { Effect.FOGO -> "🔥 Fogo"; Effect.GELO -> "❄ Gelo"; Effect.RAIO -> "⚡ Raio"; else -> "" })
            }
        }
        Spacer(Modifier.height(10.dp))
        val tabs = GearSlot.entries.map { it.nome } + "Cores"
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEachIndexed { i, name ->
                Text(
                    name,
                    Modifier.background(if (i == tab) Pal.gold else Pal.card, RoundedCornerShape(20.dp)).clickable { tab = i }.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (i == tab) Color(0xFF2A1E08) else Pal.text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tab < GearSlot.entries.size) {
                val slot = GearSlot.entries[tab]
                for (item in Gear.of(slot)) ItemCard(store, item) { tick++ }
            } else {
                ColorPicker(store, "Cor da roupa / armadura", lo.armorColor, { store.setColors(armor = it) }) { tick++ }
                ColorPicker(store, "Cor da capa", lo.capeColor, { store.setColors(cape = it) }) { tick++ }
                Text("Cada cor custa 👑 ${Gear.COLOR_COST} uma vez e vale para roupa e capa.", color = Pal.dim, fontSize = 12.sp)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Stat(name: String, value: String) {
    Row {
        Text("$name: ", color = Pal.dim, fontSize = 13.sp)
        Text(value, color = Pal.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ItemCard(store: Store, item: Item, changed: () -> Unit) {
    store.version.let { }
    store.crowns.let { }
    val lo = store.loadout
    val equipped = when (item.slot) {
        GearSlot.ARMA -> lo.weapon.id; GearSlot.ARMADURA -> lo.armor.id; GearSlot.ELMO -> lo.helm.id; GearSlot.CAPA -> lo.cape.id
    } == item.id
    val owned = store.owns(item)
    Row(
        Modifier.fillMaxWidth().background(Pal.card, RoundedCornerShape(14.dp))
            .border(2.dp, if (equipped) Pal.gold else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // miniatura: o herói usando o item
        val preview = when (item.slot) {
            GearSlot.ARMA -> lo.copy(weapon = item); GearSlot.ARMADURA -> lo.copy(armor = item)
            GearSlot.ELMO -> lo.copy(helm = item); GearSlot.CAPA -> lo.copy(cape = item)
        }
        Box(Modifier.size(70.dp).background(Color(0xFF26331F), RoundedCornerShape(12.dp))) {
            HeroPreview(preview, Modifier.fillMaxSize(), swingEvery = if (item.slot == GearSlot.ARMA) 2.2f else 999f, animate = false)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.nome, color = Pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (item.desc.isNotEmpty()) Text(item.desc, color = Pal.dim, fontSize = 12.sp)
            val stats = buildList {
                if (item.damage > 0f) add("Dano ${item.damage.toInt()}")
                if (item.reach > 0f) add("Alcance +${java.lang.String.format(java.util.Locale("pt", "BR"), "%.1f", item.reach)}")
                if (item.slot == GearSlot.ARMA) add(if (item.speed < 1f) "rápida" else if (item.speed > 1.2f) "lenta" else "normal")
                if (item.hp > 0f) add("Vida +${item.hp.toInt()}")
                if (item.defense > 0f) add("Defesa ${(item.defense * 100).toInt()}%")
            }
            if (stats.isNotEmpty()) Text(stats.joinToString(" • "), color = Pal.gold.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        when {
            equipped -> Text("Usando", color = Pal.gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            owned -> GameButton("Usar", size = 14.sp, color = Pal.cardHi, textColor = Pal.text, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { store.equip(item); changed() }
            else -> GameButton("👑 ${item.cost}", enabled = store.crowns >= item.cost, size = 14.sp, padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { if (store.buy(item)) changed() }
        }
    }
}

@Composable
private fun ColorPicker(store: Store, title: String, current: Long, apply: (Long) -> Unit, changed: () -> Unit) {
    store.version.let { }
    store.crowns.let { }
    Column(Modifier.fillMaxWidth().background(Pal.card, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(title, color = Pal.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        for (row in Gear.colors.chunked(6)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for ((name, c) in row) {
                    val owned = store.ownsColor(c)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(52.dp).clickable {
                            if (owned) { apply(c); changed() }
                            else if (store.buyColor(c)) { apply(c); changed() }
                        },
                    ) {
                        Box(
                            Modifier.size(40.dp).background(Color(c), CircleShape)
                                .border(3.dp, if (c == current) Pal.gold else Color.Black.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { if (!owned) Text("🔒", fontSize = 12.sp) }
                        Text(if (owned) name else "👑${Gear.COLOR_COST}", color = Pal.dim, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
