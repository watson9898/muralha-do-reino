package br.com.muralhadoreino.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import br.com.muralhadoreino.core.*
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Câmera inclinada: o chão do fundo (y pequeno) fica mais estreito e achatado, o da frente maior.
 * Altura (z, em unidades do mundo) sobe na tela, na escala da profundidade.
 */
class View(val s: Float, val cx: Float, val oy: Float) {
    fun k(wy: Float) = A + 2f * B * wy
    fun x(wx: Float, wy: Float) = cx + (wx - WORLD_W / 2f) * s * k(wy)
    fun y(wy: Float, z: Float = 0f) = oy + s * (A * wy + B * wy * wy) - z * s * k(wy)
    fun o(wx: Float, wy: Float, z: Float = 0f) = Offset(x(wx, wy), y(wy, z))
    /** tamanho em pixels de [w] unidades na profundidade [wy] */
    fun d(w: Float, wy: Float) = w * s * k(wy)

    fun toWorldY(py: Float): Float {
        val v = (py - oy) / s
        return (-A + sqrt(A * A + 4f * B * v)) / (2f * B)
    }
    fun toWorldX(px: Float, wy: Float) = WORLD_W / 2f + (px - cx) / (s * k(wy))

    companion object {
        const val A = 0.86f
        const val B = (1f - A) / WORLD_H
        val KMAX = A + 2f * B * WORLD_H

        fun fit(w: Float, h: Float, topPad: Float = 0f): View {
            val s = minOf(w / (WORLD_W * KMAX), (h - topPad) / WORLD_H)
            return View(s, w / 2f, topPad + (h - topPad - WORLD_H * s) / 2f)
        }
    }
}

fun Long.c(a: Float = 1f) = Color(this).copy(alpha = a)
fun Color.light(t: Float) = lerp(this, Color.White, t)
fun Color.dark(t: Float) = lerp(this, Color.Black, t)

/** Cores de cada tema. */
class Palette(
    val grass: Color, val grass2: Color, val blade: List<Color>,
    val road: Color, val roadEdge: Color, val roadLight: Color,
    val far: Color, val far2: Color, val cliff: Color,
    val leaf: Color, val leaf2: Color, val trunk: Color,
    val ambient: Color,
)

fun palette(t: Theme): Palette = when (t) {
    Theme.PRADARIA -> Palette(
        Color(0xFF5E9E45), Color(0xFF4C8A39), listOf(Color(0xFF6DB04F), Color(0xFF4F8E3B), Color(0xFF7DBB5A), Color(0xFF3F7A30)),
        Color(0xFFC9A46A), Color(0xFF8A6A42), Color(0xFFDCC08C),
        Color(0xFF8FC7E8), Color(0xFF6F9F5A), Color(0xFF6B4F35),
        Color(0xFF3F8A41), Color(0xFF2F6E33), Color(0xFF6D4C33), Color(0xFFFFFFFF),
    )
    Theme.FLORESTA -> Palette(
        Color(0xFF3E7A3A), Color(0xFF2F6530), listOf(Color(0xFF4C8B42), Color(0xFF2E5E2A), Color(0xFF5A9A4A), Color(0xFF285524)),
        Color(0xFF8C6B47), Color(0xFF5A4330), Color(0xFFA5855C),
        Color(0xFF5C8A6A), Color(0xFF2C4F2E), Color(0xFF4A3828),
        Color(0xFF2E6B35), Color(0xFF1F4D26), Color(0xFF4E3626), Color(0xFFE8F5E9),
    )
    Theme.DESERTO -> Palette(
        Color(0xFFE0C084), Color(0xFFD2AE6C), listOf(Color(0xFFE8CB90), Color(0xFFCFA765), Color(0xFFF0D7A2), Color(0xFFB99055)),
        Color(0xFFB98D5A), Color(0xFF8E6A40), Color(0xFFCFA772),
        Color(0xFFF3C98B), Color(0xFFD59A5A), Color(0xFF9C6B3C),
        Color(0xFF6E8B3D), Color(0xFF55702C), Color(0xFF7A5A3A), Color(0xFFFFF3E0),
    )
    Theme.NEVE -> Palette(
        Color(0xFFE6EEF3), Color(0xFFD3E0E8), listOf(Color(0xFFF5F9FB), Color(0xFFCAD8E2), Color(0xFFFFFFFF), Color(0xFFB8CAD6)),
        Color(0xFFB3B9BE), Color(0xFF7D868D), Color(0xFFCDD3D7),
        Color(0xFFAFC8DA), Color(0xFF8FA6B5), Color(0xFF6B7B86),
        Color(0xFF3F6B57), Color(0xFF2C5143), Color(0xFF5B4636), Color(0xFFE3F2FD),
    )
    Theme.SOMBRIO -> Palette(
        Color(0xFF3E3A3F), Color(0xFF332F34), listOf(Color(0xFF4A444B), Color(0xFF2B272C), Color(0xFF55404A), Color(0xFF221F23)),
        Color(0xFF5B4B45), Color(0xFF2E2420), Color(0xFF6E5A50),
        Color(0xFF3A1F2A), Color(0xFF241820), Color(0xFF1F1A1D),
        Color(0xFF4A3B4F), Color(0xFF33283A), Color(0xFF2B2220), Color(0xFFFFAB91),
    )
}

/** Enfeites com altura que entram na ordem de profundidade (árvores, pedras, cactos...). */
class Prop(val x: Float, val y: Float, val type: Int, val size: Float, val seed: Int)

class Scenery(val def: LevelDef) {
    val pal = palette(def.theme)
    val props: List<Prop>

    /** sementes do clima: velocidade, x inicial, fase, tamanho */
    val weather: List<FloatArray>

    init {
        val r = Random(def.number * 7919 + 3)
        val list = ArrayList<Prop>()
        var tries = 0
        while (list.size < 34 && tries < 4000) {
            tries++
            val x = 0.35f + r.nextFloat() * (WORLD_W - 0.7f)
            val y = 0.6f + r.nextFloat() * (WORLD_H - 0.8f)
            if (def.path.distanceTo(x, y) < 0.85f) continue
            if (def.slots.any { it.dist(x, y) < 0.8f }) continue
            if (P(x, y).dist(Levels.CASTLE.x, Levels.CASTLE.y) < 2.2f) continue
            if (list.any { P(it.x, it.y).dist(x, y) < 0.6f }) continue
            list += Prop(x, y, r.nextInt(3), 0.75f + r.nextFloat() * 0.5f, r.nextInt())
        }
        props = list
        val wr = Random(def.number * 977 + 5)
        weather = List(70) { floatArrayOf(0.3f + wr.nextFloat() * 0.5f, wr.nextFloat() * WORLD_W, wr.nextFloat(), wr.nextFloat()) }
    }
}

/**
 * Camada parada do cenário, desenhada uma vez num bitmap: céu/fundo, chão com textura,
 * estrada de terra com pedrinhas, bases de pedra das torres e enfeites rasteiros.
 */
fun buildGround(def: LevelDef, sc: Scenery, v: View, w: Int, h: Int): ImageBitmap {
    val img = ImageBitmap(w, h)
    val canvas = Canvas(img)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(w.toFloat(), h.toFloat())) {
        drawGround(def, sc, v)
    }
    return img
}

private fun DrawScope.drawGround(def: LevelDef, sc: Scenery, v: View) {
    val p = sc.pal
    val r = Random(def.number * 31 + 7)
    // fundo (céu e horizonte)
    drawRect(Brush.verticalGradient(listOf(p.far.light(0.25f), p.far, p.far2.dark(0.3f)), 0f, size.height))
    // montanhas/colinas no horizonte
    for (layer in 0..1) {
        val path = Path()
        val base = v.y(0f) + 2f
        path.moveTo(0f, base)
        var x = 0f
        val rr = Random(def.number * 13 + layer)
        while (x < size.width + 40f) {
            val hh = (if (layer == 0) 0.9f else 0.5f) * v.s * (0.5f + rr.nextFloat())
            path.lineTo(x + v.s * 0.6f, base - hh)
            x += v.s * (0.9f + rr.nextFloat() * 0.8f)
            path.lineTo(x, base - hh * 0.4f)
        }
        path.lineTo(size.width, base); path.close()
        drawPath(path, if (layer == 0) p.far2.light(0.15f).copy(alpha = 0.7f) else p.far2)
    }

    // tabuleiro (trapézio) com lateral de terra
    val tl = v.o(0f, 0f); val tr = v.o(WORLD_W, 0f); val br = v.o(WORLD_W, WORLD_H); val bl = v.o(0f, WORLD_H)
    val cliffH = v.d(0.7f, WORLD_H)
    val front = Path().apply { moveTo(bl.x, bl.y); lineTo(br.x, br.y); lineTo(br.x, br.y + cliffH); lineTo(bl.x, bl.y + cliffH); close() }
    drawPath(front, Brush.verticalGradient(listOf(p.cliff, p.cliff.dark(0.5f)), bl.y, bl.y + cliffH))
    for (i in 0..14) {
        val fx = bl.x + (br.x - bl.x) * r.nextFloat()
        drawLine(p.cliff.dark(0.35f), Offset(fx, bl.y + cliffH * 0.2f), Offset(fx + 6f, bl.y + cliffH * 0.9f), 3f)
    }
    val board = Path().apply { moveTo(tl.x, tl.y); lineTo(tr.x, tr.y); lineTo(br.x, br.y); lineTo(bl.x, bl.y); close() }
    drawPath(board, Brush.verticalGradient(listOf(p.grass2, p.grass, p.grass.light(0.06f)), tl.y, bl.y))
    clipPath(board) { drawBoard(def, sc, v, r) }
    // luz suave e vinheta ficam fixas no chão (antes eram redesenhadas todo quadro)
    drawLightRays(sc, 0f)
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), Offset(size.width / 2f, size.height / 2f), size.maxDimension * 0.75f))
}

private fun DrawScope.drawBoard(def: LevelDef, sc: Scenery, v: View, r: Random) {
    val p = sc.pal

    // manchas de cor no chão
    repeat(70) {
        val x = r.nextFloat() * WORLD_W; val y = r.nextFloat() * WORLD_H
        val rad = v.d(0.4f + r.nextFloat() * 0.9f, y)
        drawOval(
            (if (r.nextBoolean()) p.grass.light(0.08f) else p.grass2.dark(0.06f)).copy(alpha = 0.5f),
            Offset(v.x(x, y) - rad, v.y(y) - rad * 0.55f), Size(rad * 2, rad * 1.1f),
        )
    }
    // xadrez suave no chão (dá acabamento de arena cuidada)
    for (iy in 0 until WORLD_H.toInt() + 1) for (ix in 0 until WORLD_W.toInt() + 1) {
        if ((ix + iy) % 2 != 0) continue
        val q = Path().apply {
            val a = v.o(ix.toFloat(), iy.toFloat()); moveTo(a.x, a.y)
            val b = v.o(ix + 1f, iy.toFloat()); lineTo(b.x, b.y)
            val c = v.o(ix + 1f, iy + 1f); lineTo(c.x, c.y)
            val d = v.o(ix.toFloat(), iy + 1f); lineTo(d.x, d.y); close()
        }
        drawPath(q, Color.White.copy(alpha = if (def.theme == Theme.SOMBRIO) 0.035f else 0.07f))
    }
    // textura: folhinhas de grama / grãos de areia / neve
    repeat(2600) {
        val x = r.nextFloat() * WORLD_W; val y = r.nextFloat() * WORLD_H
        val c = p.blade[r.nextInt(p.blade.size)]
        val l = v.d(0.07f + r.nextFloat() * 0.07f, y)
        val o = v.o(x, y)
        if (def.theme == Theme.PRADARIA || def.theme == Theme.FLORESTA) {
            drawLine(c, o, Offset(o.x + (r.nextFloat() - 0.5f) * l * 0.6f, o.y - l), 1.6f, StrokeCap.Round)
        } else {
            drawCircle(c.copy(alpha = 0.8f), l * 0.22f, o)
        }
    }

    // estrada: sombra, borda, terra, faixa clara e pedrinhas
    val pts = ArrayList<P>()
    val pp = def.path.points
    for (i in 0 until pp.size - 1) {
        val a = pp[i]; val b = pp[i + 1]
        val n = (a.dist(b) / 0.07f).toInt().coerceAtLeast(1)
        for (j in 0 until n) pts += P(a.x + (b.x - a.x) * j / n, a.y + (b.y - a.y) * j / n)
    }
    pts += pp.last()
    for (q in pts) drawOval(Color.Black.copy(alpha = 0.10f), Offset(v.x(q.x, q.y) - v.d(0.58f, q.y), v.y(q.y) - v.d(0.42f, q.y)), Size(v.d(1.16f, q.y), v.d(0.92f, q.y)))
    for (q in pts) drawOval(Color(0xFF2A1A10).copy(alpha = 0.75f), Offset(v.x(q.x, q.y) - v.d(0.56f, q.y), v.y(q.y) - v.d(0.43f, q.y)), Size(v.d(1.12f, q.y), v.d(0.86f, q.y)))
    for (q in pts) drawOval(p.roadEdge, Offset(v.x(q.x, q.y) - v.d(0.52f, q.y), v.y(q.y) - v.d(0.4f, q.y)), Size(v.d(1.04f, q.y), v.d(0.8f, q.y)))
    for (q in pts) drawOval(p.road, Offset(v.x(q.x, q.y) - v.d(0.44f, q.y), v.y(q.y) - v.d(0.34f, q.y)), Size(v.d(0.88f, q.y), v.d(0.68f, q.y)))
    for (q in pts) drawOval(p.roadLight.copy(alpha = 0.55f), Offset(v.x(q.x, q.y) - v.d(0.18f, q.y), v.y(q.y) - v.d(0.13f, q.y)), Size(v.d(0.36f, q.y), v.d(0.26f, q.y)))
    repeat(420) {
        val q = pts[r.nextInt(pts.size)]
        val ox = (r.nextFloat() - 0.5f) * 0.75f; val oy = (r.nextFloat() - 0.5f) * 0.6f
        val y = q.y + oy
        val rad = v.d(0.02f + r.nextFloat() * 0.04f, y)
        val col = if (r.nextBoolean()) p.roadEdge.copy(alpha = 0.6f) else p.roadLight.light(0.2f)
        drawOval(col, Offset(v.x(q.x + ox, y) - rad, v.y(y) - rad * 0.6f), Size(rad * 2, rad * 1.2f))
    }

    // calçamento: pedras arredondadas com contorno e brilho
    run {
        val step = 0.2f
        var acc = 0f
        for (i in 1 until pts.size) {
            val a = pts[i - 1]; val b = pts[i]
            acc += a.dist(b)
            if (acc < step) continue
            acc = 0f
            val dx = b.x - a.x; val dy = b.y - a.y
            val l = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val nx = -dy / l; val ny = dx / l
            for (k in -1..1) {
                val off = k * 0.25f + (r.nextFloat() - 0.5f) * 0.06f
                val sx = b.x + nx * off + (r.nextFloat() - 0.5f) * 0.05f
                val sy = b.y + ny * off * 0.9f + (r.nextFloat() - 0.5f) * 0.05f
                val o = v.o(sx, sy); val u = v.d(1f, sy)
                val w = u * (0.17f + r.nextFloat() * 0.04f); val hh = w * 0.62f
                val base = lerp(p.roadLight, p.road, r.nextFloat() * 0.6f)
                drawOval(Color(0xFF2A1A10).copy(alpha = 0.45f), Offset(o.x - w / 2f - 1.5f, o.y - hh / 2f - 1f), Size(w + 3f, hh + 3f))
                drawOval(base, Offset(o.x - w / 2f, o.y - hh / 2f), Size(w, hh))
                drawOval(Color.White.copy(alpha = 0.28f), Offset(o.x - w * 0.32f, o.y - hh * 0.4f), Size(w * 0.45f, hh * 0.35f))
            }
        }
    }

    // enfeites rasteiros do tema
    repeat(90) {
        val x = r.nextFloat() * WORLD_W; val y = r.nextFloat() * WORLD_H
        if (def.path.distanceTo(x, y) < 0.7f || def.slots.any { it.dist(x, y) < 0.6f }) return@repeat
        val o = v.o(x, y); val u = v.d(1f, y)
        when (def.theme) {
            Theme.PRADARIA, Theme.FLORESTA -> {
                val col = listOf(Color(0xFFFFE082), Color(0xFFF48FB1), Color.White, Color(0xFFCE93D8))[r.nextInt(4)]
                for (i in 0..2) drawCircle(col, u * 0.035f, Offset(o.x + (r.nextFloat() - 0.5f) * u * 0.2f, o.y + (r.nextFloat() - 0.5f) * u * 0.1f))
            }
            Theme.DESERTO -> drawLine(p.grass2.dark(0.15f), o, Offset(o.x + u * 0.3f, o.y + u * 0.05f), 2f, StrokeCap.Round)
            Theme.NEVE -> drawCircle(Color.White, u * 0.025f, o)
            Theme.SOMBRIO -> {
                val glow = Color(0xFFFF5722)
                drawLine(glow.copy(alpha = 0.7f), o, Offset(o.x + u * 0.25f, o.y + u * 0.06f), 2.5f, StrokeCap.Round)
                drawLine(glow.copy(alpha = 0.25f), o, Offset(o.x + u * 0.25f, o.y + u * 0.06f), 7f, StrokeCap.Round)
            }
        }
    }

    // bases de pedra dos espaços de torre
    for (s in def.slots) {
        val o = v.o(s.x, s.y); val rw = v.d(0.46f, s.y)
        drawOval(Color.Black.copy(alpha = 0.25f), Offset(o.x - rw + rw * 0.15f, o.y - rw * 0.45f + rw * 0.12f), Size(rw * 2, rw * 0.95f))
        val w = rw * 0.08f
        val st = Color(0xFFCFC2A6)
        // anel de pedras com contorno e um miolo de terra batida
        inkOval(shadeOf(st), Offset(o.x - rw, o.y - rw * 0.42f), Size(rw * 2, rw * 0.9f), w)
        drawOval(vert(st, o.y - rw * 0.5f, o.y + rw * 0.3f), Offset(o.x - rw, o.y - rw * 0.5f), Size(rw * 2, rw * 0.86f))
        for (i in 0 until 10) {
            val a = i / 10f * 6.283f
            drawLine(INK.copy(alpha = 0.45f), Offset(o.x + kotlin.math.cos(a) * rw * 0.62f, o.y - rw * 0.07f + kotlin.math.sin(a) * rw * 0.27f),
                Offset(o.x + kotlin.math.cos(a) * rw, o.y - rw * 0.07f + kotlin.math.sin(a) * rw * 0.43f), w * 0.6f)
        }
        drawOval(Color.White.copy(alpha = 0.3f), Offset(o.x - rw * 0.7f, o.y - rw * 0.46f), Size(rw * 0.8f, rw * 0.14f))
        inkOval(vert(Color(0xFFB08C62), o.y - rw * 0.3f, o.y + rw * 0.15f), Offset(o.x - rw * 0.6f, o.y - rw * 0.33f), Size(rw * 1.2f, rw * 0.52f), w * 0.8f)
    }
}
