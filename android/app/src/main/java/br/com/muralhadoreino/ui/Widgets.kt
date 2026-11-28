package br.com.muralhadoreino.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Paleta: azul-real profundo com dourado, cores saturadas e contraste alto (estilo de jogo de estratégia mobile). */
object Pal {
    val bg = Color(0xFF1A2347)
    val card = Color(0xFF26346B)
    val cardHi = Color(0xFF3A63C9)
    val gold = Color(0xFFFFC233)
    val goldDark = Color(0xFFB3790A)
    val text = Color(0xFFFFFFFF)
    val dim = Color(0xFFB9C6F0)
    val red = Color(0xFFFF5A4E)
    val blue = Color(0xFF4FA8FF)
    val green = Color(0xFF52C94A)
    val panel = Color(0xEE141C3C)
    val ink = Color(0xFF120C24)
}

/** Texto grosso com contorno escuro (fica legível em cima de qualquer fundo). */
@Composable
fun OutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    size: TextUnit = 18.sp,
    outline: Color = Pal.ink,
    weight: FontWeight = FontWeight.Black,
    align: TextAlign? = null,
) {
    val w = with(androidx.compose.ui.platform.LocalDensity.current) { (size.toPx() * 0.16f).coerceAtLeast(2f) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, color = outline, fontSize = size, fontWeight = weight, textAlign = align,
            style = TextStyle(drawStyle = Stroke(width = w, join = StrokeJoin.Round)))
        Text(text, color = color, fontSize = size, fontWeight = weight, textAlign = align)
    }
}

/** Desenha o "botão brilhante": sombra, borda inferior escura (volume), degradê, reflexo e contorno. */
fun Modifier.glossy(color: Color, radius: Dp = 14.dp, lip: Dp = 5.dp, pressed: Boolean = false): Modifier = drawBehind {
    val r = radius.toPx(); val l = if (pressed) lip.toPx() * 0.35f else lip.toPx()
    val down = if (pressed) lip.toPx() * 0.65f else 0f
    val cr = CornerRadius(r)
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(0f, 3.dp.toPx()), size = size, cornerRadius = cr)
    drawRoundRect(color.dark(0.45f), size = size, cornerRadius = cr)
    val face = Size(size.width, size.height - l - down)
    val top = Offset(0f, down)
    drawRoundRect(Brush.verticalGradient(listOf(color.light(0.3f), color, color.dark(0.12f)), top.y, top.y + face.height), topLeft = top, size = face, cornerRadius = cr)
    drawRoundRect(Color.White.copy(alpha = 0.3f), topLeft = Offset(r * 0.45f, top.y + 2.5.dp.toPx()), size = Size(size.width - r * 0.9f, face.height * 0.38f), cornerRadius = CornerRadius(r * 0.7f))
    drawRoundRect(Pal.ink, size = size, cornerRadius = cr, style = Stroke(2.5.dp.toPx()))
}

/** Painel/cartão com moldura escura e brilho no topo. */
fun Modifier.panelBox(color: Color = Pal.card, radius: Dp = 16.dp): Modifier = drawBehind {
    val cr = CornerRadius(radius.toPx())
    drawRoundRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = cr)
    drawRoundRect(Brush.verticalGradient(listOf(color.light(0.12f), color, color.dark(0.15f))), size = size, cornerRadius = cr)
    drawRoundRect(Color.White.copy(alpha = 0.12f), topLeft = Offset(6.dp.toPx(), 4.dp.toPx()), size = Size(size.width - 12.dp.toPx(), 10.dp.toPx()), cornerRadius = CornerRadius(radius.toPx() * 0.5f))
    drawRoundRect(Pal.ink, size = size, cornerRadius = cr, style = Stroke(2.5.dp.toPx()))
}

@Composable
fun GameButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Pal.gold,
    @Suppress("UNUSED_PARAMETER") textColor: Color = Color.White,
    size: TextUnit = 18.sp,
    padding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    // botões "secundários" viram azuis brilhantes
    val c = if (color == Pal.cardHi || color == Pal.card) Pal.cardHi else color
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .graphicsLayer { val k = if (pressed) 0.96f else 1f; scaleX = k; scaleY = k }
            .glossy(c, pressed = pressed)
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick)
            .padding(padding)
            .padding(bottom = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        OutlinedText(text, size = size)
    }
}
