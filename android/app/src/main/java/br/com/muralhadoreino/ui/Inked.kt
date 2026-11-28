package br.com.muralhadoreino.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/*
 * Desenho "com contorno": cada forma ganha uma borda escura grossa por fora, cor chapada saturada,
 * sombra puxada para o roxo e brilho no topo (estilo de jogo de estratégia mobile).
 */

internal val INK = Color(0xFF1C1230)

private fun inkC(a: Float) = if (a >= 1f) INK else INK.copy(alpha = a)

internal fun DrawScope.ink(p: androidx.compose.ui.graphics.Path, fill: Brush, w: Float, a: Float = 1f) {
    drawPath(p, inkC(a), style = Stroke(w, join = StrokeJoin.Round, cap = StrokeCap.Round))
    drawPath(p, fill)
}

internal fun DrawScope.ink(p: androidx.compose.ui.graphics.Path, fill: Color, w: Float, a: Float = 1f) = ink(p, SolidColor(fill), w, a)

internal fun DrawScope.inkCircle(fill: Brush, r: Float, c: Offset, w: Float, a: Float = 1f) {
    drawCircle(inkC(a), r + w / 2f, c)
    drawCircle(fill, r, c)
}

internal fun DrawScope.inkCircle(fill: Color, r: Float, c: Offset, w: Float, a: Float = 1f) = inkCircle(SolidColor(fill), r, c, w, a)

internal fun DrawScope.inkOval(fill: Brush, tl: Offset, sz: Size, w: Float, a: Float = 1f) {
    drawOval(inkC(a), Offset(tl.x - w / 2f, tl.y - w / 2f), Size(sz.width + w, sz.height + w))
    drawOval(fill, tl, sz)
}

internal fun DrawScope.inkOval(fill: Color, tl: Offset, sz: Size, w: Float, a: Float = 1f) = inkOval(SolidColor(fill), tl, sz, w, a)

internal fun DrawScope.inkRound(fill: Brush, tl: Offset, sz: Size, r: Float, w: Float, a: Float = 1f) {
    drawRoundRect(inkC(a), Offset(tl.x - w / 2f, tl.y - w / 2f), Size(sz.width + w, sz.height + w), CornerRadius(r + w / 2f))
    drawRoundRect(fill, tl, sz, CornerRadius(r))
}

internal fun DrawScope.inkRound(fill: Color, tl: Offset, sz: Size, r: Float, w: Float, a: Float = 1f) = inkRound(SolidColor(fill), tl, sz, r, w, a)

/** Linha grossa com contorno (galhos, pernas, canos). */
internal fun DrawScope.inkLine(c: Color, a0: Offset, b0: Offset, width: Float, w: Float, a: Float = 1f) {
    drawLine(inkC(a), a0, b0, width + w, StrokeCap.Round)
    drawLine(c, a0, b0, width, StrokeCap.Round)
}

/** Degradê lateral: lado claro à esquerda, sombra saturada à direita. */
internal fun side(c: Color, l: Float, r: Float) = Brush.horizontalGradient(listOf(c.light(0.28f), c, c, shadeOf(c)), l, r)

internal fun vert(c: Color, t: Float, b: Float) = Brush.verticalGradient(listOf(c.light(0.25f), c, shadeOf(c)), t, b)

/** Cilindro de pé (torres): corpo, juntas curvas de pedra e tampa por cima. */
internal fun DrawScope.inkCylinder(cx: Float, bot: Float, top: Float, rw: Float, c: Color, w: Float, rows: Int = 0) {
    val eh = rw * 0.36f
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(cx - rw, top); lineTo(cx - rw, bot)
        arcTo(Rect(cx - rw, bot - eh, cx + rw, bot + eh), 180f, -180f, false)
        lineTo(cx + rw, top)
        arcTo(Rect(cx - rw, top - eh, cx + rw, top + eh), 0f, -180f, false)
        close()
    }
    ink(p, side(c, cx - rw, cx + rw), w)
    if (rows > 0) {
        val seam = shadeOf(c).copy(alpha = 0.55f)
        val step = (bot - top) / rows
        for (i in 1 until rows + 1) {
            val yy = top + i * step - step * 0.05f
            drawArc(seam, 0f, 180f, false, Offset(cx - rw, yy - eh), Size(rw * 2f, eh * 2f), style = Stroke(w * 0.45f))
            // juntas verticais alternadas, seguindo a curva
            for (k in 0..2) {
                val f = if (i % 2 == 0) -0.55f + k * 0.55f else -0.28f + k * 0.55f
                if (f > 0.9f) continue
                val sx = cx + rw * f
                val dy = eh * kotlin.math.sqrt((1f - f * f).coerceAtLeast(0f))
                drawLine(seam, Offset(sx, yy + dy - step), Offset(sx, yy + dy), w * 0.45f)
            }
        }
    }
    drawRect(Color.White.copy(alpha = 0.16f), Offset(cx - rw * 0.72f, top), Size(rw * 0.2f, bot - top))
    inkOval(c.light(0.18f), Offset(cx - rw, top - eh), Size(rw * 2f, eh * 2f), w)
}

/** Cone de telhado com telhas e brilho. */
internal fun DrawScope.inkCone(cx: Float, base: Float, apex: Float, rw: Float, c: Color, w: Float) {
    val eh = rw * 0.3f
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(cx - rw, base)
        quadraticTo(cx, base + eh * 2f, cx + rw, base)
        lineTo(cx, apex); close()
    }
    ink(p, side(c, cx - rw, cx + rw), w)
    // fileiras de telhas
    for (i in 1..2) {
        val t = i / 3f
        val yy = base + (apex - base) * t
        val hw = rw * (1f - t)
        drawArc(shadeOf(c).copy(alpha = 0.6f), 0f, 180f, false, Offset(cx - hw, yy - eh * (1f - t)), Size(hw * 2f, eh * 2f * (1f - t)), style = Stroke(w * 0.5f))
    }
    drawLine(Color.White.copy(alpha = 0.4f), Offset(cx - rw * 0.55f, base - (base - apex) * 0.08f), Offset(cx - rw * 0.08f, apex + (base - apex) * 0.15f), w * 0.7f, StrokeCap.Round)
}
