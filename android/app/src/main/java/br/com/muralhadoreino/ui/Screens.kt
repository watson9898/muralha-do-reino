package br.com.muralhadoreino.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.muralhadoreino.core.*
import kotlinx.coroutines.flow.first

sealed interface Screen {
    data object Menu : Screen
    data object Map : Screen
    data object Kingdom : Screen
    data object Shop : Screen
    data class Play(val level: Int, val diff: Difficulty) : Screen
}

@Composable
fun Root(store: Store, finish: () -> Unit) {
    var screen by remember { mutableStateOf<Screen>(Screen.Menu) }
    var refresh by remember { mutableIntStateOf(0) }
    var lastDiff by remember { mutableStateOf(Difficulty.NORMAL) }
    var cameFrom by remember { mutableStateOf<Screen>(Screen.Map) }
    when (val s = screen) {
        Screen.Menu -> MenuScreen(store, refresh, onPlay = { screen = Screen.Map }, onKingdom = { cameFrom = Screen.Menu; screen = Screen.Kingdom }, onShop = { cameFrom = Screen.Menu; screen = Screen.Shop }, onBack = finish)
        Screen.Map -> MapScreen(
            store, refresh,
            onPick = { lv, d -> lastDiff = d; screen = Screen.Play(lv, d) },
            onKingdom = { cameFrom = Screen.Map; screen = Screen.Kingdom }, onShop = { cameFrom = Screen.Map; screen = Screen.Shop }, onBack = { screen = Screen.Menu },
        )
        Screen.Kingdom -> KingdomScreen(store, onBack = { refresh++; screen = cameFrom })
        Screen.Shop -> ShopScreen(store, onBack = { refresh++; screen = cameFrom })
        is Screen.Play -> key(s.level, s.diff) {
            GameScreen(s.level, s.diff, store, onExit = { refresh++; screen = Screen.Map }, onNext = { screen = Screen.Play(it, lastDiff) })
        }
    }
}

@Composable
fun Header(store: Store, title: String, onBack: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Text("‹", color = Pal.gold, fontSize = 34.sp, modifier = Modifier.clickable { onBack() }.padding(end = 10.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { OutlinedText(title, color = Pal.gold, size = 26.sp) }
        OutlinedText(
            "👑 ${store.crowns}",
            Modifier.panelBox(Pal.card, 12.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            color = Pal.gold, size = 17.sp,
        )
    }
}

@Composable
private fun MenuScreen(store: Store, refresh: Int, onPlay: () -> Unit, onKingdom: () -> Unit, onShop: () -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    refresh.let { }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A3A26), Pal.bg, Color(0xFF12180F))))
            .statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(Color(0xFF4E7A44), Color(0xFF243A20))), size.minDimension / 2f)
            }
            HeroPreview(store.loadout, Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(12.dp))
        Text("Muralha do Reino", color = Pal.gold, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("Defenda o castelo com a sua espada", color = Pal.dim, fontSize = 16.sp)
        Spacer(Modifier.height(30.dp))
        GameButton("Jogar", Modifier.width(250.dp), size = 22.sp) { onPlay() }
        Spacer(Modifier.height(12.dp))
        GameButton("⚔ Loja do Herói", Modifier.width(250.dp), color = Pal.cardHi, textColor = Pal.text, size = 19.sp) { onShop() }
        Spacer(Modifier.height(12.dp))
        GameButton("🏰 Reino", Modifier.width(250.dp), color = Pal.cardHi, textColor = Pal.text, size = 19.sp) { onKingdom() }
        Spacer(Modifier.height(24.dp))
        Text("★ ${store.totalStars()} de ${Levels.COUNT * 3}    👑 ${store.crowns}", color = Pal.dim, fontSize = 15.sp)
        Text("Sem anúncios • 100% offline", color = Pal.dim.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

private val themeColor = mapOf(
    Theme.PRADARIA to Color(0xFF5E9E45), Theme.FLORESTA to Color(0xFF2E6B35), Theme.DESERTO to Color(0xFFD2A05C),
    Theme.NEVE to Color(0xFF8FB3C9), Theme.SOMBRIO to Color(0xFF8E2C2C),
)

@Composable
private fun MapScreen(
    store: Store, refresh: Int,
    onPick: (Int, Difficulty) -> Unit, onKingdom: () -> Unit, onShop: () -> Unit, onBack: () -> Unit,
) {
    var choose by remember { mutableStateOf<Int?>(null) }
    BackHandler { if (choose != null) choose = null else onBack() }
    refresh.let { }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(Pal.bg)) {
        Column(Modifier.fillMaxSize()) {
            Header(store, "Fases", onBack)
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 14.dp)) {
                for (t in Theme.entries) {
                    val col = themeColor[t]!!
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(col, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(t.nome, color = Pal.text, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    }
                    val first = t.ordinal * 10 + 1
                    for (row in 0..1) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (c in 0..4) {
                                val lv = first + row * 5 + c
                                LevelDot(store, lv, col, Modifier.weight(1f)) { choose = lv }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GameButton("⚔ Loja", Modifier.weight(1f), color = Pal.cardHi, textColor = Pal.text) { onShop() }
                GameButton("🏰 Reino", Modifier.weight(1f), color = Pal.cardHi, textColor = Pal.text) { onKingdom() }
            }
        }
        // rola até a próxima fase a jogar
        LaunchedEffect(Unit) {
            val next = (1..Levels.COUNT).lastOrNull { store.unlocked(it) } ?: 1
            val chapter = (next - 1) / 10
            val max = snapshotFlow { scroll.maxValue }.first { it != Int.MAX_VALUE }
            scroll.scrollTo((max * chapter / 4f).toInt().coerceAtMost(max))
        }
        choose?.let { lv -> DifficultyDialog(store, lv, onClose = { choose = null }, onPlay = { d -> choose = null; onPick(lv, d) }) }
    }
}

@Composable
private fun LevelDot(store: Store, lv: Int, col: Color, modifier: Modifier, onClick: () -> Unit) {
    val open = store.unlocked(lv)
    val d = Levels.get(lv)
    val best = store.bestStars(lv)
    Column(
        modifier.alpha(if (open) 1f else 0.45f)
            .panelBox(if (d.boss != null) Color(0xFF7A2A4A) else Pal.card, 14.dp)
            .clickable(enabled = open, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(40.dp).glossy(if (open) col else Pal.cardHi, 20.dp, 3.dp).padding(bottom = 3.dp), contentAlignment = Alignment.Center) {
            OutlinedText(if (open) "$lv" else "🔒", size = 16.sp)
        }
        Text(
            if (d.boss != null && open) (if (d.boss!!.name == "OGRO_CHEFE") "☠" else "👑") else (1..3).joinToString("") { if (it <= best) "★" else "☆" },
            color = if (d.boss != null) Color(0xFFFF8A80) else Pal.gold, fontSize = 13.sp,
        )
        if (d.boss != null && open) Text((1..3).joinToString("") { if (it <= best) "★" else "☆" }, color = Pal.gold, fontSize = 11.sp)
    }
}

@Composable
private fun DifficultyDialog(store: Store, lv: Int, onClose: () -> Unit, onPlay: (Difficulty) -> Unit) {
    val d = Levels.get(lv)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)).clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(20.dp).fillMaxWidth()
                .panelBox(Pal.card, 22.dp)
                .clickable(enabled = true, onClick = {})
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Fase $lv", color = Pal.dim, fontSize = 14.sp)
            OutlinedText(d.nome, color = Pal.gold, size = 26.sp, align = TextAlign.Center)
            Text("${d.theme.nome} • ${d.waves.size} ondas", color = Pal.dim, fontSize = 14.sp)
            d.boss?.let { Text("Chefe: ${it.nome}", color = Pal.red, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(14.dp))
            Text("Escolha a dificuldade", color = Pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            for (df in Difficulty.entries) {
                val st = store.stars(lv, df)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .panelBox(androidx.compose.ui.graphics.lerp(Pal.cardHi.dark(0.25f), Color(df.color), 0.18f), 14.dp)
                        .clickable { onPlay(df) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        OutlinedText(df.nome, color = Color(df.color).light(0.15f), size = 19.sp)
                        Text(
                            when (df) {
                                Difficulty.FACIL -> "Inimigos mais fracos, +10 vidas"
                                Difficulty.NORMAL -> "O desafio da fase"
                                Difficulty.DIFICIL -> "Inimigos mais fortes, rápidos e numerosos"
                                Difficulty.PESADELO -> "Brutal: inimigos bem mais fortes, rápidos e numerosos"
                            },
                            color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text((1..3).joinToString("") { if (it <= st) "★" else "☆" }, color = Pal.gold, fontSize = 16.sp)
                        Text("x${java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols(java.util.Locale("pt", "BR"))).format(df.reward)} 👑", color = Pal.gold, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Cancelar", color = Pal.dim, fontSize = 15.sp, modifier = Modifier.clickable(onClick = onClose).padding(8.dp))
        }
    }
}

@Composable
private fun KingdomScreen(store: Store, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var tick by remember { mutableIntStateOf(0) }
    tick.let { }
    store.version.let { }
    Column(Modifier.fillMaxSize().background(Pal.bg)) {
        Header(store, "Reino", onBack)
        Text(
            "Ganhe coroas nas fases (até perdendo) e evolua as construções.",
            color = Pal.dim, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (b in Building.entries) {
                val lv = store.buildings[b.ordinal]
                Column(Modifier.fillMaxWidth().background(Pal.card, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(b.nome, color = Pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text((1..b.maxLevel).joinToString(" ") { if (it <= lv) "●" else "○" }, color = Pal.gold, fontSize = 14.sp)
                    }
                    Text(b.descricao, color = Pal.dim, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    if (lv < b.maxLevel) {
                        val cost = b.cost(lv + 1)
                        GameButton(
                            "Evoluir para nível ${lv + 1} • 👑 $cost",
                            Modifier.fillMaxWidth(), enabled = store.crowns >= cost, size = 15.sp,
                            padding = PaddingValues(vertical = 10.dp),
                        ) { if (store.upgrade(b)) tick++ }
                    } else {
                        Text("Nível máximo", color = Pal.gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
            GameButton("Voltar", Modifier.fillMaxWidth()) { onBack() }
        }
    }
}
