package br.com.muralhadoreino.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import br.com.muralhadoreino.core.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private val textPaint = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
}
private val strokePaint = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
}

/** Desenha a cena inteira de um quadro. */
fun DrawScope.drawScene(e: Engine, v: View, sc: Scenery, ground: ImageBitmap?, selected: Int?, look: Look, now: Float) {
    val sh = e.shake
    val dx = if (sh > 0f) (sin(now * 91f) * sh * 14f) else 0f
    val dy = if (sh > 0f) (cos(now * 77f) * sh * 10f) else 0f
    translate(dx, dy) {
        if (ground != null) drawImage(ground) else drawRect(sc.pal.grass)

        // destaque do espaço escolhido e alcance
        if (selected != null) {
            val s = e.slots[selected]
            val t = e.towers[selected]
            val r = t?.kind?.rangeAt(t.level) ?: 2.5f
            drawRangeEllipse(v, s.x, s.y, r)
            val pulse = 0.5f + 0.5f * sin(now * 6f)
            val rw = v.d(0.5f, s.y)
            val o = v.o(s.x, s.y)
            drawOval(Color(0xFFFFE082).copy(alpha = 0.5f + 0.4f * pulse), Offset(o.x - rw, o.y - rw * 0.45f), Size(rw * 2, rw * 0.9f), style = Stroke(3f))
        }
        // "+" nos espaços vazios
        e.slots.forEachIndexed { i, s ->
            if (e.towers[i] == null) {
                val o = v.o(s.x, s.y, 0.02f); val u = v.d(0.14f, s.y)
                val a = if (i == selected) 1f else 0.6f
                drawLine(Color(0xFFF3E9D2).copy(alpha = a), Offset(o.x - u, o.y - u * 0.3f), Offset(o.x + u, o.y - u * 0.3f), 4f, StrokeCap.Round)
                drawLine(Color(0xFFF3E9D2).copy(alpha = a), Offset(o.x, o.y - u * 0.8f), Offset(o.x, o.y + u * 0.2f), 4f, StrokeCap.Round)
            }
        }

        // objetos em pé, de trás para a frente
        val list = ArrayList<Pair<Float, DrawScope.() -> Unit>>(120)
        for (p in sc.props) list += p.y to { drawProp(v, sc, p, now) }
        for (t in e.towers) if (t != null) list += t.pos.y to { drawTower(v, t, now) }
        for (c in e.corpses) list += c.y to { drawCorpse(v, c, now) }
        for (en in e.enemies) if (en.alive) list += (en.y + if (en.kind.flying) 0.6f else 0f) to { drawEnemy(v, en, now) }
        list += e.hero.y to { drawHero(v, e.hero, now, look) }
        list += Levels.CASTLE.y to { drawCastle(v, Levels.CASTLE.x, Levels.CASTLE.y, now) }
        lowDetail = e.enemies.size > 22
        list.sortBy { it.first }
        for ((_, f) in list) f()

        for (s in e.shots) drawShot(v, s, now)
        for (b in e.bolts) drawBolt(v, b)
        for (b in e.blasts) drawBlast(v, b)
        for (s in e.strikes) drawStrike(v, s)
        for (i in e.impacts) drawImpact(v, i)
        for (p in e.particles) drawParticle(v, p, now)
        drawWeather(v, sc, now)
        drawTexts(v, e)
    }
    if (e.stormT > 0f) drawSpeedLines(now, minOf(1f, e.stormT / 0.4f))
    // céu escurece durante a Tempestade e pisca a cada raio
    if (e.stormT > 0f) drawRect(Color(0xFF0D1030).copy(alpha = (0.35f * minOf(1f, e.stormT / 0.4f)).coerceIn(0f, 0.35f)))
    if (e.flash > 0f) drawRect(Color.White.copy(alpha = (e.flash * 0.6f).coerceIn(0f, 0.6f)))
}

fun DrawScope.drawRangeEllipse(v: View, x: Float, y: Float, r: Float) {
    val path = Path()
    for (i in 0..48) {
        val a = i / 48f * 6.283f
        val px = x + cos(a) * r; val py = y + sin(a) * r
        val o = v.o(px, py)
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    path.close()
    drawPath(path, Color.White.copy(alpha = 0.12f))
    drawPath(path, Color.White.copy(alpha = 0.6f), style = Stroke(3f))
}

// ---------------- cenário ----------------

private fun DrawScope.drawProp(v: View, sc: Scenery, p: Prop, now: Float) {
    val u = v.d(1f, p.y) * p.size
    val o = v.o(p.x, p.y)
    val pal = sc.pal
    val w = u * 0.045f
    val sway = sin(now * 1.3f + p.seed % 100) * u * 0.02f
    drawOval(Color.Black.copy(alpha = 0.25f), Offset(o.x - u * 0.34f + u * 0.1f, o.y - u * 0.09f), Size(u * 0.74f, u * 0.2f))
    when (sc.def.theme) {
        Theme.DESERTO -> when (p.type) {
            0 -> { // cacto
                val c = pal.leaf
                inkLine(c.dark(0.05f), Offset(o.x - u * 0.24f, o.y - u * 0.52f), Offset(o.x - u * 0.24f, o.y - u * 0.3f), u * 0.11f, w)
                inkLine(c.dark(0.05f), Offset(o.x - u * 0.24f, o.y - u * 0.3f), Offset(o.x - u * 0.05f, o.y - u * 0.3f), u * 0.11f, w)
                inkLine(c, Offset(o.x + u * 0.22f, o.y - u * 0.62f), Offset(o.x + u * 0.22f, o.y - u * 0.4f), u * 0.11f, w)
                inkLine(c, Offset(o.x + u * 0.22f, o.y - u * 0.4f), Offset(o.x + u * 0.05f, o.y - u * 0.4f), u * 0.11f, w)
                inkRound(side(c, o.x - u * 0.1f, o.x + u * 0.1f), Offset(o.x - u * 0.1f, o.y - u * 0.8f), Size(u * 0.2f, u * 0.8f), u * 0.1f, w)
                for (i in 0..2) drawLine(c.dark(0.3f), Offset(o.x + (i - 1) * u * 0.05f, o.y - u * 0.7f), Offset(o.x + (i - 1) * u * 0.05f, o.y - u * 0.05f), w * 0.4f)
                inkCircle(Color(0xFFFF6FA0), u * 0.045f, Offset(o.x, o.y - u * 0.82f), w * 0.7f)
            }
            1 -> rock(o, u, Color(0xFFD39A5E), w)
            else -> { // ossada
                inkOval(Color(0xFFF5EEDC), Offset(o.x - u * 0.2f, o.y - u * 0.14f), Size(u * 0.32f, u * 0.16f), w)
                for (i in 0..3) inkLine(Color(0xFFEDE3CB), Offset(o.x - u * 0.15f + i * u * 0.08f, o.y - u * 0.1f), Offset(o.x - u * 0.12f + i * u * 0.08f, o.y - u * 0.3f), u * 0.035f, w * 0.7f)
            }
        }
        else -> when (p.type) {
            0, 1 -> if (sc.def.theme == Theme.NEVE || (sc.def.theme == Theme.FLORESTA && p.type == 1)) pine(o, u, pal, sway, sc.def.theme == Theme.NEVE, w)
                else if (sc.def.theme == Theme.SOMBRIO) deadTree(o, u, sway, w) else roundTree(o, u, pal, sway, w, p.seed)
            else -> rock(o, u, if (sc.def.theme == Theme.SOMBRIO) Color(0xFF5E5262) else if (sc.def.theme == Theme.NEVE) Color(0xFFA9B6C2) else Color(0xFFADA79A), w, snow = sc.def.theme == Theme.NEVE)
        }
    }
}

private fun DrawScope.rock(o: Offset, u: Float, c: Color, w: Float, snow: Boolean = false) {
    val r = Path().apply {
        moveTo(o.x - u * 0.3f, o.y); lineTo(o.x - u * 0.26f, o.y - u * 0.2f); lineTo(o.x - u * 0.06f, o.y - u * 0.34f)
        lineTo(o.x + u * 0.18f, o.y - u * 0.26f); lineTo(o.x + u * 0.3f, o.y - u * 0.04f); quadraticTo(o.x, o.y + u * 0.06f, o.x - u * 0.3f, o.y); close()
    }
    ink(r, side(c, o.x - u * 0.3f, o.x + u * 0.3f), w)
    // faceta de cima clara
    val f = Path().apply {
        moveTo(o.x - u * 0.22f, o.y - u * 0.19f); lineTo(o.x - u * 0.06f, o.y - u * 0.3f); lineTo(o.x + u * 0.14f, o.y - u * 0.23f); lineTo(o.x - u * 0.02f, o.y - u * 0.15f); close()
    }
    drawPath(f, c.light(0.3f))
    drawLine(shadeOf(c), Offset(o.x + u * 0.05f, o.y - u * 0.15f), Offset(o.x + u * 0.12f, o.y - u * 0.02f), w * 0.6f, StrokeCap.Round)
    if (snow) inkOval(Color.White, Offset(o.x - u * 0.2f, o.y - u * 0.37f), Size(u * 0.34f, u * 0.13f), w * 0.6f)
}

private fun DrawScope.roundTree(o: Offset, u: Float, pal: Palette, sway: Float, w: Float, seed: Int) {
    val trunk = pal.trunk.light(0.15f)
    inkRound(side(trunk, o.x - u * 0.07f, o.x + u * 0.07f), Offset(o.x - u * 0.07f, o.y - u * 0.5f), Size(u * 0.14f, u * 0.5f), u * 0.04f, w)
    val c = Offset(o.x + sway, o.y - u * 0.74f)
    val leaf = pal.leaf.light(0.08f)
    // copa em cachos: contorno de todos primeiro, depois as cores (fica uma silhueta só)
    val blobs = listOf(
        Triple(-0.2f, 0.06f, 0.22f), Triple(0.2f, 0.06f, 0.22f), Triple(0f, -0.14f, 0.26f), Triple(0f, 0.1f, 0.24f),
    )
    for ((bx, by, br) in blobs) drawCircle(INK, u * br + w / 2f, Offset(c.x + bx * u, c.y + by * u))
    for ((bx, by, br) in blobs) drawCircle(shadeOf(leaf), u * br, Offset(c.x + bx * u, c.y + by * u))
    for ((bx, by, br) in blobs) drawCircle(leaf, u * br * 0.86f, Offset(c.x + bx * u - u * br * 0.12f, c.y + by * u - u * br * 0.12f))
    drawCircle(leaf.light(0.22f), u * 0.13f, Offset(c.x - u * 0.06f, c.y - u * 0.2f))
    drawCircle(Color.White.copy(alpha = 0.45f), u * 0.045f, Offset(c.x - u * 0.1f, c.y - u * 0.26f))
    // frutinhas de vez em quando
    if (seed % 3 == 0) for (i in 0..2) inkCircle(Color(0xFFFF5252), u * 0.035f, Offset(c.x + (i - 1) * u * 0.15f, c.y + u * (0.05f + (i % 2) * 0.08f)), w * 0.6f)
}

private fun DrawScope.pine(o: Offset, u: Float, pal: Palette, sway: Float, snow: Boolean, w: Float) {
    inkRound(pal.trunk.light(0.1f), Offset(o.x - u * 0.06f, o.y - u * 0.28f), Size(u * 0.12f, u * 0.28f), u * 0.03f, w)
    val leaf = pal.leaf.light(0.05f)
    for (i in 0..2) {
        val base = o.y - u * (0.22f + i * 0.27f)
        val hw = u * (0.4f - i * 0.09f)
        val top = base - u * 0.46f
        val sx = sway * (i + 1) * 0.6f
        val tri = Path().apply {
            moveTo(o.x - hw + sx * 0.3f, base); quadraticTo(o.x + sx * 0.3f, base + u * 0.08f, o.x + hw + sx * 0.3f, base)
            lineTo(o.x + sx, top); close()
        }
        ink(tri, side(leaf, o.x - hw, o.x + hw), w)
        if (snow) {
            val cap = Path().apply { moveTo(o.x - hw * 0.5f + sx * 0.6f, base - u * 0.2f); lineTo(o.x + sx, top); lineTo(o.x + hw * 0.5f + sx * 0.6f, base - u * 0.2f); quadraticTo(o.x + sx * 0.6f, base - u * 0.14f, o.x - hw * 0.5f + sx * 0.6f, base - u * 0.2f); close() }
            drawPath(cap, Color.White)
        } else drawLine(Color.White.copy(alpha = 0.3f), Offset(o.x - hw * 0.5f, base - u * 0.06f), Offset(o.x + sx - u * 0.03f, top + u * 0.1f), w * 0.6f, StrokeCap.Round)
    }
}

private fun DrawScope.deadTree(o: Offset, u: Float, sway: Float, w: Float) {
    val c = Color(0xFF4A3A44)
    inkLine(c, o, Offset(o.x + sway, o.y - u * 0.9f), u * 0.1f, w)
    inkLine(c, Offset(o.x + sway * 0.5f, o.y - u * 0.5f), Offset(o.x - u * 0.3f + sway, o.y - u * 0.8f), u * 0.055f, w)
    inkLine(c, Offset(o.x + sway * 0.7f, o.y - u * 0.65f), Offset(o.x + u * 0.28f + sway, o.y - u * 1.0f), u * 0.055f, w)
    inkLine(c, Offset(o.x - u * 0.3f + sway, o.y - u * 0.8f), Offset(o.x - u * 0.38f + sway, o.y - u * 1.0f), u * 0.035f, w)
    drawLine(c.light(0.25f), Offset(o.x - u * 0.02f, o.y - u * 0.05f), Offset(o.x - u * 0.02f + sway, o.y - u * 0.8f), w * 0.6f, StrokeCap.Round)
}

// ---------------- castelo ----------------

private val CASTLE_STONE = Color(0xFFE3D5B8)
private val ROYAL = Color(0xFF3A63C9)
private val GOLD = Color(0xFFFFC233)

private fun DrawScope.flag(px: Float, top: Float, u: Float, w: Float, now: Float, ph: Float, c: Color, len: Float = 0.5f) {
    inkLine(Color(0xFF6D4C33), Offset(px, top + u * 0.5f), Offset(px, top), u * 0.04f, w * 0.7f)
    inkCircle(GOLD, u * 0.05f, Offset(px, top - u * 0.02f), w * 0.6f)
    val wave = sin(now * 5f + ph) * u * 0.05f
    val fl = Path().apply {
        moveTo(px, top + u * 0.04f)
        quadraticTo(px + u * len * 0.5f, top + u * 0.04f + wave, px + u * len, top + u * 0.1f)
        lineTo(px + u * len * 0.82f, top + u * 0.19f)
        lineTo(px + u * len, top + u * 0.28f)
        quadraticTo(px + u * len * 0.5f, top + u * 0.3f - wave, px, top + u * 0.3f); close()
    }
    ink(fl, vert(c, top, top + u * 0.3f), w * 0.7f)
    drawLine(GOLD, Offset(px + u * 0.02f, top + u * 0.27f), Offset(px + u * len * 0.5f, top + u * 0.28f - wave * 0.6f), w * 0.5f)
}

/** Ameias: dentes de pedra arredondados em cima de uma parede. */
private fun DrawScope.merlons(l: Float, r: Float, y: Float, n: Int, u: Float, w: Float, c: Color) {
    val step = (r - l) / n
    for (i in 0 until n) {
        val bx = l + i * step + step * 0.12f
        inkRound(vert(c, y - u * 0.2f, y), Offset(bx, y - u * 0.2f), Size(step * 0.76f, u * 0.22f), u * 0.04f, w)
        drawRect(Color.White.copy(alpha = 0.3f), Offset(bx + step * 0.1f, y - u * 0.18f), Size(step * 0.56f, u * 0.035f))
    }
}

fun DrawScope.drawCastle(v: View, x: Float, y: Float, now: Float) {
    val u = v.d(1f, y)
    val o = v.o(x, y)
    val w = u * 0.05f
    val stone = CASTLE_STONE
    drawOval(Color.Black.copy(alpha = 0.32f), Offset(o.x - u * 1.85f, o.y - u * 0.28f), Size(u * 3.7f, u * 0.64f))

    // torre de menagem (atrás da muralha)
    val kb = o.y - u * 0.8f
    val kTop = kb - u * 1.35f
    inkRound(side(stone.dark(0.06f), o.x - u * 0.6f, o.x + u * 0.6f), Offset(o.x - u * 0.6f, kTop), Size(u * 1.2f, kb - kTop + u * 0.1f), u * 0.05f, w)
    for (row in 0..3) drawLine(shadeOf(stone).copy(alpha = 0.5f), Offset(o.x - u * 0.6f, kTop + u * (0.3f + row * 0.3f)), Offset(o.x + u * 0.6f, kTop + u * (0.3f + row * 0.3f)), w * 0.45f)
    // janelas acesas
    for (sx in listOf(-0.25f, 0.25f)) {
        val wx = o.x + sx * u
        val gl = 0.75f + 0.25f * sin(now * 3f + sx * 4f)
        inkRound(Color(0xFF3A2416), Offset(wx - u * 0.09f, kTop + u * 0.35f), Size(u * 0.18f, u * 0.3f), u * 0.09f, w * 0.8f)
        drawRoundRect(Color(0xFFFFC75A).copy(alpha = gl), Offset(wx - u * 0.06f, kTop + u * 0.39f), Size(u * 0.12f, u * 0.24f), CornerRadius(u * 0.06f))
    }
    // anel dourado + telhado azul
    inkRound(vert(GOLD, kTop - u * 0.1f, kTop + u * 0.06f), Offset(o.x - u * 0.7f, kTop - u * 0.1f), Size(u * 1.4f, u * 0.16f), u * 0.05f, w)
    inkCone(o.x, kTop - u * 0.08f, kTop - u * 1.15f, u * 0.74f, ROYAL, w)
    inkCircle(Brush.radialGradient(listOf(Color.White, GOLD, GOLD.dark(0.3f)), Offset(o.x - u * 0.03f, kTop - u * 1.2f), u * 0.1f), u * 0.08f, Offset(o.x, kTop - u * 1.17f), w * 0.7f)
    flag(o.x, kTop - u * 1.75f, u * 1.1f, w, now, 0f, Color(0xFFE53935), 0.6f)

    // torres laterais
    for (sx in listOf(-1.5f, 1.5f)) {
        val tx = o.x + sx * u
        val rw = u * 0.42f
        val top = o.y - u * 1.75f
        inkCylinder(tx, o.y + u * 0.02f, top, rw, stone, w, rows = 5)
        // janela
        val gl = 0.7f + 0.3f * sin(now * 3f + sx)
        inkRound(Color(0xFF3A2416), Offset(tx - u * 0.08f, o.y - u * 1.35f), Size(u * 0.16f, u * 0.28f), u * 0.08f, w * 0.8f)
        drawRoundRect(Color(0xFFFFC75A).copy(alpha = gl), Offset(tx - u * 0.05f, o.y - u * 1.31f), Size(u * 0.1f, u * 0.21f), CornerRadius(u * 0.05f))
        // ameias do topo e telhado
        inkRound(vert(stone.light(0.1f), top - u * 0.12f, top + u * 0.1f), Offset(tx - rw * 1.12f, top - u * 0.1f), Size(rw * 2.24f, u * 0.2f), u * 0.05f, w)
        merlons(tx - rw * 1.12f, tx + rw * 1.12f, top - u * 0.08f, 4, u, w, stone.light(0.1f))
        inkCone(tx, top - u * 0.2f, top - u * 1.15f, rw * 1.05f, ROYAL, w)
        inkRound(GOLD, Offset(tx - rw * 1.05f, top - u * 0.27f), Size(rw * 2.1f, u * 0.08f), u * 0.04f, w * 0.7f)
        flag(tx, top - u * 1.6f, u, w, now, sx, ROYAL.light(0.1f))
    }

    // muralha da frente: argamassa escura e pedras grandes arredondadas por cima
    val wl = o.x - u * 1.2f; val wr = o.x + u * 1.2f; val wt = o.y - u * 0.95f
    inkRound(shadeOf(stone).dark(0.1f), Offset(wl, wt), Size(wr - wl, o.y - wt), u * 0.05f, w)
    for (row in 0..2) {
        val n = 6
        val bw = (wr - wl) / n
        val off = if (row % 2 == 0) 0f else bw * 0.5f
        for (col in -1 until n) {
            val l = (wl + col * bw + off).coerceAtLeast(wl + u * 0.03f)
            val r = (wl + (col + 1) * bw + off).coerceAtMost(wr - u * 0.03f)
            if (r - l < u * 0.08f) continue
            val tt = wt + u * 0.04f + row * u * 0.3f
            val tone = stone.dark(((row * 7 + col * 3 + 9) % 4) * 0.045f)
            drawRoundRect(vert(tone, tt, tt + u * 0.26f), Offset(l + u * 0.02f, tt), Size(r - l - u * 0.04f, u * 0.26f), CornerRadius(u * 0.06f))
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(l + u * 0.06f, tt + u * 0.03f), Size((r - l) * 0.5f, u * 0.04f), CornerRadius(u * 0.02f))
        }
    }
    merlons(wl, wr, wt + u * 0.02f, 7, u, w, stone)

    // portão em arco com moldura dourada
    val gw = u * 0.34f; val gt = o.y - u * 0.78f
    val gate = Path().apply {
        moveTo(o.x - gw, o.y); lineTo(o.x - gw, gt + gw)
        arcTo(Rect(o.x - gw, gt, o.x + gw, gt + gw * 2f), 180f, 180f, false)
        lineTo(o.x + gw, o.y); close()
    }
    drawPath(gate, INK, style = Stroke(w * 3.4f, join = StrokeJoin.Round))
    drawPath(gate, GOLD, style = Stroke(w * 2f, join = StrokeJoin.Round))
    drawPath(gate, vert(Color(0xFF8A5A33), gt, o.y))
    for (i in 1..3) drawLine(Color(0xFF5A3720), Offset(o.x - gw + i * gw * 0.5f, gt + u * 0.06f), Offset(o.x - gw + i * gw * 0.5f, o.y), w * 0.6f)
    for (row in 0..1) drawLine(Color(0xFF3B3B44), Offset(o.x - gw, gt + u * (0.32f + row * 0.26f)), Offset(o.x + gw, gt + u * (0.32f + row * 0.26f)), w * 1.1f)
    for (row in 0..1) for (i in 0..2) drawCircle(GOLD, w * 0.6f, Offset(o.x - gw * 0.5f + i * gw * 0.5f, gt + u * (0.32f + row * 0.26f)))
    // brasão: escudo azul com coroa dourada
    val sy = wt + u * 0.02f
    val shield = Path().apply {
        moveTo(o.x - u * 0.16f, sy - u * 0.1f); lineTo(o.x + u * 0.16f, sy - u * 0.1f); lineTo(o.x + u * 0.16f, sy + u * 0.06f)
        quadraticTo(o.x + u * 0.14f, sy + u * 0.2f, o.x, sy + u * 0.26f); quadraticTo(o.x - u * 0.14f, sy + u * 0.2f, o.x - u * 0.16f, sy + u * 0.06f); close()
    }
    ink(shield, vert(ROYAL, sy - u * 0.1f, sy + u * 0.26f), w)
    val crown = Path().apply {
        moveTo(o.x - u * 0.09f, sy + u * 0.08f); lineTo(o.x - u * 0.1f, sy - u * 0.04f); lineTo(o.x - u * 0.045f, sy + u * 0.02f)
        lineTo(o.x, sy - u * 0.06f); lineTo(o.x + u * 0.045f, sy + u * 0.02f); lineTo(o.x + u * 0.1f, sy - u * 0.04f); lineTo(o.x + u * 0.09f, sy + u * 0.08f); close()
    }
    drawPath(crown, GOLD)
}

// ---------------- torres ----------------

fun DrawScope.drawTower(v: View, t: Tower, now: Float) {
    val x = t.pos.x; val y = t.pos.y
    val u = v.d(1f, y)
    val o = v.o(x, y)
    val w = u * 0.045f
    val grow = (t.built / 0.35f).coerceIn(0f, 1f)
    val lvl = t.level
    val baseH = (0.5f + 0.1f * lvl) * grow
    val stone = Color(0xFFD9CCB0)
    val rw = u * 0.38f
    // sombra e sapata
    drawOval(Color.Black.copy(alpha = 0.3f), Offset(o.x - rw * 1.15f + u * 0.12f, o.y - rw * 0.32f), Size(rw * 2.4f, rw * 0.8f))
    inkOval(side(stone.dark(0.12f), o.x - rw * 1.15f, o.x + rw * 1.15f), Offset(o.x - rw * 1.15f, o.y - rw * 0.42f), Size(rw * 2.3f, rw * 0.84f), w)
    // corpo de pedra
    val topY = o.y - u * baseH
    inkCylinder(o.x, o.y - rw * 0.05f, topY, rw, stone, w, rows = (baseH / 0.16f).toInt().coerceAtLeast(1))
    if (grow < 1f) return
    val top = Offset(o.x, topY)
    val col = Color(t.kind.color)
    val recoil = t.recoil
    when (t.kind) {
        TowerKind.ARQUEIROS -> {
            val wood = Color(0xFFA9743F)
            // postes e plataforma de madeira
            for (s in listOf(-0.8f, 0.8f)) inkLine(wood.dark(0.2f), Offset(o.x + rw * s, top.y - u * 0.25f), Offset(o.x + rw * s, top.y - u * 0.7f), u * 0.05f, w)
            inkRound(vert(wood, top.y - u * 0.3f, top.y), Offset(o.x - rw * 0.98f, top.y - u * 0.28f), Size(rw * 1.96f, u * 0.28f), u * 0.04f, w)
            for (i in 1..3) drawLine(wood.dark(0.3f), Offset(o.x - rw * 0.98f + i * rw * 0.49f, top.y - u * 0.26f), Offset(o.x - rw * 0.98f + i * rw * 0.49f, top.y - u * 0.02f), w * 0.5f)
            // arqueiro gordinho
            val ax = o.x + cos(t.aim) * rw * 0.2f
            val ay = top.y - u * 0.36f
            inkCircle(vert(Color(0xFF43A047), ay - u * 0.1f, ay + u * 0.1f), u * 0.1f, Offset(ax, ay), w)
            inkCircle(Color(0xFFFFD2A6), u * 0.085f, Offset(ax, ay - u * 0.16f), w)
            drawArc(Color(0xFF2E7D32), 180f, 180f, true, Offset(ax - u * 0.095f, ay - u * 0.27f), Size(u * 0.19f, u * 0.17f))
            val dx = if (cos(t.aim) >= 0f) 1f else -1f
            drawCircle(INK, u * 0.016f, Offset(ax + dx * u * 0.035f, ay - u * 0.15f))
            val bx = cos(t.aim); val by = sin(t.aim) * 0.6f
            val bc = Offset(ax + bx * u * 0.13f, ay + by * u * 0.13f)
            val sa = Math.toDegrees(kotlin.math.atan2(by.toDouble(), bx.toDouble())).toFloat() - 70f
            drawArc(INK, sa, 140f, false, Offset(bc.x - u * 0.13f, bc.y - u * 0.13f), Size(u * 0.26f, u * 0.26f), style = Stroke(u * 0.05f))
            drawArc(Color(0xFF8D5A2B), sa, 140f, false, Offset(bc.x - u * 0.13f, bc.y - u * 0.13f), Size(u * 0.26f, u * 0.26f), style = Stroke(u * 0.025f))
            // telhado
            inkCone(o.x, top.y - u * 0.66f, top.y - u * 1.15f, rw * 1.2f, col, w)
            inkCircle(GOLD, u * 0.05f, Offset(o.x, top.y - u * 1.16f), w * 0.7f)
        }
        TowerKind.CANHAO -> {
            val metal = Color(0xFF6B7380)
            inkRound(vert(metal, top.y - u * 0.22f, top.y), Offset(o.x - rw * 1.02f, top.y - u * 0.2f), Size(rw * 2.04f, u * 0.22f), u * 0.05f, w)
            merlons(o.x - rw * 1.02f, o.x + rw * 1.02f, top.y - u * 0.18f, 4, u * 0.8f, w, metal.light(0.1f))
            drawLine(GOLD, Offset(o.x - rw * 0.98f, top.y - u * 0.04f), Offset(o.x + rw * 0.98f, top.y - u * 0.04f), w * 0.8f)
            val c = Offset(o.x, top.y - u * 0.32f)
            val ax = cos(t.aim); val ay = sin(t.aim) * 0.55f
            val back = recoil * u * 0.08f
            val tip = Offset(c.x + ax * (u * 0.44f - back), c.y + ay * (u * 0.44f - back) - u * 0.04f)
            val start = Offset(c.x - ax * back, c.y - ay * back)
            inkLine(Color(0xFF37414F), start, tip, u * 0.2f, w)
            drawLine(Color(0xFF7D8A9C), Offset(start.x, start.y - u * 0.04f), Offset(tip.x, tip.y - u * 0.04f), u * 0.05f, StrokeCap.Round)
            val band = Offset(start.x + (tip.x - start.x) * 0.8f, start.y + (tip.y - start.y) * 0.8f)
            inkCircle(GOLD, u * 0.1f, band, w * 0.6f)
            inkCircle(Color(0xFF15151C), u * 0.065f, tip, w * 0.6f)
            inkCircle(Brush.radialGradient(listOf(Color(0xFFB08A6E), Color(0xFF5D4037)), Offset(c.x - u * 0.04f, c.y - u * 0.04f), u * 0.18f), u * 0.13f, c, w)
            drawCircle(GOLD, u * 0.04f, c)
            if (recoil > 0.6f) {
                drawCircle(Color(0xFFFFE082).copy(alpha = (recoil - 0.6f) * 2.5f), u * 0.2f, tip)
                drawCircle(Color(0xFFFF8F00).copy(alpha = (recoil - 0.6f) * 2f), u * 0.13f, tip)
            }
        }
        TowerKind.MAGO -> {
            val purple = Color(0xFF7550B8)
            inkRound(side(purple, o.x - rw * 0.66f, o.x + rw * 0.66f), Offset(o.x - rw * 0.66f, top.y - u * 0.58f), Size(rw * 1.32f, u * 0.6f), u * 0.05f, w)
            inkRound(Color(0xFF2A1840), Offset(o.x - u * 0.06f, top.y - u * 0.46f), Size(u * 0.12f, u * 0.2f), u * 0.06f, w * 0.7f)
            drawRoundRect(Color(0xFFE6C3FF).copy(alpha = 0.6f + 0.3f * sin(now * 4f)), Offset(o.x - u * 0.035f, top.y - u * 0.43f), Size(u * 0.07f, u * 0.15f), CornerRadius(u * 0.035f))
            inkRound(GOLD, Offset(o.x - rw * 0.8f, top.y - u * 0.62f), Size(rw * 1.6f, u * 0.08f), u * 0.04f, w * 0.7f)
            inkCone(o.x, top.y - u * 0.6f, top.y - u * 1.4f, rw * 0.92f, col, w)
            for (i in 0..2) drawCircle(Color(0xFFFFF59D), u * 0.022f, Offset(o.x - rw * 0.3f + i * rw * 0.3f, top.y - u * (0.8f + (i % 2) * 0.17f)))
            val fl = sin(now * 2.5f + t.slot) * u * 0.06f
            val orb = Offset(o.x, top.y - u * 1.62f + fl)
            val glow = 0.6f + 0.4f * sin(now * 4f + t.slot)
            drawCircle(Color(0xFFCE93D8).copy(alpha = 0.35f * glow), u * 0.32f, orb)
            inkCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFE1BEE7), Color(0xFF8E24AA)), Offset(orb.x - u * 0.04f, orb.y - u * 0.04f), u * 0.14f), u * 0.11f, orb, w)
            drawCircle(Color.White.copy(alpha = 0.8f), u * 0.03f, Offset(orb.x - u * 0.04f, orb.y - u * 0.04f))
            for (i in 0..3) {
                val a = now * 1.5f + i * 1.57f
                inkCircle(Color(0xFFF3D9FF), u * 0.025f, Offset(orb.x + cos(a) * u * 0.24f, orb.y + sin(a) * u * 0.09f), w * 0.5f)
            }
        }
        TowerKind.GELO -> {
            val glow = 0.5f + 0.5f * sin(now * 2f + t.slot)
            drawOval(Color(0xFFB3E5FC).copy(alpha = 0.3f + 0.15f * glow), Offset(o.x - rw * 1.3f, top.y - rw * 0.5f), Size(rw * 2.6f, rw))
            fun crystal(cx: Float, hgt: Float, cw: Float, lean: Float) {
                val b = Offset(cx, top.y)
                val tp = Offset(cx + lean * u, top.y - hgt * u)
                val p = Path().apply {
                    moveTo(b.x - cw * u, b.y); lineTo(tp.x - cw * u * 0.7f, tp.y + cw * u * 1.3f); lineTo(tp.x, tp.y)
                    lineTo(tp.x + cw * u * 0.7f, tp.y + cw * u * 1.3f); lineTo(b.x + cw * u, b.y); close()
                }
                ink(p, side(col.light(0.15f), b.x - cw * u, b.x + cw * u), w)
                val face = Path().apply { moveTo(b.x - cw * u * 0.2f, b.y); lineTo(tp.x, tp.y); lineTo(tp.x - cw * u * 0.7f, tp.y + cw * u * 1.3f); lineTo(b.x - cw * u, b.y); close() }
                drawPath(face, Color.White.copy(alpha = 0.35f))
            }
            crystal(o.x - rw * 0.5f, 0.58f + lvl * 0.05f, 0.09f, -0.09f)
            crystal(o.x + rw * 0.55f, 0.52f + lvl * 0.05f, 0.08f, 0.1f)
            crystal(o.x, 0.9f + lvl * 0.08f, 0.13f, 0f)
            val sp = (now * 1.3f + t.slot) % 1f
            drawCircle(Color.White.copy(alpha = 1f - sp), u * 0.03f, Offset(o.x + rw * 0.3f, top.y - u * (0.3f + sp * 0.6f)))
        }
    }
    // enfeites por nível: bandeira (2), faixa dourada (3), joia brilhante (4)
    if (lvl >= 2) {
        val fx = o.x + rw * 0.95f
        inkLine(Color(0xFF6D4C33), Offset(fx, topY), Offset(fx, topY - u * 0.55f), u * 0.03f, w * 0.6f)
        val wv = sin(now * 5f + t.slot) * u * 0.03f
        val fl = Path().apply { moveTo(fx, topY - u * 0.55f); lineTo(fx + u * 0.24f, topY - u * 0.49f + wv); lineTo(fx, topY - u * 0.4f); close() }
        ink(fl, col.light(0.1f), w * 0.6f)
    }
    if (lvl >= 3) inkRound(GOLD, Offset(o.x - rw, topY + u * 0.04f), Size(rw * 2f, u * 0.06f), u * 0.03f, w * 0.6f)
    if (lvl >= 4) {
        val g = 0.6f + 0.4f * sin(now * 5f)
        drawCircle(Color(0xFFFFEB3B).copy(alpha = 0.45f * g), u * 0.12f, Offset(o.x, topY + u * 0.22f))
        inkCircle(Color(0xFFFFF59D), u * 0.045f, Offset(o.x, topY + u * 0.22f), w * 0.6f)
    }
    if (t.flash > 0f) drawCircle(Color(0xFFFFF59D).copy(alpha = t.flash.coerceIn(0f, 1f)), u * 0.7f, Offset(o.x, topY - u * 0.3f), style = Stroke(u * 0.06f))
}

/** Ícone de torre para botões (mundo falso centrado). */
fun DrawScope.drawTowerIcon(k: TowerKind, level: Int = 1, now: Float = 0f) {
    val s = size.minDimension / 1.9f
    val v = View(s, size.width / 2f, size.height * 0.92f - s * (View.A * 1f + View.B * 1f))
    val t = Tower(0, k, P(WORLD_W / 2f, 1f)).apply { built = 1f; this.level = level; aim = 0.3f }
    drawTower(v, t, now)
}

// ---------------- tiros, efeitos ----------------

private fun DrawScope.drawShot(v: View, s: Shot, now: Float) {
    val total = maxOf(0.5f, hypot(s.tx - s.sx, s.ty - s.sy) + 0.01f)
    val f = (s.travelled / total).coerceIn(0f, 1f)
    val arc = when (s.kind) { TowerKind.CANHAO -> 1.4f; TowerKind.ARQUEIROS -> 0.5f; else -> 0.2f }
    val z = 0.8f * (1f - f) + 0.3f + sin(f * Math.PI.toFloat()) * arc
    val o = v.o(s.x, s.y, if (s.hostile) 0.9f else z)
    val u = v.d(1f, s.y)
    if (s.hostile) {
        drawCircle(Color(0xFFFF6D00).copy(alpha = 0.5f), u * 0.2f, o)
        drawCircle(Color(0xFFFFE082), u * 0.09f, o)
        return
    }
    when (s.kind) {
        TowerKind.ARQUEIROS -> {
            val dx = s.tx - s.x; val dy = s.ty - s.y
            val l = maxOf(0.001f, hypot(dx, dy))
            val back = v.o(s.x - dx / l * 0.28f, s.y - dy / l * 0.28f, z + 0.03f)
            drawLine(Color(0xFF6D4C33), back, o, u * 0.03f, StrokeCap.Round)
            drawCircle(Color(0xFFE0E0E0), u * 0.03f, o)
            drawCircle(Color.White.copy(alpha = 0.8f), u * 0.025f, back)
        }
        TowerKind.CANHAO -> {
            drawOval(Color.Black.copy(alpha = 0.25f), Offset(v.x(s.x, s.y) - u * 0.08f, v.y(s.y) - u * 0.03f), Size(u * 0.16f, u * 0.06f))
            drawCircle(Brush.radialGradient(listOf(Color(0xFF757575), Color(0xFF111111)), Offset(o.x - u * 0.03f, o.y - u * 0.03f), u * 0.12f), u * 0.09f, o)
        }
        TowerKind.MAGO -> {
            drawCircle(Color(0xFFCE93D8).copy(alpha = 0.45f), u * 0.17f, o)
            drawCircle(Color(0xFFF3E5F5), u * 0.07f, o)
        }
        TowerKind.GELO -> {
            val sp = now * 10f
            val p = Path().apply {
                moveTo(o.x + cos(sp) * u * 0.1f, o.y + sin(sp) * u * 0.1f)
                for (i in 1..3) lineTo(o.x + cos(sp + i * 1.57f) * u * 0.1f, o.y + sin(sp + i * 1.57f) * u * 0.1f)
                close()
            }
            drawCircle(Color(0xFF81D4FA).copy(alpha = 0.4f), u * 0.15f, o)
            drawPath(p, Color.White)
        }
    }
}

private fun DrawScope.drawBolt(v: View, b: Bolt) {
    val r = Random(b.seed)
    val a = (1f - b.t / 0.25f).coerceIn(0f, 1f)
    val path = Path()
    val n = 7
    for (i in 0..n) {
        val f = i / n.toFloat()
        val x = b.x1 + (b.x2 - b.x1) * f + if (i in 1 until n) (r.nextFloat() - 0.5f) * 0.3f else 0f
        val y = b.y1 + (b.y2 - b.y1) * f + if (i in 1 until n) (r.nextFloat() - 0.5f) * 0.3f else 0f
        val o = v.o(x, y, 0.45f)
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    drawPath(path, Color(0xFFFFF176).copy(alpha = 0.4f * a), style = Stroke(10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color.White.copy(alpha = a), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawBlast(v: View, b: Blast) {
    val k = (b.t / 0.4f).coerceIn(0f, 1f)
    val r = b.r * (0.35f + 0.65f * k)
    val o = v.o(b.x, b.y)
    val rx = v.d(r, b.y); val ry = rx * 0.55f
    drawOval(Color(b.color).copy(alpha = 0.4f * (1f - k)), Offset(o.x - rx, o.y - ry), Size(rx * 2, ry * 2))
    drawOval(Color(b.color).copy(alpha = 0.9f * (1f - k)), Offset(o.x - rx, o.y - ry), Size(rx * 2, ry * 2), style = Stroke(v.d(0.06f, b.y)))
}

private fun DrawScope.drawParticle(v: View, p: Particle, now: Float) {
    val k = (p.t / p.life).coerceIn(0f, 1f)
    val o = v.o(p.x, p.y, p.z)
    val u = v.d(1f, p.y)
    val c = Color(p.color)
    when (p.type) {
        PType.SPARK -> drawCircle(c.copy(alpha = 1f - k), u * p.size * 0.6f, o)
        PType.DUST -> drawCircle(c.copy(alpha = 0.45f * (1f - k)), u * p.size * (1f + k * 2f), o)
        PType.SMOKE -> drawCircle(c.copy(alpha = 0.5f * (1f - k)), u * p.size * (1.2f + k * 3f), o)
        PType.FIRE -> {
            val col = lerp(Color(0xFFFFF176), c, (k * 2f).coerceAtMost(1f))
            drawCircle(col.copy(alpha = 0.9f * (1f - k)), u * p.size * (1.3f - k * 0.8f), o)
        }
        PType.ICE -> {
            val s = u * p.size * 0.8f
            val d = Path().apply { moveTo(o.x, o.y - s); lineTo(o.x + s * 0.6f, o.y); lineTo(o.x, o.y + s); lineTo(o.x - s * 0.6f, o.y); close() }
            drawPath(d, c.copy(alpha = 1f - k))
        }
        PType.MAGIC -> {
            drawCircle(c.copy(alpha = 0.35f * (1f - k)), u * p.size * 2f, o)
            drawCircle(Color.White.copy(alpha = 1f - k), u * p.size * 0.6f, o)
        }
        PType.COIN -> {
            val w = abs(cos(p.t * 14f))
            drawOval(Color(0xFFFFC107).copy(alpha = 1f - k * 0.5f), Offset(o.x - u * p.size * w, o.y - u * p.size), Size(u * p.size * 2 * w + 1f, u * p.size * 2))
            drawOval(Color(0xFFFFF59D), Offset(o.x - u * p.size * w * 0.5f, o.y - u * p.size * 0.6f), Size(u * p.size * w + 1f, u * p.size * 0.6f))
        }
        PType.HEAL -> {
            val s = u * p.size
            drawLine(c.copy(alpha = 1f - k), Offset(o.x - s, o.y), Offset(o.x + s, o.y), s * 0.6f)
            drawLine(c.copy(alpha = 1f - k), Offset(o.x, o.y - s), Offset(o.x, o.y + s), s * 0.6f)
        }
        PType.BOLT -> {}
    }
}

/** Clima de cada tema: pólen, folhas, areia, neve ou brasas. */
private fun DrawScope.drawWeather(v: View, sc: Scenery, now: Float) {
    val n = when (sc.def.theme) { Theme.NEVE -> 70; Theme.SOMBRIO -> 40; else -> 26 }
    val seeds = sc.weather
    for (i in 0 until minOf(n, seeds.size)) {
        val speed = seeds[i][0]
        val x0 = seeds[i][1]
        val ph = seeds[i][2]
        val sz = seeds[i][3]
        when (sc.def.theme) {
            Theme.NEVE -> {
                val y = ((ph + now * speed * 0.08f) % 1f) * WORLD_H
                val x = (x0 + sin(now * 0.8f + i) * 0.3f + WORLD_W) % WORLD_W
                drawCircle(Color.White.copy(alpha = 0.85f), v.d(0.03f + sz * 0.03f, y), v.o(x, y, 0.8f))
            }
            Theme.SOMBRIO -> {
                val y = WORLD_H - ((ph + now * speed * 0.06f) % 1f) * WORLD_H
                val x = (x0 + sin(now + i) * 0.2f + WORLD_W) % WORLD_W
                val a = 0.5f + 0.5f * sin(now * 4f + i)
                drawCircle(Color(0xFFFF7043).copy(alpha = 0.7f * a), v.d(0.025f, y), v.o(x, y, 0.5f))
            }
            Theme.DESERTO -> {
                val x = ((ph + now * speed * 0.12f) % 1f) * (WORLD_W + 2f) - 1f
                val y = (x0 / WORLD_W) * WORLD_H
                drawLine(Color(0xFFFFE0B2).copy(alpha = 0.5f), v.o(x, y, 0.3f), v.o(x - 0.4f, y, 0.3f), 2f, StrokeCap.Round)
            }
            Theme.FLORESTA -> {
                val y = ((ph + now * speed * 0.05f) % 1f) * WORLD_H
                val x = (x0 + sin(now * 0.7f + i) * 0.5f + WORLD_W) % WORLD_W
                val rot = now * 2f + i
                val o = v.o(x, y, 1f); val s = v.d(0.06f, y)
                drawOval(Color(0xFF8BC34A).copy(alpha = 0.8f), Offset(o.x - s * abs(cos(rot)), o.y - s * 0.5f), Size(s * 2 * abs(cos(rot)) + 1f, s))
            }
            Theme.PRADARIA -> {
                val y = ((ph + now * speed * 0.03f) % 1f) * WORLD_H
                val x = (x0 + sin(now * 0.5f + i) * 0.6f + WORLD_W) % WORLD_W
                drawCircle(Color(0xFFFFF9C4).copy(alpha = 0.5f + 0.3f * sin(now * 3f + i)), v.d(0.025f, y), v.o(x, y, 1.2f))
            }
        }
    }
}

private val dmgPaint = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD_ITALIC)
}
private val dmgStroke = Paint().apply {
    isAntiAlias = true
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD_ITALIC)
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
}

/** Número de dano estilo anime: bate grande, encolhe, sobe e some. */
private fun DrawScope.drawDamage(v: View, t: FloatText) {
    val crit = t.kind == 2
    val life = 1.1f
    val a = if (t.t < life * 0.65f) 1f else (1f - (t.t - life * 0.65f) / (life * 0.35f)).coerceIn(0f, 1f)
    val slam = if (t.t < 0.1f) 1.9f - t.t / 0.1f * 0.9f else 1f
    val wy = t.y.coerceIn(0f, WORLD_H)
    val size = v.d(if (crit) 0.62f else 0.4f, wy) * slam
    val hop = v.d(0.5f, wy) * (1f - (1f - minOf(1f, t.t / 0.3f)).let { it * it })
    val o = v.o(t.x, wy, 0.95f)
    val y = o.y - hop
    val nc = drawContext.canvas.nativeCanvas
    dmgPaint.textSize = size; dmgStroke.textSize = size
    dmgStroke.strokeWidth = size * if (crit) 0.22f else 0.17f
    dmgStroke.color = if (crit) android.graphics.Color.argb((a * 255).toInt(), 120, 10, 0) else android.graphics.Color.argb((a * 230).toInt(), 20, 10, 30)
    nc.drawText(t.text, o.x, y, dmgStroke)
    val col = t.color
    dmgPaint.color = android.graphics.Color.argb((a * 255).toInt(), ((col shr 16) and 0xFF).toInt(), ((col shr 8) and 0xFF).toInt(), (col and 0xFF).toInt())
    nc.drawText(t.text, o.x, y, dmgPaint)
    if (crit && t.t < 0.5f) {
        dmgPaint.textSize = size * 0.38f; dmgStroke.textSize = size * 0.38f; dmgStroke.strokeWidth = size * 0.08f
        nc.drawText("CRÍTICO", o.x, y - size * 0.85f, dmgStroke)
        dmgPaint.color = android.graphics.Color.argb((a * 255).toInt(), 255, 255, 255)
        nc.drawText("CRÍTICO", o.x, y - size * 0.85f, dmgPaint)
    }
}

/** Estrela de impacto: pontas finas e brilhantes que abrem e somem num piscar. */
private fun DrawScope.drawImpact(v: View, i: Impact) {
    val k = (i.t / 0.22f).coerceIn(0f, 1f)
    val u = v.d(1f, i.y)
    val c = v.o(i.x, i.y, 0.45f)
    val r = Random(i.seed)
    val base = r.nextFloat() * 6.283f
    val L = u * (if (i.crit) 0.95f else 0.6f) * (0.45f + 0.55f * k)
    val a = 1f - k
    val glow = if (i.crit) Color(0xFFFFAB00) else Color(0xFFFFF59D)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f * a), glow.copy(alpha = 0f)), c, L * 0.7f), L * 0.7f, c)
    for (j in 0 until 8) {
        val ang = base + j * 0.785f + (r.nextFloat() - 0.5f) * 0.3f
        val len = L * (if (j % 2 == 0) 1f else 0.5f) * (0.8f + r.nextFloat() * 0.4f)
        val w = len * 0.09f
        val dx = cos(ang); val dy = sin(ang)
        val tip = Offset(c.x + dx * len, c.y + dy * len * 0.8f)
        val side = Offset(-dy * w, dx * w)
        val sp = Path().apply {
            moveTo(c.x + side.x, c.y + side.y); lineTo(tip.x, tip.y); lineTo(c.x - side.x, c.y - side.y); close()
        }
        drawPath(sp, glow.copy(alpha = 0.7f * a))
        val sp2 = Path().apply {
            moveTo(c.x + side.x * 0.4f, c.y + side.y * 0.4f); lineTo(tip.x, tip.y); lineTo(c.x - side.x * 0.4f, c.y - side.y * 0.4f); close()
        }
        drawPath(sp2, Color.White.copy(alpha = a))
    }
    drawCircle(Color.White.copy(alpha = 0.8f * a), L * (0.3f + k * 0.7f), c, style = Stroke(u * 0.03f * a + 0.5f))
}

/** Feixes de luz diagonais e suaves sobre a arena. */
internal fun DrawScope.drawLightRays(sc: Scenery, now: Float) {
    val col = if (sc.def.theme == Theme.SOMBRIO) Color(0xFFFF8A65) else Color(0xFFFFF8E1)
    val w = size.width; val h = size.height
    for (i in 0 until 4) {
        val a = (0.045f + 0.03f * sin(now * 0.4f + i * 1.7f)).coerceAtLeast(0f)
        val x0 = w * (-0.3f + i * 0.32f) + sin(now * 0.15f + i) * w * 0.04f
        val bw = w * (0.1f + 0.05f * (i % 2))
        val ray = Path().apply {
            moveTo(x0, 0f); lineTo(x0 + bw, 0f); lineTo(x0 + bw + h * 0.55f, h); lineTo(x0 + h * 0.55f, h); close()
        }
        drawPath(ray, Brush.verticalGradient(listOf(col.copy(alpha = a), col.copy(alpha = a * 0.4f), Color.Transparent), 0f, h))
    }
}

/** Linhas de velocidade vindas das bordas (momento épico da Tempestade). */
private fun DrawScope.drawSpeedLines(now: Float, k: Float) {
    val r = Random((now * 24f).toInt())
    val c = Offset(size.width / 2f, size.height * 0.45f)
    val R = size.maxDimension * 0.75f
    for (i in 0 until 46) {
        val ang = r.nextFloat() * 6.283f
        val inner = R * (0.45f + r.nextFloat() * 0.25f)
        val dx = cos(ang); val dy = sin(ang)
        drawLine(Color.White.copy(alpha = (0.12f + r.nextFloat() * 0.2f) * k), Offset(c.x + dx * R, c.y + dy * R), Offset(c.x + dx * inner, c.y + dy * inner), 2f + r.nextFloat() * 5f, StrokeCap.Round)
    }
}

private fun DrawScope.drawTexts(v: View, e: Engine) {
    for (t in e.texts) {
        if (t.kind != 0) { drawDamage(v, t); continue }
        val life = if (t.big) 2f else 1.1f
        val a = (1f - t.t / life).coerceIn(0f, 1f)
        val pop = if (t.t < 0.12f) 0.7f + t.t / 0.12f * 0.5f else 1.2f - ((t.t - 0.12f).coerceAtMost(0.2f))
        val size = v.d(if (t.big) 0.75f else 0.34f, t.y.coerceIn(0f, WORLD_H)) * pop
        val o = v.o(t.x, t.y.coerceIn(0f, WORLD_H), if (t.big) 0f else 0.9f)
        textPaint.textSize = size
        strokePaint.textSize = size
        strokePaint.strokeWidth = size * 0.16f
        strokePaint.color = android.graphics.Color.argb((a * 220).toInt(), 0, 0, 0)
        val col = t.color
        textPaint.color = android.graphics.Color.argb((a * 255).toInt(), ((col shr 16) and 0xFF).toInt(), ((col shr 8) and 0xFF).toInt(), (col and 0xFF).toInt())
        drawContext.canvas.nativeCanvas.drawText(t.text, o.x, o.y, strokePaint)
        drawContext.canvas.nativeCanvas.drawText(t.text, o.x, o.y, textPaint)
    }
}

/** Raio (do céu até o chão, em zigue-zague) ou meteoro (bola de fogo caindo em diagonal). */
fun DrawScope.drawStrike(v: View, s: Strike) {
    val u = v.d(1f, s.y)
    val ground = v.o(s.x, s.y)
    if (!s.meteor) {
        if (s.t > 0.28f) return
        val a = (1f - s.t / 0.28f).coerceIn(0f, 1f)
        val rnd = Random(s.seed)
        val path = Path()
        val top = v.o(s.x + (rnd.nextFloat() - 0.5f) * 0.8f, s.y, 9f)
        path.moveTo(top.x, top.y)
        val n = 9
        for (i in 1 until n) {
            val k = i / n.toFloat()
            path.lineTo(top.x + (ground.x - top.x) * k + (rnd.nextFloat() - 0.5f) * u * 0.6f, top.y + (ground.y - top.y) * k)
        }
        path.lineTo(ground.x, ground.y)
        drawPath(path, Color(0xFF82B1FF).copy(alpha = 0.45f * a), style = Stroke(u * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, Color.White.copy(alpha = a), style = Stroke(u * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * a), Color(0xFF82B1FF).copy(alpha = 0f)), ground, u * 0.8f), u * 0.8f, ground)
        return
    }
    if (s.hit) {
        // cratera brilhando depois do impacto
        val a = (1f - (s.t - s.impact) / 0.3f).coerceIn(0f, 1f)
        drawOval(Color(0xFFFF6D00).copy(alpha = 0.55f * a), Offset(ground.x - u * 0.45f, ground.y - u * 0.16f), Size(u * 0.9f, u * 0.32f))
        return
    }
    val k = (s.t / s.impact).coerceIn(0f, 1f)
    val kk = k * k
    val pos = v.o(s.x - 2.2f * (1f - kk), s.y, 8f * (1f - kk))
    val tail = v.o(s.x - 2.2f * (1f - kk) - 0.9f, s.y, 8f * (1f - kk) + 3.2f)
    // sombra crescendo no chão
    drawOval(Color.Black.copy(alpha = 0.3f * k), Offset(ground.x - u * 0.35f * k, ground.y - u * 0.12f * k), Size(u * 0.7f * k, u * 0.24f * k))
    drawLine(Brush.linearGradient(listOf(Color(0x00FF6D00), Color(0xCCFF9100)), tail, pos), tail, pos, u * 0.3f, StrokeCap.Round)
    drawLine(Brush.linearGradient(listOf(Color(0x00FFE082), Color(0xFFFFE082)), tail, pos), mid2(tail, pos), pos, u * 0.12f, StrokeCap.Round)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF8E1), Color(0xFFFF9100), Color(0xFFBF360C)), pos, u * 0.26f), u * 0.24f, pos)
}

private fun mid2(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
