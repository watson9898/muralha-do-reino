package br.com.muralhadoreino.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.muralhadoreino.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun GameScreen(level: Int, diff: Difficulty, store: Store, onExit: () -> Unit, onNext: (Int) -> Unit) {
    var run by remember { mutableIntStateOf(0) }
    val engine = remember(level, diff, run) { Engine(level, diff, store.bonus(), store.loadout, seed = level * 131 + run) }
    val scenery = remember(level) { Scenery(engine.def) }
    val look = remember { heroLook(store.loadout) }
    // frame: redesenha só o Canvas (60 qps); hud: recompõe barra e botões (20 qps)
    var frame by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableLongStateOf(0L) }
    var phase by remember(engine) { mutableStateOf(Phase.PLAYING) }
    var paused by remember { mutableStateOf(false) }
    var fast by remember { mutableStateOf(store.fast) }
    var selected by remember(engine) { mutableStateOf<Int?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val view = remember(canvasSize) { View.fit(canvasSize.width.toFloat().coerceAtLeast(1f), canvasSize.height.toFloat().coerceAtLeast(1f)) }
    var ground by remember(level) { mutableStateOf<ImageBitmap?>(null) }
    var recorded by remember(engine) { mutableStateOf(false) }
    var attackHeld by remember { mutableStateOf(false) }

    // cenário parado desenhado uma vez, fora da linha principal
    LaunchedEffect(level, canvasSize) {
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            ground = withContext(Dispatchers.Default) { buildGround(engine.def, scenery, view, canvasSize.width, canvasSize.height) }
        }
    }

    BackHandler { if (engine.phase == Phase.PLAYING) paused = !paused else onExit() }

    // ao abrir um painel os controles somem: solta joystick e ataque
    LaunchedEffect(selected) {
        if (selected != null) { engine.setJoystick(0f, 0f); attackHeld = false }
    }
    // pausa sozinho quando o app vai para o fundo
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, engine) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_STOP && engine.phase == Phase.PLAYING) {
                paused = true; attackHeld = false; engine.setJoystick(0f, 0f)
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(engine) {
        var last = 0L
        var lastHud = 0L
        var endT = 0f
        while (true) {
            // pausado: dorme até voltar (não acorda a CPU a cada quadro)
            if (paused) { snapshotFlow { paused }.first { !it }; last = 0L }
            // fase acabou e os efeitos já terminaram: para de desenhar
            if (engine.phase != Phase.PLAYING && endT > 2.5f) { phase = engine.phase; hud++; awaitCancellation() }
            withFrameNanos { n ->
                // no máximo 60 quadros por segundo (telas de 90/120 Hz não precisam do dobro de trabalho)
                if (last == 0L || n - last >= 15_000_000L) {
                    if (last != 0L) {
                        if (attackHeld) engine.attack()
                        val raw = (n - last) / 1e9f
                        engine.update(min(0.05f, raw) * if (fast) 2f else 1f)
                        if (engine.phase != Phase.PLAYING) endT += raw
                    }
                    last = n
                    frame = n
                    if (n - lastHud >= 50_000_000L) { hud = n; lastHud = n }
                    if (phase != engine.phase) phase = engine.phase
                }
            }
        }
    }

    if (phase != Phase.PLAYING && !recorded) {
        recorded = true
        attackHeld = false
        store.record(level, diff, engine.stars(), engine.crowns())
    }

    @Suppress("UNUSED_EXPRESSION") hud

    Box(Modifier.fillMaxSize().background(Color(0xFF141A12))) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(engine, view) {
                    detectTapGestures { o ->
                        if (engine.phase != Phase.PLAYING || paused) return@detectTapGestures
                        // toca no pé ou no corpo da torre/espaço
                        var best = -1; var bd = Float.MAX_VALUE
                        engine.slots.forEachIndexed { i, s ->
                            val a = v2(view, s.x, s.y, 0f); val b = v2(view, s.x, s.y, 0.7f)
                            val d = min(hypot(o.x - a.x, o.y - a.y), hypot(o.x - b.x, o.y - b.y))
                            if (d < bd) { bd = d; best = i }
                        }
                        if (best >= 0 && bd < view.d(0.55f, engine.slots[best].y)) {
                            selected = if (selected == best) null else best
                        } else if (selected != null) {
                            selected = null
                        } else {
                            // toque no chão: o herói anda até lá
                            val wy = view.toWorldY(o.y)
                            if (!wy.isNaN()) engine.moveTo(view.toWorldX(o.x, wy), wy)
                        }
                    }
                },
        ) {
            frame.let { }
            drawScene(engine, view, scenery, ground, selected, look, engine.time)
        }

        TopBar(engine, hud, fast, onPause = { paused = true }, onSpeed = { fast = !fast; store.fast = fast })
        ComboHud(engine, hud)

        // dica na primeira fase
        if (level == 1 && engine.time < 14f && phase == Phase.PLAYING) {
            Text(
                "Toque no chão para andar • GIRAR para lutar\nMate inimigos para carregar a TEMPESTADE\nToque nos círculos de pedra para construir torres",
                Modifier.align(Alignment.Center).padding(24.dp).background(Pal.panel, RoundedCornerShape(12.dp)).padding(12.dp),
                color = Pal.text, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
        }

        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()) {
            val sel = selected
            when {
                phase != Phase.PLAYING -> {}
                sel != null && engine.towers[sel] == null -> BuildPanel(engine, sel, hud) { selected = null }
                sel != null -> TowerPanel(engine, sel, hud) { selected = null }
                else -> Controls(engine, hud, onAttack = { attackHeld = it })
            }
        }

        if (paused && phase == Phase.PLAYING) {
            Overlay {
                Title("Pausado")
                Text("${engine.def.nome} • ${diff.nome}", color = Pal.dim, fontSize = 15.sp)
                Spacer(Modifier.height(20.dp))
                GameButton("Continuar", Modifier.width(230.dp)) { paused = false }
                Spacer(Modifier.height(12.dp))
                GameButton("Recomeçar", Modifier.width(230.dp), color = Pal.cardHi, textColor = Pal.text) { paused = false; run++ }
                Spacer(Modifier.height(12.dp))
                GameButton("Sair da fase", Modifier.width(230.dp), color = Pal.cardHi, textColor = Pal.text) { onExit() }
            }
        }

        if (phase != Phase.PLAYING) {
            val won = phase == Phase.WON
            Overlay {
                Title(if (won) "Vitória!" else "A muralha caiu")
                Text("${engine.def.nome} • ${diff.nome}", color = Pal.dim, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                if (won) {
                    Row { for (i in 1..3) Text(if (i <= engine.stars()) "★" else "☆", color = Pal.gold, fontSize = 46.sp) }
                } else {
                    Text("Chegou até a onda ${engine.wavesStarted} de ${engine.totalWaves}", color = Pal.dim, fontSize = 16.sp)
                }
                Text("Inimigos derrotados: ${engine.killed}", color = Pal.dim, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text("+${engine.crowns()} 👑 coroas", color = Pal.gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (!won) Text("Compre equipamentos, evolua o reino\nou tente uma dificuldade menor", color = Pal.dim, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                if (won && level < Levels.COUNT) {
                    GameButton("Próxima fase", Modifier.width(230.dp)) { onNext(level + 1) }
                    Spacer(Modifier.height(12.dp))
                }
                GameButton(
                    if (won) "Jogar de novo" else "Tentar de novo", Modifier.width(230.dp),
                    color = if (won) Pal.cardHi else Pal.gold, textColor = if (won) Pal.text else Color(0xFF2A1E08),
                ) { run++ }
                Spacer(Modifier.height(12.dp))
                GameButton("Mapa", Modifier.width(230.dp), color = Pal.cardHi, textColor = Pal.text) { onExit() }
            }
        }
    }
}

private fun v2(v: View, x: Float, y: Float, z: Float) = v.o(x, y, z)

@Composable
private fun TopBar(e: Engine, tick: Long, fast: Boolean, onPause: () -> Unit, onSpeed: () -> Unit) {
    tick.let { } // lido para redesenhar a cada quadro
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chip("♥ ${e.lives}", Pal.red)
            Spacer(Modifier.width(6.dp))
            Chip("🪙 ${e.gold}", Pal.gold)
            Spacer(Modifier.width(6.dp))
            Chip("Onda ${e.wavesStarted}/${e.totalWaves}", Pal.text)
            Spacer(Modifier.weight(1f))
            if (br.com.muralhadoreino.BuildConfig.DEBUG) {
                SmallButton("☠") {
                    val bosses = listOf(EnemyKind.OGRO_CHEFE, EnemyKind.REI_TROLL, EnemyKind.GOLEM, EnemyKind.DRAGAO, EnemyKind.CAVALEIRO_SOMBRIO, EnemyKind.LORDE_DEMONIO, EnemyKind.ESQUELETO, EnemyKind.XAMA, EnemyKind.MORCEGO, EnemyKind.LOBO, EnemyKind.ORC, EnemyKind.OGRO)
                    e.debugSpawn(bosses[e.killed.plus(e.enemies.size) % bosses.size])
                }
                Spacer(Modifier.width(6.dp))
            }
            SmallButton(if (fast) "2x" else "1x", onSpeed)
            Spacer(Modifier.width(6.dp))
            SmallButton("II", onPause)
        }
        val boss = e.bossAlive
        if (boss != null) {
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().background(Pal.panel, RoundedCornerShape(10.dp)).padding(8.dp)) {
                Text(boss.kind.nome, color = Color(0xFFFF8A80), fontSize = 14.sp, fontWeight = FontWeight.Black)
                Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFF3A0D0D), RoundedCornerShape(5.dp))) {
                    Box(Modifier.fillMaxWidth((boss.hp / boss.maxHp).coerceIn(0f, 1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFFFF5252), Color(0xFFB71C1C))), RoundedCornerShape(5.dp)))
                }
            }
        } else if (e.canCallWave) {
            Spacer(Modifier.height(6.dp))
            val label = if (e.wavesStarted == 0) "▶ Começar onda (${e.countdown.toInt() + 1}s)"
            else "▶ Próxima onda em ${e.countdown.toInt() + 1}s  +${(e.countdown * 2).toInt()}🪙"
            GameButton(label, Modifier.align(Alignment.CenterHorizontally), size = 14.sp, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { e.callWave() }
        }
    }
}

@Composable
private fun Chip(text: String, color: Color) {
    OutlinedText(
        text,
        Modifier.panelBox(Pal.card, 12.dp).padding(horizontal = 11.dp, vertical = 7.dp),
        color = color, size = 16.sp,
    )
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).glossy(Pal.cardHi, 12.dp, 4.dp).clickable(onClick = onClick).padding(bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) { OutlinedText(text, size = 16.sp) }
}

@Composable
private fun Controls(e: Engine, tick: Long, onAttack: (Boolean) -> Unit) {
    tick.let { }
    Box(Modifier.fillMaxWidth().height(130.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
        // Tempestade: enche matando inimigos
        val ready = e.specialReady
        val k = (e.hero.charge / Engine.CHARGE_MAX).coerceIn(0f, 1f)
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 108.dp, bottom = 6.dp).size(76.dp)
                .alpha(if (ready || e.stormT > 0f) 1f else 0.85f)
                .clickable(enabled = ready) { e.special() },
            contentAlignment = Alignment.Center,
        ) {
            val pulse = if (ready) 0.5f + 0.5f * kotlin.math.sin(e.time * 6f) else 0f
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                if (ready) drawCircle(Color(0xFFFFE082).copy(alpha = 0.35f * pulse), r, c)
                drawCircle(
                    if (ready) Brush.radialGradient(listOf(Color(0xFFB3E5FC), Color(0xFF3949AB)), c, r)
                    else Brush.radialGradient(listOf(Color(0xFF5C6BC0), Color(0xFF1A237E)), c, r),
                    r * 0.86f, c,
                )
                drawCircle(Color.Black.copy(alpha = 0.4f), r * 0.86f, c, style = Stroke(r * 0.12f))
                drawArc(
                    Color(0xFFFFD54F), -90f, 360f * k, false,
                    Offset(c.x - r * 0.86f, c.y - r * 0.86f), androidx.compose.ui.geometry.Size(r * 1.72f, r * 1.72f),
                    style = Stroke(r * 0.12f, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⚡", fontSize = 22.sp)
                OutlinedText(if (ready) "SOLTAR" else "${(k * 100).toInt()}%", size = 13.sp)
            }
        }
        // girar (segurar = gira sem parar)
        val spin = e.hero.spinning
        Box(
            Modifier.align(Alignment.BottomEnd).size(96.dp)
                .glossy(Color(0xFFFF4D4D), 48.dp, 7.dp, pressed = spin)
                .pointerInput(e) {
                    awaitEachGesture {
                        awaitFirstDown()
                        e.attack()
                        onAttack(true)
                        try { waitForUpOrCancellation() } finally { onAttack(false) }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌀", color = Color.White, fontSize = 28.sp)
                OutlinedText(if (e.hero.dead) "${e.hero.respawn.toInt() + 1}s" else "GIRAR", size = 14.sp)
            }
        }
    }
}

@Composable
private fun PanelBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(8.dp)
            .panelBox(Pal.card)
            .padding(12.dp),
        content = content,
    )
}

@Composable
private fun BuildPanel(e: Engine, slot: Int, tick: Long, close: () -> Unit) {
    tick.let { }
    PanelBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Construir torre", color = Pal.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("✕", color = Pal.dim, fontSize = 20.sp, modifier = Modifier.clickable { close() }.padding(horizontal = 8.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (k in TowerKind.entries) {
                val allowed = e.bonus.allows(k)
                val can = e.canBuild(slot, k)
                Column(
                    Modifier.weight(1f)
                        .alpha(if (can) 1f else 0.45f)
                        .background(Pal.card, RoundedCornerShape(12.dp))
                        .clickable(enabled = can) { if (e.build(slot, k)) close() }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.size(56.dp)) { drawTowerIcon(k) }
                    Text(k.nome, color = Pal.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (allowed) "🪙 ${k.cost}" else "🔒 Reino", color = if (allowed) Pal.gold else Pal.dim, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Arqueiros acertam voadores • Canhão faz área • Magos furam armadura • Gelo deixa lento",
            color = Pal.dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TowerPanel(e: Engine, slot: Int, tick: Long, close: () -> Unit) {
    tick.let { }
    val t = e.towers[slot] ?: return
    PanelBox {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(60.dp)) { drawTowerIcon(t.kind, t.level) }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("${t.kind.nome} • nível ${t.level}/$MAX_TOWER_LEVEL", color = Pal.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val dmg = t.kind.damageAt(t.level) * e.bonus.towerDamage * if (t.kind.magic) e.bonus.magicDamage else 1f
                Text("Dano ${dmg.toInt()} • Alcance ${java.lang.String.format(java.util.Locale("pt", "BR"), "%.1f", t.kind.rangeAt(t.level))}", color = Pal.dim, fontSize = 13.sp)
            }
            Text("✕", color = Pal.dim, fontSize = 20.sp, modifier = Modifier.clickable { close() }.padding(horizontal = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val up = e.upgradeCost(slot)
            GameButton(
                if (up == null) "Nível máximo" else "Melhorar 🪙 $up",
                Modifier.weight(1f), enabled = up != null && e.gold >= up, size = 15.sp,
            ) { e.upgrade(slot) }
            GameButton("Vender +${e.sellValue(slot)}", Modifier.weight(1f), color = Pal.cardHi, textColor = Pal.text, size = 15.sp) {
                e.sell(slot); close()
            }
        }
    }
}

@Composable
fun Overlay(content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(24.dp)
                .panelBox(Pal.card, 22.dp)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
fun Title(text: String) {
    OutlinedText(text, color = Pal.gold, size = 32.sp, align = TextAlign.Center)
}

/** Contador de golpes seguidos, estilo anime: bate grande a cada acerto. */
@Composable
private fun BoxScope.ComboHud(e: Engine, tick: Long) {
    tick.let { }
    if (e.hits < 2 || e.phase != Phase.PLAYING) return
    val since = (2f - e.hitsT).coerceIn(0f, 2f)
    val scale = if (since < 0.12f) 1.6f - since / 0.12f * 0.6f else 1f
    val fade = (e.hitsT / 0.5f).coerceIn(0f, 1f)
    val shadow = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF3E0A00), Offset(4f, 4f), 2f))
    Column(
        Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 112.dp, end = 16.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = fade; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f) },
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            "${e.hits}", style = shadow, fontSize = 46.sp, fontWeight = FontWeight.Black,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            color = when { e.hits >= 30 -> Color(0xFFFF5252); e.hits >= 15 -> Color(0xFFFF9100); else -> Color(0xFFFFD740) },
        )
        Text("HITS!", style = shadow, fontSize = 16.sp, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = Color.White)
    }
}
