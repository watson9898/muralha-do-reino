package br.com.muralhadoreino.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import br.com.muralhadoreino.core.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Que arma o boneco segura. */
enum class Hold { NADA, ADAGA, CLAVA, MACHADO, ESPADA, ESPADA_LONGA, LANCA, MARTELO, CAJADO, CLAVA_ESPINHOS }

/** Aparência de um boneco humanoide. */
class Look(
    val h: Float,
    val skin: Color,
    val body: Color,
    val legs: Color,
    val trim: Color = Color.Transparent,
    val hold: Hold = Hold.NADA,
    val weaponColor: Color = Color(0xFFCFD8DC),
    val weaponTrim: Color = Color(0xFF6D4C33),
    val effect: Effect = Effect.NENHUM,
    val helm: HelmShape = HelmShape.NENHUM,
    val helmColor: Color = Color(0xFFB0BEC5),
    val helmTrim: Color = Color(0xFFE53935),
    val cape: Color? = null,
    val capeLong: Boolean = false,
    val capeTrim: Color? = null,
    val ears: Boolean = false,
    val tusks: Boolean = false,
    val horns: Boolean = false,
    val crown: Boolean = false,
    val hood: Boolean = false,
    val skeleton: Boolean = false,
    val eyes: Color = Color(0xFF212121),
    val glowEyes: Boolean = false,
    val wide: Float = 1f,
    val armorPlates: Boolean = false,
    val chain: Boolean = false,
    val wings: Color? = null,
    val hair: Color = Color(0xFF4E342E),
    val boots: Color = Color(0xFF3E2723),
    /** tamanho da cabeça (1 = proporção humana) */
    val headK: Float = 1f,
)

/** Pose da animação. */
class Pose(
    val walk: Float = 0f,
    val moving: Boolean = false,
    val faceLeft: Boolean = false,
    /** 0 = sem golpe; 1..3 = golpe do combo (ou 1 para inimigos) */
    val swing: Int = 0,
    /** progresso do golpe 0..1 */
    val prog: Float = 0f,
    val hurt: Boolean = false,
    val time: Float = 0f,
    val alpha: Float = 1f,
    /** giro do especial 1..0 */
    val spin: Float = 0f,
    val frozen: Boolean = false,
)

/** Ângulo do braço da arma (radianos; 0 = para a frente, positivo = para cima). */
private fun armAngle(p: Pose): Float {
    if (p.swing == 0) return -0.55f + sin(p.time * 2.2f) * 0.05f
    val t = p.prog
    return when (p.swing) {
        1 -> lerpF(2.0f, -1.0f, ease(t))           // de cima para baixo
        2 -> lerpF(-0.9f, 1.1f, ease(t))           // de baixo para cima
        else -> lerpF(2.6f, -1.3f, ease(t))        // golpe pesado
    }
}

private fun ease(t: Float) = if (t < 0.35f) t / 0.35f * 0.15f else 0.15f + (t - 0.35f) / 0.65f * 0.85f
fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)

private fun Color.a(alpha: Float) = copy(alpha = this.alpha * alpha)

private fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)

/** Caminho fechado e suave passando perto dos pontos (curvas pelos pontos médios). */
private fun smoothPath(pts: List<Offset>): androidx.compose.ui.graphics.Path = androidx.compose.ui.graphics.Path().apply {
    val n = pts.size
    val s = mid(pts[n - 1], pts[0]); moveTo(s.x, s.y)
    for (i in 0 until n) {
        val p = pts[i]; val m = mid(p, pts[(i + 1) % n])
        quadraticTo(p.x, p.y, m.x, m.y)
    }
    close()
}

/** Trapézio entre a e b com larguras wa e wb (segmento de membro afinando). */
private fun taper(a: Offset, b: Offset, wa: Float, wb: Float): androidx.compose.ui.graphics.Path {
    val dx = b.x - a.x; val dy = b.y - a.y
    val l = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val nx = -dy / l; val ny = dx / l
    return Path().apply {
        moveTo(a.x + nx * wa / 2f, a.y + ny * wa / 2f); lineTo(b.x + nx * wb / 2f, b.y + ny * wb / 2f)
        lineTo(b.x - nx * wb / 2f, b.y - ny * wb / 2f); lineTo(a.x - nx * wa / 2f, a.y - ny * wa / 2f); close()
    }
}

/** Com muitos inimigos na tela, desenha os bonecos com menos detalhe (mais leve). */
internal var lowDetail = false
private var liteNow = false

/** Segmento de membro com contorno, volume e brilho do lado da luz (cima/esquerda). */
/** Unidades desenhadas maiores que o tamanho "de jogo" para ficarem chamativas na arena. */
const val UNIT_SCALE = 1.3f

/** Estilo robusto: membros mais grossos que o normal. */
private const val CHUNK = 1.32f
/** Sombra mais saturada que a cor (puxa para o roxo-azulado), em vez de só escurecer. */
internal fun shadeOf(c: Color): Color = lerp(c.dark(0.28f), Color(0xFF3A2380).copy(alpha = c.alpha), 0.22f)

private fun DrawScope.limb(a: Offset, b: Offset, wa0: Float, wb0: Float, c: Color, ol: Color, ow: Float) {
    val wa = wa0 * CHUNK; val wb = wb0 * CHUNK
    drawPath(taper(a, b, wa + ow * 2f, wb + ow * 2f), ol)
    drawCircle(ol, wa / 2f + ow, a); drawCircle(ol, wb / 2f + ow, b)
    drawPath(taper(a, b, wa, wb), c)
    drawCircle(c, wa / 2f, a); drawCircle(c, wb / 2f, b)
    val dx = b.x - a.x; val dy = b.y - a.y
    val l = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    var nx = -dy / l; var ny = dx / l
    if (nx + ny > 0f) { nx = -nx; ny = -ny }
    if (liteNow) return
    // cel-shading: faixa de sombra chapada + fio de brilho (estilo anime)
    val m = minOf(wa, wb)
    drawLine(shadeOf(c), Offset(a.x - nx * m * 0.27f, a.y - ny * m * 0.27f), Offset(b.x - nx * m * 0.27f, b.y - ny * m * 0.27f), m * 0.42f, StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.22f * c.alpha), Offset(a.x + nx * m * 0.2f, a.y + ny * m * 0.2f), Offset(b.x + nx * m * 0.2f, b.y + ny * m * 0.2f), m * 0.34f, StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.55f * c.alpha), Offset(a.x + nx * m * 0.3f, a.y + ny * m * 0.3f), Offset(b.x + nx * m * 0.3f, b.y + ny * m * 0.3f), m * 0.09f, StrokeCap.Round)
}

/** Cotovelo/joelho por cinemática inversa de dois ossos; dobra para baixo/para trás. */
private fun bend(s: Offset, e: Offset, l1: Float, l2: Float, dir: Float): Offset {
    val dx = e.x - s.x; val dy = e.y - s.y
    val d = sqrt(dx * dx + dy * dy).coerceIn(0.001f, l1 + l2 - 0.001f)
    val a = (l1 * l1 - l2 * l2 + d * d) / (2f * d)
    val hg = sqrt((l1 * l1 - a * a).coerceAtLeast(0f))
    val ux = dx / d; val uy = dy / d
    val px = s.x + ux * a; val py = s.y + uy * a
    val c1 = Offset(px - uy * hg, py + ux * hg); val c2 = Offset(px + uy * hg, py - ux * hg)
    fun score(c: Offset) = c.y - dir * c.x * 0.35f
    return if (score(c1) >= score(c2)) c1 else c2
}

private fun twoHanded(w: Hold) = w == Hold.ESPADA_LONGA || w == Hold.MARTELO || w == Hold.LANCA

/** Distância da mão de trás até a mão da arma, ao longo do cabo (em unidades de altura). */
private fun backGrip(w: Hold) = when (w) { Hold.LANCA -> 0.2f; Hold.MARTELO -> 0.07f; else -> 0.075f }

/**
 * Desenha um boneco humanoide com os pés em (x, y) do mundo.
 * Vista de perfil (virado para esquerda ou direita), proporções de ~6,5 cabeças, membros
 * com joelho e cotovelo, contorno escuro e luz vinda de cima à esquerda.
 */
fun DrawScope.drawHumanoid(v: View, x: Float, y: Float, z0: Float, lk: Look, p: Pose) {
    val dir = if (p.faceLeft) -1f else 1f
    val h = lk.h * UNIT_SCALE
    val al = p.alpha
    val u = v.d(1f, y)
    val uh = u * h
    val W = lk.wide
    val hurtMix = if (p.hurt) 0.6f else 0f
    fun tint(c: Color) = (if (hurtMix > 0f) lerp(c, Color.White, hurtMix) else if (p.frozen) lerp(c, Color(0xFF81D4FA), 0.35f) else c).a(al)
    val ol = tint(Color(0xFF1A120D).copy(alpha = 0.7f))
    val ow = maxOf(1f, uh * 0.012f)
    val lite = lowDetail || uh < 55f
    liteNow = lite

    // ---------- pernas (cinemática direta) ----------
    val ph = p.walk * 7f
    val thighL = 0.2f; val shinL = 0.19f
    fun legAng(sgn: Float): Pair<Float, Float> {
        if (!p.moving) {
            val t = sgn * 0.08f
            return t to (t - 0.1f)
        }
        val s = ph + if (sgn > 0f) 0f else PI.toFloat()
        val t = sin(s) * 0.5f
        val k = 0.12f + 0.8f * maxOf(0f, cos(s))
        return t to (t - k)
    }
    val legF = legAng(1f); val legB = legAng(-1f)
    fun ext(l: Pair<Float, Float>) = cos(l.first) * thighL + cos(l.second) * shinL
    val hipZ = 0.05f + maxOf(ext(legF), ext(legB))
    val bob = hipZ - 0.535f + (if (p.moving) 0f else sin(p.time * 2.2f) * 0.004f)
    fun pt(dx: Float, dz: Float) = Offset(v.x(x + dx * h * dir, y), v.y(y, z0 + dz * h))
    // parte de cima do corpo (com balanço): tronco 15% mais curto e 30% mais largo (proporção robusta)
    fun pb(dx: Float, dz: Float) = pt(dx * W * 1.55f, 0.535f + bob + (dz - 0.535f) * 0.85f)

    // sombra
    if (z0 < 0.05f) drawOval(Color.Black.copy(alpha = 0.3f * al), Offset(v.x(x, y) - uh * 0.32f * W, v.y(y) - uh * 0.07f), Size(uh * 0.64f * W, uh * 0.15f))

    // asas (demônio)
    lk.wings?.let { wc ->
        val flap = sin(p.time * 3f) * 0.12f
        for (side in listOf(-1f, 1f)) {
            val w = Path().apply {
                val a = pb(-0.05f * side, 0.72f); moveTo(a.x, a.y)
                val b = pb(-0.55f * side, 1.15f + flap); lineTo(b.x, b.y)
                val c = pb(-0.68f * side, 0.78f); lineTo(c.x, c.y)
                val d = pb(-0.4f * side, 0.56f); lineTo(d.x, d.y); close()
            }
            drawPath(w, tint(wc.dark(0.2f)))
            drawPath(w, ol, style = Stroke(ow))
        }
    }

    // capa atrás do corpo
    lk.cape?.let { cc ->
        val wave = sin(p.time * 5f + p.walk * 6f) * 0.05f + if (p.moving) 0.1f else 0f
        val len = if (lk.capeLong) 0.66f else 0.42f
        val a = pb(-0.07f, 0.79f); val b = pb(0.03f, 0.8f)
        val e1 = pt(-0.16f - wave, 0.79f - len + 0.04f + bob)
        val e2 = pt(-0.3f - wave * 1.4f, 0.79f - len + 0.1f + bob)
        val c = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(e1.x, e1.y); lineTo(e2.x, e2.y); close() }
        drawPath(c, Brush.verticalGradient(listOf(tint(cc), tint(cc.dark(0.35f))), a.y, e1.y))
        drawPath(c, ol, style = Stroke(ow))
        lk.capeTrim?.let { drawLine(tint(it), e1, e2, uh * 0.03f, StrokeCap.Round) }
    }

    val boot = tint(lk.boots)
    fun drawLeg(l: Pair<Float, Float>, back: Boolean) {
        val shade = if (back) 0.28f else 0f
        val hip = pt((if (back) -0.012f else 0.012f) * W, hipZ)
        val knee = Offset(hip.x + dir * sin(l.first) * thighL * uh, hip.y + cos(l.first) * thighL * uh)
        val ank = Offset(knee.x + dir * sin(l.second) * shinL * uh, knee.y + cos(l.second) * shinL * uh)
        val legC = tint(lk.legs.dark(shade))
        limb(hip, knee, uh * 0.135f * W, uh * 0.095f * W, legC, ol, ow)
        limb(knee, ank, uh * 0.095f * W, uh * 0.07f * W, legC, ol, ow)
        // bota: cano + pé (a ponta desce quando a perna está atrás)
        val fa = minOf(0f, l.second) * 0.7f
        val heel = Offset(ank.x - dir * uh * 0.03f, ank.y + uh * 0.026f)
        val toe = Offset(ank.x + dir * cos(fa) * uh * 0.115f, ank.y - sin(fa) * uh * 0.115f + uh * 0.032f)
        val bc = if (back) boot.dark(0.25f) else boot
        val shaft = Offset(knee.x + (ank.x - knee.x) * 0.45f, knee.y + (ank.y - knee.y) * 0.45f)
        if (!lk.skeleton) limb(shaft, ank, uh * 0.064f * W, uh * 0.058f * W, bc, ol, ow)
        limb(heel, toe, uh * 0.06f * W, uh * 0.042f * W, bc, ol, ow)
    }

    // ---------- braços ----------
    val l1 = uh * 0.14f; val l2 = uh * 0.13f
    val sleeve = tint(lk.body.light(0.04f))
    val forearmC = tint(if (lk.armorPlates || lk.chain) lk.body.dark(0.08f) else if (lk.skeleton) lk.skin else lk.body.dark(0.04f))
    val handC = tint(if (lk.armorPlates) lk.body.dark(0.2f) else lk.skin)
    // no giro a arma fica na horizontal, varrendo em volta do corpo
    val ang = if (p.spin > 0f) 0.12f + 0.22f * sin(p.spin * 25f) else armAngle(p)
    val sh = pb(0.012f, 0.765f)
    val hand = Offset(sh.x + dir * cos(ang) * uh * 0.25f, sh.y - sin(ang) * uh * 0.25f)
    val wdx = dir * cos(ang); val wdy = -sin(ang)
    val bsh = pb(-0.02f, 0.765f)
    // mão de trás no cabo das armas de duas mãos, quando alcança
    val grip = backGrip(lk.hold) * uh
    val hand2 = Offset(hand.x - wdx * grip, hand.y - wdy * grip)
    val gripReach = sqrt((hand2.x - bsh.x) * (hand2.x - bsh.x) + (hand2.y - bsh.y) * (hand2.y - bsh.y))
    val useGrip = twoHanded(lk.hold) && p.spin <= 0f && gripReach < (l1 + l2) * 0.98f

    fun drawBackArmFree() {
        val sw = if (p.moving) sin(ph) * 0.45f else 0.05f + sin(p.time * 2.2f) * 0.02f
        val el = Offset(bsh.x + dir * sin(sw) * l1, bsh.y + cos(sw) * l1)
        val fa = sw + 0.45f
        val hd = Offset(el.x + dir * sin(fa) * l2, el.y + cos(fa) * l2)
        limb(bsh, el, uh * 0.07f * W, uh * 0.056f * W, sleeve.dark(0.3f), ol, ow)
        limb(el, hd, uh * 0.054f * W, uh * 0.044f * W, forearmC.dark(0.3f), ol, ow)
        drawCircle(ol, uh * 0.03f + ow, hd); drawCircle(handC.dark(0.25f), uh * 0.03f, hd)
    }

    drawLeg(legB, back = true)
    if (!useGrip) drawBackArmFree()
    drawLeg(legF, back = false)

    // ---------- tronco ----------
    val torsoPts = listOf(
        pb(-0.075f, 0.79f), pb(-0.098f, 0.7f), pb(-0.072f, 0.6f), pb(-0.088f, 0.53f), pb(-0.055f, 0.48f),
        pb(0.06f, 0.48f), pb(0.078f, 0.56f), pb(0.098f, 0.665f), pb(0.088f, 0.75f), pb(0.04f, 0.805f), pb(-0.02f, 0.815f),
    )
    val torso = smoothPath(torsoPts)
    val tl = pb(-0.1f, 0.8f); val br = pb(0.1f, 0.48f)
    val tx0 = minOf(tl.x, br.x); val tx1 = maxOf(tl.x, br.x)
    drawPath(torso, ol, style = Stroke(ow * 2f))
    drawPath(torso, tint(lk.body))
    if (!lite) clipPath(torso) {
        drawPath(Path().apply { val a = pb(-0.14f, 0.61f); moveTo(a.x, a.y); val b = pb(0.14f, 0.57f); lineTo(b.x, b.y); val c = pb(0.14f, 0.43f); lineTo(c.x, c.y); val d = pb(-0.14f, 0.43f); lineTo(d.x, d.y); close() }, tint(shadeOf(lk.body)))
        drawPath(Path().apply { val a = pb(-0.14f, 0.84f); moveTo(a.x, a.y); val b = pb(-0.065f, 0.84f); lineTo(b.x, b.y); val c = pb(-0.055f, 0.43f); lineTo(c.x, c.y); val d = pb(-0.14f, 0.43f); lineTo(d.x, d.y); close() }, tint(shadeOf(lk.body)))
        drawPath(Path().apply { val a = pb(0.035f, 0.8f); moveTo(a.x, a.y); val b = pb(0.12f, 0.75f); lineTo(b.x, b.y); val c = pb(0.12f, 0.64f); lineTo(c.x, c.y); val d = pb(0.07f, 0.67f); lineTo(d.x, d.y); close() }, tint(lk.body.light(0.3f)))
    }
    @Suppress("UNUSED_VARIABLE") val unusedTx = tx0 + tx1
    if (lk.armorPlates) {
        drawOval(Color.White.copy(alpha = 0.3f * al), Offset(pb(0.055f, 0.72f).x - uh * 0.035f, pb(0f, 0.72f).y - uh * 0.03f), Size(uh * 0.07f, uh * 0.06f))
        for (z in listOf(0.62f, 0.67f)) drawLine(tint(lk.body.dark(0.4f)), pb(-0.075f, z), pb(0.085f, z + 0.005f), uh * 0.008f)
    }
    if (lk.chain) for (i in 0..5) for (j in 0..4)
        drawCircle(tint(lk.body.dark(0.35f)), uh * 0.006f, pb(-0.06f + i * 0.025f + (j % 2) * 0.012f, 0.57f + j * 0.045f))
    if (lk.skeleton) {
        for (i in 0..3) drawLine(tint(Color(0xFF5D5446)), pb(-0.055f, 0.6f + i * 0.045f), pb(0.07f, 0.61f + i * 0.045f), uh * 0.012f, StrokeCap.Round)
        drawLine(tint(Color(0xFF5D5446)), pb(-0.06f, 0.56f), pb(-0.07f, 0.78f), uh * 0.016f, StrokeCap.Round)
    }
    if (lk.trim != Color.Transparent) {
        drawLine(tint(lk.trim), pb(0.035f, 0.8f), pb(-0.07f, 0.785f), uh * 0.022f, StrokeCap.Round)
        drawLine(tint(lk.trim), pb(0.09f, 0.7f), pb(0.07f, 0.55f), uh * 0.012f, StrokeCap.Round)
    }
    // saia da túnica / tassetes (cobre o alto das coxas)
    val sk = if (p.moving) sin(ph) * 0.015f else 0f
    val skirt = smoothPath(listOf(pb(-0.09f, 0.55f), pb(0.08f, 0.55f), pb(0.09f + sk, 0.47f), pb(0.1f + sk, 0.41f), pb(-0.1f - sk, 0.41f), pb(-0.1f - sk, 0.47f)))
    val skirtC = if (lk.skeleton) Color(0xFF5D4037) else lk.body.dark(0.12f)
    drawPath(skirt, ol, style = Stroke(ow * 2f))
    drawPath(skirt, tint(skirtC))
    if (!lite) clipPath(skirt) { drawRect(tint(skirtC.dark(0.3f)), Offset(minOf(pb(-0.2f, 0f).x, pb(0.2f, 0f).x), pb(0f, 0.47f).y), Size(uh * 0.4f * W, uh * 0.1f)) }
    // cinto
    limb(pb(-0.088f, 0.535f), pb(0.08f, 0.535f), uh * 0.038f, uh * 0.038f, tint(Color(0xFF4E342E)), ol, ow * 0.6f)
    val bk = pb(0.072f, 0.535f)
    drawRect(tint(Color(0xFFFFC107)), Offset(bk.x - uh * 0.016f, bk.y - uh * 0.016f), Size(uh * 0.032f, uh * 0.032f))

    // ---------- pescoço e cabeça ----------
    val hr = uh * 0.08f * lk.headK * 1.55f
    val neckW = uh * (0.05f + 0.025f * (W - 1f).coerceAtLeast(0f))
    limb(pb(0f, 0.79f), pb(0.02f, 0.845f), neckW, neckW * 0.92f, tint(if (lk.skeleton) lk.skin.dark(0.2f) else lk.skin.dark(0.15f)), ol, ow)
    val head = pt(0.03f, 0.535f + bob + (0.845f - 0.535f) * 0.85f + 0.08f * lk.headK * 1.55f * 0.72f)
    fun hp(fx: Float, fz: Float) = Offset(head.x + dir * fx * hr, head.y - fz * hr)
    val face = smoothPath(listOf(
        hp(-0.3f, -0.8f), hp(-0.85f, -0.35f), hp(-0.95f, 0.2f), hp(-0.7f, 0.75f), hp(-0.1f, 1.0f), hp(0.5f, 0.86f),
        hp(0.82f, 0.45f), hp(0.88f, 0.12f), hp(0.84f, 0.0f), hp(1.1f, -0.24f), hp(0.86f, -0.36f), hp(0.92f, -0.52f),
        hp(0.82f, -0.66f), hp(0.82f, -0.84f), hp(0.45f, -0.98f), hp(0.1f, -0.85f),
    ))
    drawPath(face, ol, style = Stroke(ow * 2f))
    drawPath(face, tint(lk.skin))
    if (!lite) clipPath(face) {
        drawPath(Path().apply { val a = hp(-1.3f, -0.15f); moveTo(a.x, a.y); val b = hp(0.3f, -0.62f); lineTo(b.x, b.y); val c = hp(1.3f, -0.9f); lineTo(c.x, c.y); val d = hp(1.3f, -1.3f); lineTo(d.x, d.y); val e2 = hp(-1.3f, -1.3f); lineTo(e2.x, e2.y); close() }, tint(lk.skin.dark(0.2f)))
        drawCircle(tint(lk.skin.light(0.25f)), hr * 0.35f, hp(0.35f, 0.55f))
    }
    val bare = lk.helm == HelmShape.NENHUM && !lk.hood
    val human = !lk.skeleton && !lk.ears && !lk.horns && !lk.tusks
    // cabelo
    if (bare && human) {
        val hairPts = listOf(
            0.95f to 0.3f, 0.6f to 0.62f, 0.85f to 1.0f, 0.38f to 0.98f, 0.3f to 1.42f, -0.05f to 1.08f, -0.5f to 1.36f,
            -0.62f to 0.98f, -1.22f to 0.98f, -0.96f to 0.5f, -1.32f to 0.08f, -0.92f to -0.08f, -1.05f to -0.6f,
            -0.56f to -0.32f, -0.44f to 0.1f, -0.18f to 0.36f, 0.12f to 0.5f, 0.36f to 0.3f, 0.52f to 0.5f,
        )
        val hair = Path().apply {
            hairPts.forEachIndexed { i, (fx, fz) -> val q = hp(fx, fz); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }
            close()
        }
        drawPath(hair, ol, style = Stroke(ow * 2f, join = StrokeJoin.Round))
        drawPath(hair, tint(lk.hair))
        if (!lite) clipPath(hair) {
            drawPath(Path().apply { val a = hp(-1.4f, 0.2f); moveTo(a.x, a.y); val b = hp(1.0f, 0.2f); lineTo(b.x, b.y); val c = hp(1.0f, -0.8f); lineTo(c.x, c.y); val d = hp(-1.4f, -0.8f); lineTo(d.x, d.y); close() }, tint(lk.hair.dark(0.3f)))
            // brilho do cabelo (faixa clara típica de anime)
            drawArc(tint(lk.hair.light(0.45f)), 200f, 110f, false, Offset(head.x - hr * 0.75f, head.y - hr * 1.05f), Size(hr * 1.5f, hr * 1.2f), style = Stroke(hr * 0.16f, cap = StrokeCap.Round))
        }
    }
    // orelha
    if (lk.ears) {
        val e = Path().apply { val a = hp(0.0f, 0.2f); moveTo(a.x, a.y); val b = hp(-1.05f, 0.8f); lineTo(b.x, b.y); val c = hp(-0.2f, -0.32f); lineTo(c.x, c.y); close() }
        drawPath(e, ol, style = Stroke(ow * 2f)); drawPath(e, tint(lk.skin.dark(0.1f)))
        drawLine(tint(lk.skin.dark(0.35f)), hp(-0.15f, 0.05f), hp(-0.7f, 0.5f), hr * 0.08f, StrokeCap.Round)
    } else if (bare && !lk.skeleton && !lk.crown) {
        val ec = hp(-0.15f, -0.05f)
        drawOval(ol, Offset(ec.x - hr * 0.17f - ow, ec.y - hr * 0.25f - ow), Size(hr * 0.34f + ow * 2f, hr * 0.5f + ow * 2f))
        drawOval(tint(lk.skin.dark(0.08f)), Offset(ec.x - hr * 0.17f, ec.y - hr * 0.25f), Size(hr * 0.34f, hr * 0.5f))
        drawCircle(tint(lk.skin.dark(0.35f)), hr * 0.07f, ec)
    }
    if (lk.horns) for ((i, s) in listOf(0.3f, 0f).withIndex()) {
        val hn = Path().apply {
            val a = hp(-0.2f + s, 0.7f); moveTo(a.x, a.y)
            val c1 = hp(-0.75f + s, 1.5f); val t = hp(0.15f + s, 2.05f); quadraticTo(c1.x, c1.y, t.x, t.y)
            val c2 = hp(-0.1f + s, 1.35f); val b = hp(0.3f + s, 0.82f); quadraticTo(c2.x, c2.y, b.x, b.y); close()
        }
        drawPath(hn, ol, style = Stroke(ow * 2f))
        drawPath(hn, tint(Color(0xFF3E2723).light(if (i == 0) 0f else 0.12f)))
    }
    // olhos e expressão
    val eye = hp(0.53f, -0.03f)
    val fierce = lk.tusks || lk.ears || lk.glowEyes || lk.horns
    if (lk.skeleton) {
        drawCircle(tint(Color(0xFF1B1B1B)), hr * 0.22f, eye)
        drawLine(tint(Color(0xFF5D5446)), hp(0.6f, -0.62f), hp(0.88f, -0.62f), hr * 0.06f)
        for (i in 0..2) drawLine(tint(Color(0xFF5D5446)), hp(0.62f + i * 0.1f, -0.52f), hp(0.62f + i * 0.1f, -0.72f), hr * 0.04f)
    } else {
        if (lk.glowEyes) drawCircle(Color(0xFFFF3D00).copy(alpha = 0.4f * al), hr * 0.36f, eye)
        val eh = if (fierce) 0.2f else 0.32f
        drawOval(tint(if (lk.glowEyes) Color(0xFFFFCCBC) else Color.White), Offset(eye.x - hr * 0.19f, eye.y - hr * eh / 2f), Size(hr * 0.38f, hr * eh))
        val iris = if (lk.glowEyes) Color(0xFFFF3D00) else lk.eyes
        val ic = Offset(eye.x + dir * hr * 0.07f, eye.y)
        drawOval(tint(iris), Offset(ic.x - hr * 0.1f, ic.y - hr * eh * 0.45f), Size(hr * 0.2f, hr * eh * 0.9f))
        drawOval(tint(iris.light(0.35f)), Offset(ic.x - hr * 0.07f, ic.y), Size(hr * 0.14f, hr * eh * 0.4f))
        drawCircle(tint(Color.Black), hr * 0.045f, ic)
        drawCircle(Color.White.copy(alpha = al), hr * 0.05f, Offset(ic.x - dir * hr * 0.03f, ic.y - hr * eh * 0.22f))
        // cílio superior grosso
        drawLine(tint(Color(0xFF1A120D)), Offset(eye.x - hr * 0.21f, eye.y - hr * eh / 2f), Offset(eye.x + hr * 0.21f, eye.y - hr * eh / 2f + dir * 0f), hr * 0.08f, StrokeCap.Round)
        drawLine(tint(Color(0xFF1A120D)), Offset(eye.x + dir * hr * 0.2f, eye.y - hr * eh / 2f), Offset(eye.x + dir * hr * 0.3f, eye.y - hr * eh / 2f - hr * 0.06f), hr * 0.06f, StrokeCap.Round)
        val browC = tint(if (bare && human) lk.hair.dark(0.3f) else lk.skin.dark(0.5f))
        if (fierce) drawLine(browC, hp(0.32f, 0.26f), hp(0.8f, 0.1f), hr * 0.1f, StrokeCap.Round)
        else drawLine(browC, hp(0.36f, 0.24f), hp(0.76f, 0.26f), hr * 0.08f, StrokeCap.Round)
        drawLine(tint(lk.skin.dark(0.45f)), hp(0.68f, -0.55f), hp(0.88f, -0.52f), hr * 0.06f, StrokeCap.Round)
    }
    if (lk.tusks) limb(hp(0.78f, -0.62f), hp(0.92f, -0.22f), hr * 0.16f, hr * 0.05f, tint(Color(0xFFFFF8E1)), ol, ow * 0.6f)
    // elmo/capuz/coroa
    drawHelm(head, hr, dir, lk, ::tint, p.time)

    // ---------- braço de trás segurando o cabo (armas de duas mãos) ----------
    if (useGrip) {
        val el = bend(bsh, hand2, l1, l2, dir)
        limb(bsh, el, uh * 0.07f * W, uh * 0.056f * W, sleeve.dark(0.25f), ol, ow)
        limb(el, hand2, uh * 0.054f * W, uh * 0.044f * W, forearmC.dark(0.25f), ol, ow)
    }

    // ---------- braço da arma + arma ----------
    // rastro do golpe
    if (p.swing > 0 && p.prog in 0.3f..0.95f && lk.hold != Hold.NADA) {
        val reachPx = uh * (0.25f + weaponLen(lk.hold))
        val startA = armAngle(Pose(swing = p.swing, prog = 0.3f))
        val trailCol = when (lk.effect) { Effect.FOGO -> Color(0xFFFF7043); Effect.GELO -> Color(0xFF81D4FA); Effect.RAIO -> Color(0xFFFFF176); else -> Color.White }
        val path = Path()
        val steps = 10
        for (i in 0..steps) {
            val a = lerpF(startA, ang, i / steps.toFloat())
            val o = Offset(sh.x + dir * cos(a) * reachPx, sh.y - sin(a) * reachPx)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        for (i in steps downTo 0) {
            val a = lerpF(startA, ang, i / steps.toFloat())
            val o = Offset(sh.x + dir * cos(a) * reachPx * 0.72f, sh.y - sin(a) * reachPx * 0.72f)
            path.lineTo(o.x, o.y)
        }
        path.close()
        drawPath(path, Brush.radialGradient(listOf(trailCol.copy(alpha = 0f), trailCol.copy(alpha = 0.32f * al)), sh, reachPx))
    }
    val el = bend(sh, hand, l1, l2, dir)
    limb(sh, el, uh * 0.088f * W, uh * 0.072f * W, sleeve, ol, ow)
    limb(el, hand, uh * 0.07f * W, uh * 0.06f * W, forearmC, ol, ow)
    if (!lk.skeleton && lk.trim != Color.Transparent)
        limb(Offset(el.x + (hand.x - el.x) * 0.45f, el.y + (hand.y - el.y) * 0.45f), Offset(el.x + (hand.x - el.x) * 0.85f, el.y + (hand.y - el.y) * 0.85f), uh * 0.06f * W, uh * 0.054f * W, tint(lk.trim.dark(0.15f)), ol, ow * 0.6f)
    if (lk.armorPlates) {
        val pr = uh * 0.082f * W
        drawCircle(ol, pr + ow, sh)
        drawCircle(Brush.radialGradient(listOf(tint(lk.body.light(0.45f)), tint(lk.body), tint(lk.body.dark(0.4f))), Offset(sh.x - pr * 0.4f, sh.y - pr * 0.4f), pr * 1.4f), pr, sh)
    }
    drawWeapon(hand, ang, dir, uh, lk, al, p.time)
    // punhos fechados por cima do cabo
    val fr = uh * 0.05f
    drawCircle(ol, fr + ow, hand); drawCircle(handC, fr, hand)
    drawCircle(Color.White.copy(alpha = 0.2f * al), fr * 0.45f, Offset(hand.x - fr * 0.3f, hand.y - fr * 0.3f))
    if (useGrip) { drawCircle(ol, fr + ow, hand2); drawCircle(handC.dark(0.15f), fr, hand2) }
}

private fun weaponLen(w: Hold) = when (w) {
    Hold.ADAGA -> 0.28f; Hold.CLAVA, Hold.CLAVA_ESPINHOS -> 0.5f; Hold.MACHADO -> 0.55f; Hold.ESPADA -> 0.55f
    Hold.ESPADA_LONGA -> 0.75f; Hold.LANCA -> 1.0f; Hold.MARTELO -> 0.62f; Hold.CAJADO -> 0.9f; Hold.NADA -> 0f
}

private fun DrawScope.drawHelm(head: Offset, hr: Float, dir: Float, lk: Look, tint: (Color) -> Color, time: Float) {
    when {
        lk.crown -> {
            val c = Path().apply {
                moveTo(head.x - hr * 0.8f, head.y - hr * 0.55f); lineTo(head.x - hr * 0.8f, head.y - hr * 1.3f); lineTo(head.x - hr * 0.4f, head.y - hr * 0.95f)
                lineTo(head.x, head.y - hr * 1.45f); lineTo(head.x + hr * 0.4f, head.y - hr * 0.95f); lineTo(head.x + hr * 0.8f, head.y - hr * 1.3f); lineTo(head.x + hr * 0.8f, head.y - hr * 0.55f); close()
            }
            drawPath(c, Brush.verticalGradient(listOf(tint(Color(0xFFFFE082)), tint(Color(0xFFFFA000))), head.y - hr * 1.45f, head.y - hr * 0.55f))
            drawCircle(tint(Color(0xFFE53935)), hr * 0.14f, Offset(head.x, head.y - hr * 0.8f))
        }
        lk.hood -> {
            drawArc(tint(lk.body.dark(0.15f)), 160f, 220f, true, Offset(head.x - hr * 1.15f, head.y - hr * 1.2f), Size(hr * 2.3f, hr * 2.2f))
            drawCircle(tint(lk.skin.dark(0.4f)), hr * 0.6f, Offset(head.x + dir * hr * 0.25f, head.y))
        }
    }
    val hc = lk.helmColor
    when (lk.helm) {
        HelmShape.NENHUM -> {}
        HelmShape.CAPUZ -> {
            drawArc(tint(hc), 150f, 240f, true, Offset(head.x - hr * 1.2f, head.y - hr * 1.25f), Size(hr * 2.4f, hr * 2.3f))
            drawCircle(tint(Color(0xFFFFCC99).dark(0.15f)), hr * 0.62f, Offset(head.x + dir * hr * 0.3f, head.y))
            drawCircle(tint(Color(0xFF212121)), hr * 0.12f, Offset(head.x + dir * hr * 0.5f, head.y - hr * 0.1f))
        }
        else -> {
            drawArc(Brush.radialGradient(listOf(tint(hc.light(0.4f)), tint(hc), tint(hc.dark(0.35f))), Offset(head.x - hr * 0.4f, head.y - hr * 0.6f), hr * 1.6f),
                180f, 180f, true, Offset(head.x - hr * 1.08f, head.y - hr * 1.12f), Size(hr * 2.16f, hr * 1.9f))
            drawLine(tint(hc.dark(0.3f)), Offset(head.x - hr * 1.05f, head.y - hr * 0.18f), Offset(head.x + hr * 1.05f, head.y - hr * 0.18f), hr * 0.18f)
            drawLine(tint(hc.dark(0.45f)), Offset(head.x + dir * hr * 0.2f, head.y - hr * 0.95f), Offset(head.x + dir * hr * 0.2f, head.y - hr * 0.2f), hr * 0.1f)
            when (lk.helm) {
                HelmShape.PLUMAS -> {
                    val sway = sin(time * 4f) * hr * 0.2f
                    val pl = Path().apply {
                        moveTo(head.x, head.y - hr * 1.05f)
                        quadraticTo(head.x - dir * hr * 0.6f + sway, head.y - hr * 2.2f, head.x - dir * hr * 1.6f + sway, head.y - hr * 1.5f)
                        quadraticTo(head.x - dir * hr * 0.6f, head.y - hr * 1.4f, head.x, head.y - hr * 1.05f)
                    }
                    drawPath(pl, tint(lk.helmTrim))
                }
                HelmShape.CHIFRES -> for (s in listOf(-1f, 1f)) {
                    val hp = Path().apply {
                        moveTo(head.x + s * hr * 0.8f, head.y - hr * 0.6f)
                        quadraticTo(head.x + s * hr * 1.8f, head.y - hr * 0.8f, head.x + s * hr * 1.7f, head.y - hr * 1.9f)
                        quadraticTo(head.x + s * hr * 1.2f, head.y - hr * 1.0f, head.x + s * hr * 0.6f, head.y - hr * 0.95f); close()
                    }
                    drawPath(hp, tint(lk.helmTrim))
                }
                HelmShape.COROA -> {
                    for (i in -2..2) {
                        val bx = head.x + i * hr * 0.4f
                        val sp = Path().apply { moveTo(bx - hr * 0.18f, head.y - hr * 1.0f); lineTo(bx, head.y - hr * 1.55f); lineTo(bx + hr * 0.18f, head.y - hr * 1.0f); close() }
                        drawPath(sp, tint(Color(0xFFFFC107)))
                    }
                    drawCircle(tint(lk.helmTrim), hr * 0.15f, Offset(head.x, head.y - hr * 0.7f))
                }
                else -> {}
            }
        }
    }
}

private fun DrawScope.drawWeapon(hand: Offset, ang: Float, dir: Float, uh: Float, lk: Look, al: Float, time: Float) {
    if (lk.hold == Hold.NADA) return
    val len = weaponLen(lk.hold) * uh
    val dx = dir * cos(ang); val dy = -sin(ang)
    fun at(f: Float) = Offset(hand.x + dx * len * f, hand.y + dy * len * f)
    val px = -dy; val py = dx // perpendicular
    val wc = lk.weaponColor.a(al); val tc = lk.weaponTrim.a(al)
    val glow = when (lk.effect) { Effect.FOGO -> Color(0xFFFF6D00); Effect.GELO -> Color(0xFF4FC3F7); Effect.RAIO -> Color(0xFFFFEB3B); else -> null }
    if (glow != null) {
        val pulse = 0.5f + 0.5f * sin(time * 8f)
        drawLine(glow.copy(alpha = (0.25f + 0.15f * pulse) * al), at(0.15f), at(1f), uh * 0.12f, StrokeCap.Round)
    }
    when (lk.hold) {
        Hold.ADAGA, Hold.ESPADA, Hold.ESPADA_LONGA -> {
            drawLine(tc, at(-0.12f), at(0.08f), uh * 0.035f, StrokeCap.Round)
            val g = at(0.1f)
            drawLine(tc.light(0.2f), Offset(g.x - px * uh * 0.07f, g.y - py * uh * 0.07f), Offset(g.x + px * uh * 0.07f, g.y + py * uh * 0.07f), uh * 0.035f, StrokeCap.Round)
            val bw = uh * if (lk.hold == Hold.ESPADA_LONGA) 0.05f else 0.045f
            val blade = Path().apply {
                val a = at(0.1f); val b = at(0.92f); val tip = at(1f)
                moveTo(a.x - px * bw / 2, a.y - py * bw / 2); lineTo(b.x - px * bw / 2, b.y - py * bw / 2); lineTo(tip.x, tip.y)
                lineTo(b.x + px * bw / 2, b.y + py * bw / 2); lineTo(a.x + px * bw / 2, a.y + py * bw / 2); close()
            }
            drawPath(blade, Brush.linearGradient(listOf(wc.light(0.5f), wc, wc.dark(0.3f)), Offset(at(0.5f).x - px * bw, at(0.5f).y - py * bw), Offset(at(0.5f).x + px * bw, at(0.5f).y + py * bw)))
            drawLine(Color.White.copy(alpha = 0.6f * al), at(0.15f), at(0.9f), uh * 0.008f)
            drawCircle(tc, uh * 0.025f, at(-0.13f))
        }
        Hold.CLAVA, Hold.CLAVA_ESPINHOS -> {
            drawLine(Color(0xFF6D4C33).a(al), at(-0.1f), at(1f), uh * 0.06f, StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF8D6E63).a(al), Color(0xFF4E342E).a(al)), at(0.9f), uh * 0.12f), uh * 0.1f, at(0.88f))
            if (lk.hold == Hold.CLAVA_ESPINHOS) for (i in 0 until 6) {
                val a = i / 6f * 6.283f; val c = at(0.88f)
                drawLine(Color(0xFFBDBDBD).a(al), c, Offset(c.x + cos(a) * uh * 0.15f, c.y + sin(a) * uh * 0.15f), uh * 0.02f, StrokeCap.Round)
            }
        }
        Hold.MACHADO -> {
            drawLine(tc, at(-0.1f), at(1f), uh * 0.04f, StrokeCap.Round)
            val c = at(0.85f)
            val head = Path().apply {
                moveTo(c.x - dx * uh * 0.12f, c.y - dy * uh * 0.12f)
                quadraticTo(c.x + px * uh * 0.3f, c.y + py * uh * 0.3f, c.x + dx * uh * 0.14f, c.y + dy * uh * 0.14f)
                lineTo(c.x, c.y); close()
            }
            drawPath(head, Brush.linearGradient(listOf(wc.light(0.4f), wc.dark(0.3f)), c, Offset(c.x + px * uh * 0.3f, c.y + py * uh * 0.3f)))
        }
        Hold.LANCA -> {
            drawLine(tc, at(-0.25f), at(0.85f), uh * 0.035f, StrokeCap.Round)
            val t1 = at(0.82f); val tip = at(1.05f)
            val head = Path().apply {
                moveTo(t1.x - px * uh * 0.06f, t1.y - py * uh * 0.06f); lineTo(tip.x, tip.y); lineTo(t1.x + px * uh * 0.06f, t1.y + py * uh * 0.06f); close()
            }
            drawPath(head, wc)
            drawLine(Color(0xFFE53935).a(al), at(0.78f), Offset(at(0.78f).x - dx * uh * 0.1f + px * uh * 0.05f, at(0.78f).y - dy * uh * 0.1f + py * uh * 0.05f), uh * 0.03f)
        }
        Hold.MARTELO -> {
            drawLine(tc, at(-0.1f), at(0.95f), uh * 0.045f, StrokeCap.Round)
            val c = at(0.9f)
            val hw = uh * 0.13f; val hl = uh * 0.2f
            val head = Path().apply {
                moveTo(c.x - px * hl - dx * hw / 2, c.y - py * hl - dy * hw / 2); lineTo(c.x + px * hl - dx * hw / 2, c.y + py * hl - dy * hw / 2)
                lineTo(c.x + px * hl + dx * hw / 2, c.y + py * hl + dy * hw / 2); lineTo(c.x - px * hl + dx * hw / 2, c.y - py * hl + dy * hw / 2); close()
            }
            drawPath(head, Brush.linearGradient(listOf(wc.light(0.4f), wc, wc.dark(0.4f)), Offset(c.x - dx * hw, c.y - dy * hw), Offset(c.x + dx * hw, c.y + dy * hw)))
        }
        Hold.CAJADO -> {
            drawLine(Color(0xFF5D4037).a(al), at(-0.3f), at(0.9f), uh * 0.035f, StrokeCap.Round)
            val orb = at(0.95f)
            val pulse = 0.6f + 0.4f * sin(time * 5f)
            drawCircle(Color(0xFFB388FF).copy(alpha = 0.35f * pulse * al), uh * 0.13f, orb)
            drawCircle(Color(0xFFEDE7F6).a(al), uh * 0.05f, orb)
        }
        Hold.NADA -> {}
    }
    if (lk.effect == Effect.FOGO) {
        for (i in 0..2) {
            val f = 0.4f + i * 0.25f
            val o = at(f)
            val fl = (time * 9f + i * 2f) % 1f
            drawCircle(Color(0xFFFFAB40).copy(alpha = (1f - fl) * 0.8f * al), uh * 0.035f * (1f - fl * 0.5f), Offset(o.x, o.y - fl * uh * 0.15f))
        }
    }
}

// ---------------- aparência de cada um ----------------

fun heroLook(lo: Loadout): Look {
    val armor = lo.armor
    val body = when (armor.id) {
        "tunica" -> Color(lo.armorColor)
        "couro" -> lerp(Color(armor.color), Color(lo.armorColor), 0.25f)
        "dragao" -> lerp(Color(armor.color), Color(lo.armorColor), 0.2f)
        else -> lerp(Color(armor.color), Color(lo.armorColor), 0.18f)
    }
    val trim = when (armor.id) {
        "tunica", "couro" -> Color.Transparent
        "real", "dragao" -> Color(armor.trim)
        else -> Color(lo.armorColor)
    }
    val hold = when (lo.weapon.weapon) {
        WeaponShape.ESPADA -> Hold.ESPADA; WeaponShape.ESPADA_LONGA -> Hold.ESPADA_LONGA; WeaponShape.MACHADO -> Hold.MACHADO
        WeaponShape.LANCA -> Hold.LANCA; WeaponShape.MARTELO -> Hold.MARTELO
    }
    return Look(
        h = 1.0f, skin = Color(0xFFFFCC99), body = body,
        legs = if (armor.id == "tunica" || armor.id == "couro") Color(0xFF8D6E63) else body.dark(0.1f),
        trim = trim, hold = hold, weaponColor = Color(lo.weapon.color), weaponTrim = Color(lo.weapon.trim), effect = lo.weapon.effect,
        helm = lo.helm.helm, helmColor = Color(lo.helm.color), helmTrim = Color(lo.helm.trim),
        cape = if (lo.cape.id == "sem_capa") null else Color(lo.capeColor), capeLong = lo.cape.id != "capa",
        capeTrim = if (lo.cape.id == "capa_real") Color(0xFFFFC107) else null,
        armorPlates = armor.id in setOf("placas", "real", "dragao"), chain = armor.id == "malha",
        eyes = Color(0xFF263238),
        boots = if (armor.id == "tunica" || armor.id == "couro") Color(0xFF4E342E) else body.dark(0.45f),
        hair = Color(0xFF5D4037),
    )
}

private val lookCache = java.util.EnumMap<EnemyKind, Look>(EnemyKind::class.java)

fun enemyLook(k: EnemyKind): Look = lookCache.getOrPut(k) { buildEnemyLook(k) }

private fun buildEnemyLook(k: EnemyKind): Look = when (k) {
    EnemyKind.GOBLIN -> Look(0.7f, Color(0xFF8BC34A), Color(0xFF6D5843), Color(0xFF4E3B2B), hold = Hold.ADAGA, ears = true, eyes = Color(0xFFFFEB3B), headK = 1.4f, boots = Color(0xFF4E3B2B))
    EnemyKind.ORC -> Look(0.95f, Color(0xFF5B8A3C), Color(0xFF5D4037), Color(0xFF3E2723), trim = Color(0xFF9E9E9E), hold = Hold.MACHADO, weaponColor = Color(0xFF9E9E9E), tusks = true, ears = true, wide = 1.15f, eyes = Color(0xFFD32F2F), headK = 1.1f)
    EnemyKind.ESQUELETO -> Look(0.88f, Color(0xFFEDE7D9), Color(0xFFE0D8C6), Color(0xFFD7CDB8), hold = Hold.ESPADA, weaponColor = Color(0xFF8D8D7A), skeleton = true, wide = 0.75f, eyes = Color(0xFF1B1B1B))
    EnemyKind.XAMA -> Look(0.9f, Color(0xFF7CB342), Color(0xFF6A1B9A), Color(0xFF4A148C), trim = Color(0xFFFFC107), hold = Hold.CAJADO, hood = true, ears = true, eyes = Color(0xFFE040FB), headK = 1.15f)
    EnemyKind.OGRO -> Look(1.2f, Color(0xFFC49A6C), Color(0xFF795548), Color(0xFF5D4037), hold = Hold.CLAVA, tusks = true, wide = 1.5f, headK = 0.9f)
    EnemyKind.OGRO_CHEFE -> Look(1.25f, Color(0xFFB07A4F), Color(0xFF6D4C41), Color(0xFF4E342E), trim = Color(0xFF9E9E9E), hold = Hold.CLAVA_ESPINHOS, helm = HelmShape.CHIFRES, helmColor = Color(0xFF757575), helmTrim = Color(0xFFEEEEEE), tusks = true, wide = 1.6f)
    EnemyKind.REI_TROLL -> Look(1.5f, Color(0xFF4F8A8B), Color(0xFF37474F), Color(0xFF263238), trim = Color(0xFFFFC107), hold = Hold.CLAVA_ESPINHOS, crown = true, tusks = true, ears = true, wide = 1.6f, cape = Color(0xFF6A1B9A), capeLong = true, eyes = Color(0xFFFFEB3B), headK = 1.05f)
    EnemyKind.CAVALEIRO_SOMBRIO -> Look(1.35f, Color(0xFF263238), Color(0xFF37474F), Color(0xFF212121), trim = Color(0xFFB71C1C), hold = Hold.ESPADA_LONGA, weaponColor = Color(0xFF90A4AE), effect = Effect.GELO, helm = HelmShape.CHIFRES, helmColor = Color(0xFF263238), helmTrim = Color(0xFF424242), glowEyes = true, armorPlates = true, cape = Color(0xFF7F0000), capeLong = true, wide = 1.2f)
    EnemyKind.LORDE_DEMONIO -> Look(1.65f, Color(0xFFC62828), Color(0xFF4A0E0E), Color(0xFF2B0808), trim = Color(0xFFFF6F00), hold = Hold.ESPADA_LONGA, weaponColor = Color(0xFFFF7043), weaponTrim = Color(0xFF212121), effect = Effect.FOGO, horns = true, glowEyes = true, wide = 1.4f, wings = Color(0xFF5D1010))
    else -> Look(0.6f, Color(k.color), Color(k.color), Color(k.color))
}

fun DrawScope.drawEnemy(v: View, e: Enemy, now: Float) {
    val p = Pose(
        walk = e.walk, moving = !e.blocked, faceLeft = e.faceLeft,
        swing = if (e.atkAnim > 0f) 1 else 0, prog = 1f - e.atkAnim,
        hurt = e.hitT > 0f, time = now + e.id * 0.37f, frozen = e.slowF < 1f,
    )
    drawEnemyBody(v, e.kind, e.x + e.kbx, e.y + e.kby, p, e.id)
    if (e.burnT > 0f) {
        val u = v.d(1f, e.y)
        for (i in 0..2) {
            val f = ((now * 2.5f + i * 0.33f + e.id * 0.1f) % 1f)
            drawCircle(Color(0xFFFF9800).copy(alpha = (1f - f) * 0.7f), u * 0.06f * (1f - f), Offset(v.x(e.x + (i - 1) * 0.08f, e.y), v.y(e.y, 0.2f + f * 0.6f)))
        }
    }
    // barra de vida
    val r = e.kind.radius
    val k = (e.hp / e.maxHp).coerceIn(0f, 1f)
    if (k < 1f || e.kind.boss) {
        val top = when (e.kind.shape) {
            Body.HUMANOID -> enemyLook(e.kind).h * UNIT_SCALE * 1.05f
            Body.WOLF -> 0.8f; Body.BAT -> 1.15f; Body.GOLEM -> 1.8f; Body.DRAGON -> 2.1f
        }
        val bw = maxOf(0.5f, r * 2.2f)
        val o = v.o(e.x - bw / 2f, e.y, top)
        val w = v.d(bw, e.y); val hh = v.d(0.07f, e.y)
        drawRect(Color(0xCC1A0505), Offset(o.x - 1f, o.y - 1f), Size(w + 2f, hh + 2f))
        drawRect(if (k > 0.5f) Color(0xFF66BB6A) else if (k > 0.25f) Color(0xFFFFCA28) else Color(0xFFEF5350), o, Size(w * k, hh))
    }
}

fun DrawScope.drawEnemyBody(v: View, kind: EnemyKind, x: Float, y: Float, p: Pose, id: Int) {
    when (kind.shape) {
        Body.HUMANOID -> drawHumanoid(v, x, y, 0f, enemyLook(kind), p)
        Body.WOLF -> drawWolf(v, x, y, kind, p)
        Body.BAT -> drawBat(v, x, y, kind, p, id)
        Body.GOLEM -> drawGolem(v, x, y, kind, p)
        Body.DRAGON -> drawDragon(v, x, y, kind, p)
    }
}

private fun DrawScope.drawWolf(v: View, x: Float, y: Float, k: EnemyKind, p: Pose) {
    val u = v.d(1f, y) * 1.25f; val dir = if (p.faceLeft) -1f else 1f
    val al = p.alpha; val w = u * 0.04f
    val base = (if (p.hurt) Color.White else if (p.frozen) lerp(Color(k.color), Color(0xFF81D4FA), 0.35f) else Color(k.color).light(0.05f)).a(al)
    fun pt(dx: Float, dz: Float) = Offset(v.x(x, y) + dx * dir * u, v.y(y) - dz * u)
    val run = sin(p.walk * 9f)
    drawOval(Color.Black.copy(alpha = 0.28f * al), Offset(v.x(x, y) - u * 0.32f, v.y(y) - u * 0.05f), Size(u * 0.64f, u * 0.14f))
    // pernas de trás (mais escuras) e da frente
    for (s in listOf(-1f, 1f)) for ((i, off) in listOf(-0.18f, 0.17f).withIndex()) {
        val a = run * s * 0.6f * if (i == 0) 1f else -1f
        val c = if (s < 0) shadeOf(base) else base
        inkLine(c, pt(off, 0.2f), pt(off + sin(a) * 0.1f, 0.03f), u * 0.065f, w, al)
        inkCircle(c.dark(0.1f), u * 0.04f, pt(off + sin(a) * 0.1f + 0.015f, 0.025f), w * 0.8f, al)
    }
    // rabo peludo
    val tl = Path().apply {
        val a = pt(-0.24f, 0.3f); moveTo(a.x, a.y)
        val c1 = pt(-0.42f, 0.42f + run * 0.04f); val e = pt(-0.5f, 0.28f + run * 0.05f)
        quadraticTo(c1.x, c1.y, e.x, e.y)
        val c2 = pt(-0.38f, 0.26f); val b = pt(-0.24f, 0.22f); quadraticTo(c2.x, c2.y, b.x, b.y); close()
    }
    ink(tl, base, w, al)
    // corpo
    val c = pt(0f, 0.27f + abs(run) * 0.02f)
    inkOval(vert(base, c.y - u * 0.12f, c.y + u * 0.12f), Offset(c.x - u * 0.28f, c.y - u * 0.12f), Size(u * 0.56f, u * 0.24f), w, al)
    drawOval(Color.White.copy(alpha = 0.3f * al), Offset(c.x - u * 0.16f, c.y - u * 0.09f), Size(u * 0.24f, u * 0.05f))
    // juba
    val mane = pt(0.17f, 0.32f)
    inkCircle(base.light(0.12f), u * 0.12f, mane, w, al)
    // cabeça + focinho
    val hd = pt(0.29f, 0.38f)
    val ear = Path().apply { val a = pt(0.22f, 0.44f); moveTo(a.x, a.y); val b = pt(0.24f, 0.6f); lineTo(b.x, b.y); val e = pt(0.32f, 0.46f); lineTo(e.x, e.y); close() }
    ink(ear, base.dark(0.15f), w, al)
    inkCircle(base, u * 0.11f, hd, w, al)
    inkOval(base.light(0.2f), Offset(hd.x + dir * u * 0.06f - u * 0.08f, hd.y - u * 0.01f), Size(u * 0.16f, u * 0.08f), w * 0.8f, al)
    drawCircle(INK.copy(alpha = al), u * 0.025f, Offset(hd.x + dir * u * 0.13f, hd.y + u * 0.01f))
    // olho bravo
    val eye = Offset(hd.x + dir * u * 0.03f, hd.y - u * 0.035f)
    drawCircle(Color(0xFFFFEB3B).a(al), u * 0.03f, eye)
    drawCircle(INK.copy(alpha = al), u * 0.015f, Offset(eye.x + dir * u * 0.008f, eye.y))
    drawLine(INK.copy(alpha = al), Offset(eye.x - dir * u * 0.04f, eye.y - u * 0.05f), Offset(eye.x + dir * u * 0.035f, eye.y - u * 0.025f), w, StrokeCap.Round)
}

private fun DrawScope.drawBat(v: View, x: Float, y: Float, k: EnemyKind, p: Pose, id: Int) {
    val u = v.d(1f, y) * 1.3f; val al = p.alpha; val w = u * 0.04f
    val z = 0.6f + sin(p.time * 3f + id) * 0.07f
    val c = v.o(x, y, z * 1.3f)
    val base = (if (p.hurt) Color.White else Color(k.color).light(0.1f)).a(al)
    drawOval(Color.Black.copy(alpha = 0.2f * al), Offset(v.x(x, y) - u * 0.18f, v.y(y) - u * 0.04f), Size(u * 0.36f, u * 0.09f))
    val flap = sin(p.time * 18f + id) * 0.12f
    for (s in listOf(-1f, 1f)) {
        val wg = Path().apply {
            moveTo(c.x + s * u * 0.05f, c.y - u * 0.03f)
            lineTo(c.x + s * u * 0.25f, c.y - u * (0.14f + flap))
            lineTo(c.x + s * u * 0.44f, c.y - u * (0.03f + flap * 1.3f))
            quadraticTo(c.x + s * u * 0.38f, c.y + u * 0.02f, c.x + s * u * 0.33f, c.y + u * 0.07f)
            quadraticTo(c.x + s * u * 0.27f, c.y + u * 0.01f, c.x + s * u * 0.21f, c.y + u * 0.05f)
            quadraticTo(c.x + s * u * 0.16f, c.y + u * 0.02f, c.x + s * u * 0.08f, c.y + u * 0.07f); close()
        }
        ink(wg, shadeOf(base), w, al)
        drawLine(base.light(0.15f), Offset(c.x + s * u * 0.08f, c.y - u * 0.02f), Offset(c.x + s * u * 0.25f, c.y - u * (0.12f + flap)), w * 0.6f, StrokeCap.Round)
    }
    // orelhas
    for (s in listOf(-1f, 1f)) {
        val e = Path().apply { moveTo(c.x + s * u * 0.03f, c.y - u * 0.08f); lineTo(c.x + s * u * 0.08f, c.y - u * 0.2f); lineTo(c.x + s * u * 0.1f, c.y - u * 0.06f); close() }
        ink(e, base, w, al)
    }
    inkCircle(vert(base, c.y - u * 0.1f, c.y + u * 0.1f), u * 0.1f, c, w, al)
    drawCircle(Color.White.copy(alpha = 0.35f * al), u * 0.03f, Offset(c.x - u * 0.04f, c.y - u * 0.05f))
    for (s in listOf(-1f, 1f)) {
        drawCircle(Color.White.a(al), u * 0.03f, Offset(c.x + s * u * 0.04f, c.y - u * 0.015f))
        drawCircle(Color(0xFFFF1744).a(al), u * 0.018f, Offset(c.x + s * u * 0.04f, c.y - u * 0.01f))
    }
    // presinhas
    for (s in listOf(-1f, 1f)) {
        val f = Path().apply { moveTo(c.x + s * u * 0.025f - u * 0.01f, c.y + u * 0.04f); lineTo(c.x + s * u * 0.025f, c.y + u * 0.08f); lineTo(c.x + s * u * 0.025f + u * 0.01f, c.y + u * 0.04f); close() }
        drawPath(f, Color.White.a(al))
    }
}

private fun DrawScope.drawGolem(v: View, x: Float, y: Float, k: EnemyKind, p: Pose) {
    val u = v.d(1f, y) * 1.15f; val al = p.alpha; val dir = if (p.faceLeft) -1f else 1f; val w = u * 0.045f
    val st = (if (p.hurt) Color.White else Color(k.color).light(0.08f)).a(al)
    fun pt(dx: Float, dz: Float) = Offset(v.x(x, y) + dx * dir * u, v.y(y) - dz * u)
    val stepA = if (p.moving) sin(p.walk * 5f) else 0f
    drawOval(Color.Black.copy(alpha = 0.32f * al), Offset(v.x(x, y) - u * 0.62f, v.y(y) - u * 0.12f), Size(u * 1.24f, u * 0.3f))
    val moss = Color(0xFF7CB342).a(al)
    fun block(cx: Float, cz: Float, bw: Float, bh: Float, c: Color, mossy: Boolean = false) {
        val o = pt(cx, cz)
        val tl = Offset(o.x - u * bw / 2, o.y - u * bh / 2)
        inkRound(Brush.linearGradient(listOf(c.light(0.25f), c, shadeOf(c)), tl, Offset(tl.x + u * bw, tl.y + u * bh)), tl, Size(u * bw, u * bh), u * 0.08f, w, al)
        drawRoundRect(Color.White.copy(alpha = 0.25f * al), Offset(tl.x + u * bw * 0.15f, tl.y + u * 0.03f), Size(u * bw * 0.5f, u * 0.05f), CornerRadius(u * 0.025f))
        if (mossy) drawRoundRect(moss, tl, Size(u * bw, u * 0.07f), CornerRadius(u * 0.04f))
    }
    block(-0.18f + stepA * 0.06f, 0.18f, 0.26f, 0.36f, shadeOf(st))
    block(-0.5f, 0.68f, 0.28f, 0.62f, shadeOf(st))
    block(0.18f - stepA * 0.06f, 0.18f, 0.26f, 0.36f, st)
    block(0f, 0.72f, 0.92f, 0.72f, st, mossy = true)
    val armA = if (p.swing > 0) (1f - p.prog) * 0.5f else 0f
    block(0.52f, 0.68f + armA, 0.3f, 0.62f, st, mossy = true)
    inkCircle(st.dark(0.1f), u * 0.13f, pt(0.52f, 0.34f + armA), w, al)
    block(0.06f, 1.24f, 0.46f, 0.38f, st.light(0.05f))
    // rachaduras de lava e olhos brilhando
    val g = Color(0xFFFF9100).copy(alpha = (0.7f + 0.3f * sin(p.time * 3f)) * al)
    drawLine(g, pt(-0.22f, 0.92f), pt(0.04f, 0.72f), u * 0.035f, StrokeCap.Round); drawLine(g, pt(0.04f, 0.72f), pt(-0.06f, 0.5f), u * 0.035f, StrokeCap.Round)
    drawLine(Color(0xFFFFE082).a(al), pt(-0.22f, 0.92f), pt(0.04f, 0.72f), u * 0.012f, StrokeCap.Round)
    for (s in listOf(0.0f, 0.18f)) {
        drawCircle(g.copy(alpha = 0.4f * al), u * 0.07f, pt(s, 1.27f))
        drawCircle(Color(0xFFFFE082).a(al), u * 0.035f, pt(s, 1.27f))
    }
}

private fun DrawScope.drawDragon(v: View, x: Float, y: Float, k: EnemyKind, p: Pose) {
    val u = v.d(1f, y) * 1.15f; val al = p.alpha; val dir = if (p.faceLeft) -1f else 1f; val w = u * 0.04f
    val z = 0.9f + sin(p.time * 2f) * 0.1f
    fun pt(dx: Float, dz: Float) = Offset(v.x(x, y) + dx * dir * u, v.y(y) - (z + dz) * u)
    val body = (if (p.hurt) Color.White else Color(k.color).light(0.08f)).a(al)
    val belly = Color(0xFFFFD27F).a(al)
    drawOval(Color.Black.copy(alpha = 0.24f * al), Offset(v.x(x, y) - u * 0.7f, v.y(y) - u * 0.14f), Size(u * 1.4f, u * 0.3f))
    val flap = sin(p.time * 6f) * 0.35f
    fun wing(side: Float, c: Color) {
        val wg = Path().apply {
            val r = pt(-0.05f, 0.15f); moveTo(r.x, r.y)
            val t1 = pt(-0.3f, 0.9f + flap * side); lineTo(t1.x, t1.y)
            val t2 = pt(-0.95f, 0.62f + flap * side * 0.8f); lineTo(t2.x, t2.y)
            val m1 = pt(-0.78f, 0.38f); val t3 = pt(-0.72f, 0.2f); quadraticTo(m1.x, m1.y, t3.x, t3.y)
            val m2 = pt(-0.58f, 0.3f); val t4 = pt(-0.42f, 0.1f); quadraticTo(m2.x, m2.y, t4.x, t4.y); close()
        }
        ink(wg, c, w, al)
        val r = pt(-0.05f, 0.15f)
        for (tp in listOf(pt(-0.95f, 0.62f + flap * side * 0.8f), pt(-0.72f, 0.2f))) drawLine(shadeOf(c), r, tp, w * 0.7f, StrokeCap.Round)
        drawLine(c.light(0.3f), r, pt(-0.3f, 0.9f + flap * side), w * 0.9f, StrokeCap.Round)
    }
    wing(1f, shadeOf(body))
    // cauda com ponta
    val tail = Path().apply {
        val a = pt(-0.35f, 0.06f); moveTo(a.x, a.y)
        val c1 = pt(-0.8f, -0.1f + sin(p.time * 3f) * 0.1f); val e = pt(-1.1f, 0.1f)
        quadraticTo(c1.x, c1.y, e.x, e.y)
        val b = pt(-0.35f, -0.1f); lineTo(b.x, b.y); close()
    }
    ink(tail, body.dark(0.1f), w, al)
    val tipC = pt(-1.1f, 0.1f)
    val spade = Path().apply { moveTo(tipC.x, tipC.y - u * 0.07f); lineTo(tipC.x - dir * u * 0.14f, tipC.y); lineTo(tipC.x, tipC.y + u * 0.07f); close() }
    ink(spade, belly, w, al)
    // corpo e barriga
    val c = pt(0f, 0f)
    inkOval(vert(body, c.y - u * 0.2f, c.y + u * 0.2f), Offset(c.x - u * 0.46f, c.y - u * 0.21f), Size(u * 0.92f, u * 0.42f), w, al)
    drawOval(belly, Offset(c.x - u * 0.3f, c.y + u * 0.02f), Size(u * 0.6f, u * 0.15f))
    for (i in 0..3) drawLine(belly.dark(0.2f), Offset(c.x - u * 0.2f + i * u * 0.13f, c.y + u * 0.04f), Offset(c.x - u * 0.2f + i * u * 0.13f, c.y + u * 0.15f), w * 0.5f)
    // espinhos nas costas
    for (i in 0..3) {
        val b = pt(-0.28f + i * 0.17f, 0.18f)
        val sp = Path().apply { moveTo(b.x - u * 0.05f, b.y + u * 0.02f); lineTo(b.x - dir * u * 0.02f, b.y - u * 0.1f); lineTo(b.x + u * 0.05f, b.y + u * 0.02f); close() }
        ink(sp, belly, w * 0.8f, al)
    }
    drawOval(Color.White.copy(alpha = 0.3f * al), Offset(c.x - u * 0.25f, c.y - u * 0.16f), Size(u * 0.35f, u * 0.06f))
    // pescoço e cabeça
    inkLine(body, pt(0.3f, 0.05f), pt(0.55f, 0.35f), u * 0.17f, w, al)
    val hd = pt(0.65f, 0.42f)
    for (s in listOf(-0.05f, 0.05f)) {
        val hn = Path().apply { val a = pt(0.58f + s, 0.5f); moveTo(a.x, a.y); val b = pt(0.44f + s, 0.78f); lineTo(b.x, b.y); val cc = pt(0.66f + s, 0.54f); lineTo(cc.x, cc.y); close() }
        ink(hn, Color(0xFFFFF1D6).a(al), w * 0.8f, al)
    }
    inkOval(vert(body, hd.y - u * 0.11f, hd.y + u * 0.11f), Offset(hd.x - u * 0.17f, hd.y - u * 0.11f), Size(u * 0.34f, u * 0.22f), w, al)
    inkOval(body.light(0.12f), Offset(hd.x + dir * u * 0.12f - u * 0.11f, hd.y - u * 0.04f), Size(u * 0.22f, u * 0.13f), w * 0.8f, al)
    drawCircle(INK.copy(alpha = al), u * 0.018f, Offset(hd.x + dir * u * 0.2f, hd.y - u * 0.01f))
    val eye = Offset(hd.x + dir * u * 0.03f, hd.y - u * 0.04f)
    drawCircle(Color.White.a(al), u * 0.045f, eye)
    drawCircle(Color(0xFFFFB300).a(al), u * 0.032f, Offset(eye.x + dir * u * 0.01f, eye.y))
    drawLine(INK.copy(alpha = al), Offset(eye.x + dir * u * 0.01f, eye.y - u * 0.025f), Offset(eye.x + dir * u * 0.01f, eye.y + u * 0.025f), u * 0.012f)
    drawLine(INK.copy(alpha = al), Offset(eye.x - dir * u * 0.05f, eye.y - u * 0.07f), Offset(eye.x + dir * u * 0.05f, eye.y - u * 0.035f), w * 1.1f, StrokeCap.Round)
    wing(-1f, body.dark(0.05f))
    // brasa na boca
    val fire = Offset(hd.x + dir * u * 0.24f, hd.y + u * 0.03f)
    drawCircle(Color(0xFFFF6D00).copy(alpha = (0.45f + 0.3f * sin(p.time * 10f)) * al), u * 0.08f, fire)
    drawCircle(Color(0xFFFFE082).copy(alpha = 0.8f * al), u * 0.035f, fire)
}

fun DrawScope.drawHero(v: View, h: Hero, now: Float, look: Look) {
    if (h.dead) {
        val u = v.d(1f, h.y)
        val o = v.o(h.x, h.y)
        drawRoundRect(Color(0xFF9E9E9E), Offset(o.x - u * 0.12f, o.y - u * 0.36f), Size(u * 0.24f, u * 0.36f), androidx.compose.ui.geometry.CornerRadius(u * 0.1f))
        drawLine(Color(0xFF616161), Offset(o.x, o.y - u * 0.3f), Offset(o.x, o.y - u * 0.12f), u * 0.03f)
        drawLine(Color(0xFF616161), Offset(o.x - u * 0.07f, o.y - u * 0.24f), Offset(o.x + u * 0.07f, o.y - u * 0.24f), u * 0.03f)
        return
    }
    // destino do toque (some quando chega)
    if (h.hasTarget) {
        val tu = v.d(1f, h.ty)
        val to = v.o(h.tx, h.ty)
        val pulse = 0.5f + 0.5f * sin(now * 8f)
        drawOval(Color.White.copy(alpha = 0.25f + 0.2f * pulse), Offset(to.x - tu * 0.2f, to.y - tu * 0.07f), Size(tu * 0.4f, tu * 0.14f), style = Stroke(tu * 0.02f))
    }
    // anel de seleção sob o herói
    val u = v.d(1f, h.y)
    val o = v.o(h.x, h.y)
    drawOval(Color(0xFF64B5F6).copy(alpha = 0.5f), Offset(o.x - u * 0.34f, o.y - u * 0.1f), Size(u * 0.68f, u * 0.2f), style = Stroke(u * 0.025f))
    // giro: o corpo vira duas voltas (vira de lado a cada meia volta)
    val turn = (1f - h.spin) * 4f * PI.toFloat()
    val spinning = h.spin > 0f
    val pose = Pose(
        walk = h.walk, moving = h.speedNow > 0.2f, faceLeft = if (spinning) (cos(turn) < 0f) != h.faceLeft else h.faceLeft,
        hurt = h.hurtT > 0f, time = now, spin = h.spin,
    )
    // rastro circular da arma em volta do herói
    if (spinning) {
        val r = 1.4f + h.loadout.weapon.reach
        val rx = v.d(r, h.y); val ry = rx * 0.42f
        val c = v.o(h.x, h.y, 0.45f)
        val trail = when (h.loadout.weapon.effect) { Effect.FOGO -> Color(0xFFFF7043); Effect.GELO -> Color(0xFF81D4FA); Effect.RAIO -> Color(0xFFFFF176); else -> Color.White }
        val a = (1f - h.spin)
        val fade = if (h.spin > 0.8f) (1f - h.spin) / 0.2f else 1f
        val start = (a * 720f) % 360f
        for (i in 0..5) {
            val k = i / 6f
            drawArc(trail.copy(alpha = 0.45f * fade * (1f - k)), start - i * 28f, 30f, false, Offset(c.x - rx, c.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(u * 0.12f * (1f - k * 0.6f), cap = StrokeCap.Round))
        }
        drawOval(trail.copy(alpha = 0.12f * fade), Offset(c.x - rx, c.y - ry), Size(rx * 2f, ry * 2f))
    }
    drawHumanoid(v, h.x, h.y, 0f, look, pose)
    // vida
    val k = (h.hp / h.maxHp).coerceIn(0f, 1f)
    val bo = v.o(h.x - 0.32f, h.y, look.h * UNIT_SCALE * 1.08f)
    val w = v.d(0.64f, h.y); val hh = v.d(0.08f, h.y)
    drawRect(Color(0xCC0D1F3A), Offset(bo.x - 1f, bo.y - 1f), Size(w + 2f, hh + 2f))
    drawRect(Color(0xFF42A5F5), bo, Size(w * k, hh))
}

/** Desenha um boneco caído (morte): tomba para trás e some. */
fun DrawScope.drawCorpse(v: View, c: Corpse, now: Float) {
    val t = (c.t / 1.2f).coerceIn(0f, 1f)
    val fall = (c.t / 0.35f).coerceIn(0f, 1f)
    val pivot = v.o(c.x, c.y)
    val deg = (if (c.faceLeft) 1f else -1f) * 80f * fall
    val alpha = if (t < 0.55f) 1f else 1f - (t - 0.55f) / 0.45f
    rotateAround(deg, pivot) {
        drawEnemyBody(v, c.kind, c.x, c.y, Pose(faceLeft = c.faceLeft, time = now, alpha = alpha, hurt = c.t < 0.1f), c.id)
    }
}

private inline fun DrawScope.rotateAround(deg: Float, pivot: Offset, block: DrawScope.() -> Unit) {
    drawContext.transform.rotate(deg, pivot)
    block()
    drawContext.transform.rotate(-deg, pivot)
}

@Suppress("unused")
private val TAU = (2 * PI).toFloat()
