package com.seupacote.dynamicisland.ui.island

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.seupacote.dynamicisland.data.Costume

/*
 * Fantasias da ilha, desenhadas com formas (nada de imagens: leve e nítido em qualquer tela).
 * Os chapéus são desenhados sobre a caixa dos olhos e podem passar um pouco para fora da ilha.
 */

/** Chapéu / orelhas / barba sobre os olhos. O tamanho do modificador é o mesmo da caixa dos olhos. */
@Composable
fun CostumeOverlay(costume: Costume, modifier: Modifier = Modifier) {
    if (!costume.wear) return
    Canvas(modifier) {
        when (costume) {
            Costume.PAJAMA -> drawNightcap()
            Costume.EASTER -> drawBunnyEars()
            Costume.SAO_JOAO -> drawStrawHat()
            Costume.SANTA -> drawSantaHat(red = Color(0xFFD32F2F), tipRight = true)
            Costume.GREEN_HAT -> drawSantaHat(red = Color(0xFF2E7D32), tipRight = false)
            Costume.NEW_YEAR -> drawBowTie()
            else -> Unit
        }
    }
}

/** Enfeite de canto (abóbora, máscara). Ocupa um quadrado. */
@Composable
fun CornerDecoration(costume: Costume, modifier: Modifier = Modifier) {
    if (!costume.corner) return
    Canvas(modifier) {
        when (costume) {
            Costume.HALLOWEEN -> drawPumpkin()
            Costume.CARNIVAL -> drawCarnivalMask()
            else -> Unit
        }
    }
}

// ------------------------------------------------------------------
// Chapéus (coordenadas em frações da caixa dos olhos: w x h)
// ------------------------------------------------------------------

private fun DrawScope.fluff(y: Float, x0: Float, x1: Float, r: Float, color: Color) {
    var x = x0
    while (x <= x1) {
        drawCircle(color, radius = r, center = Offset(x, y))
        x += r * 1.2f
    }
}

/** Gorro de Natal (vermelho com barra branca) ou gorro verde, com a ponta caída. */
private fun DrawScope.drawSantaHat(red: Color, tipRight: Boolean) {
    val w = size.width
    val h = size.height
    val dir = if (tipRight) 1f else -1f
    val baseL = w * 0.14f
    val baseR = w * 0.86f
    val baseY = h * 0.14f
    val tip = Offset(w * 0.5f + dir * w * 0.5f, h * 0.18f)
    val cone = Path().apply {
        moveTo(baseL, baseY)
        cubicTo(w * 0.3f, -h * 0.42f, w * 0.5f + dir * w * 0.2f, -h * 0.5f, tip.x, tip.y - h * 0.05f)
        cubicTo(w * 0.5f + dir * w * 0.25f, -h * 0.2f, w * 0.68f, -h * 0.1f, baseR, baseY)
        close()
    }
    drawPath(cone, red)
    drawPath(cone, Color.Black.copy(alpha = 0.18f), style = Stroke(width = h * 0.03f))
    // pompom
    drawCircle(Color.White, radius = h * 0.12f, center = tip)
    // barra felpuda
    drawRoundRect(
        Color.White, topLeft = Offset(w * 0.1f, h * 0.06f), size = Size(w * 0.8f, h * 0.18f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.09f)
    )
    fluff(h * 0.08f, w * 0.12f, w * 0.88f, h * 0.06f, Color.White)
}

/** Gravatinha borboleta branca (Ano Novo), embaixo dos olhos. */
private fun DrawScope.drawBowTie() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.98f)
    val bw = w * 0.17f
    val bh = h * 0.2f
    val white = Color(0xFFFAFAFA)
    val shade = Color(0xFFCFD8DC)
    val left = Path().apply {
        moveTo(c.x, c.y)
        lineTo(c.x - bw, c.y - bh)
        quadraticTo(c.x - bw * 1.15f, c.y, c.x - bw, c.y + bh)
        close()
    }
    val right = Path().apply {
        moveTo(c.x, c.y)
        lineTo(c.x + bw, c.y - bh)
        quadraticTo(c.x + bw * 1.15f, c.y, c.x + bw, c.y + bh)
        close()
    }
    drawPath(left, white)
    drawPath(right, white)
    drawPath(left, shade, style = Stroke(width = h * 0.025f))
    drawPath(right, shade, style = Stroke(width = h * 0.025f))
    // dobrinhas
    drawLine(shade, Offset(c.x - bw * 0.55f, c.y - bh * 0.25f), Offset(c.x - bw * 0.2f, c.y), strokeWidth = h * 0.02f)
    drawLine(shade, Offset(c.x + bw * 0.55f, c.y - bh * 0.25f), Offset(c.x + bw * 0.2f, c.y), strokeWidth = h * 0.02f)
    // nó
    drawRoundRect(
        white, topLeft = Offset(c.x - bw * 0.22f, c.y - bh * 0.45f), size = Size(bw * 0.44f, bh * 0.9f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(bh * 0.25f)
    )
    drawRoundRect(
        shade, topLeft = Offset(c.x - bw * 0.22f, c.y - bh * 0.45f), size = Size(bw * 0.44f, bh * 0.9f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(bh * 0.25f), style = Stroke(width = h * 0.02f)
    )
}

/** Gorro de pijama listrado com a ponta caída e pompom. */
private fun DrawScope.drawNightcap() {
    val w = size.width
    val h = size.height
    val cone = Path().apply {
        moveTo(w * 0.14f, h * 0.16f)
        cubicTo(w * 0.25f, -h * 0.38f, w * 0.75f, -h * 0.45f, w * 1.02f, h * 0.3f)
        cubicTo(w * 0.88f, h * 0.0f, w * 0.8f, h * 0.02f, w * 0.86f, h * 0.16f)
        close()
    }
    clipPath(cone) {
        drawRect(Color(0xFF3949AB), topLeft = Offset(0f, -h), size = Size(w * 1.2f, h * 2f))
        var x = -w * 0.2f
        while (x < w * 1.2f) {
            rotate(25f, Offset(x, 0f)) {
                drawRect(Color(0xFFE8EAF6), topLeft = Offset(x, -h), size = Size(w * 0.06f, h * 2.5f))
            }
            x += w * 0.16f
        }
    }
    drawRoundRect(
        Color(0xFF9FA8DA), topLeft = Offset(w * 0.11f, h * 0.08f), size = Size(w * 0.78f, h * 0.15f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.08f)
    )
    drawCircle(Color.White, radius = h * 0.1f, center = Offset(w * 1.02f, h * 0.33f))
}

/** Orelhas de coelho (Páscoa). */
private fun DrawScope.drawBunnyEars() {
    val w = size.width
    val h = size.height
    for ((cx, angle) in listOf(w * 0.3f to -14f, w * 0.7f to 14f)) {
        val c = Offset(cx, -h * 0.1f)
        rotate(angle, Offset(cx, h * 0.15f)) {
            drawOval(Color(0xFFF5F5F5), topLeft = Offset(c.x - w * 0.08f, c.y - h * 0.3f), size = Size(w * 0.16f, h * 0.58f))
            drawOval(Color(0xFFF8BBD0), topLeft = Offset(c.x - w * 0.04f, c.y - h * 0.22f), size = Size(w * 0.08f, h * 0.44f))
        }
    }
    // laço entre as orelhas
    drawCircle(Color(0xFFBA68C8), radius = h * 0.06f, center = Offset(w * 0.5f, h * 0.08f))
}

/** Chapéu de palha de festa junina. */
private fun DrawScope.drawStrawHat() {
    val w = size.width
    val h = size.height
    val straw = Color(0xFFE6C36A)
    val dark = Color(0xFFB8913A)
    // copa
    val crown = Path().apply {
        moveTo(w * 0.26f, h * 0.16f)
        lineTo(w * 0.3f, -h * 0.28f)
        quadraticTo(w * 0.5f, -h * 0.4f, w * 0.7f, -h * 0.28f)
        lineTo(w * 0.74f, h * 0.16f)
        close()
    }
    drawPath(crown, straw)
    // trançado
    var y = -h * 0.24f
    while (y < h * 0.14f) {
        drawLine(dark, Offset(w * 0.29f, y), Offset(w * 0.71f, y), strokeWidth = h * 0.02f, alpha = 0.6f)
        y += h * 0.08f
    }
    // fita vermelha com remendo
    drawRect(Color(0xFFD84315), topLeft = Offset(w * 0.27f, h * 0.02f), size = Size(w * 0.46f, h * 0.08f))
    drawRect(Color(0xFF1565C0), topLeft = Offset(w * 0.6f, -h * 0.18f), size = Size(w * 0.07f, h * 0.1f))
    // aba
    drawOval(straw, topLeft = Offset(w * 0.0f, h * 0.08f), size = Size(w * 1.0f, h * 0.16f))
    drawOval(dark, topLeft = Offset(w * 0.0f, h * 0.08f), size = Size(w * 1.0f, h * 0.16f), style = Stroke(width = h * 0.02f))
    // franjinha desfiada na aba
    var x = w * 0.04f
    while (x < w * 0.97f) {
        drawLine(dark, Offset(x, h * 0.2f), Offset(x - w * 0.01f, h * 0.26f), strokeWidth = h * 0.015f)
        x += w * 0.05f
    }
}

// ------------------------------------------------------------------
// Enfeites de canto
// ------------------------------------------------------------------

/** Abóbora enfeitada com rosto entalhado e lacinho. */
private fun DrawScope.drawPumpkin() {
    val s = size.minDimension
    val c = Offset(size.width / 2f, size.height * 0.56f)
    val orange = Color(0xFFFF8F00)
    val dark = Color(0xFFE65100)
    // gomos
    drawOval(dark, topLeft = Offset(c.x - s * 0.42f, c.y - s * 0.3f), size = Size(s * 0.4f, s * 0.6f))
    drawOval(dark, topLeft = Offset(c.x + s * 0.02f, c.y - s * 0.3f), size = Size(s * 0.4f, s * 0.6f))
    drawOval(orange, topLeft = Offset(c.x - s * 0.24f, c.y - s * 0.32f), size = Size(s * 0.48f, s * 0.64f))
    // cabinho e lacinho roxo
    drawLine(Color(0xFF558B2F), Offset(c.x, c.y - s * 0.3f), Offset(c.x + s * 0.06f, c.y - s * 0.44f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
    val bow = Color(0xFF8E24AA)
    drawPath(Path().apply {
        moveTo(c.x, c.y - s * 0.33f); lineTo(c.x - s * 0.16f, c.y - s * 0.42f); lineTo(c.x - s * 0.16f, c.y - s * 0.26f); close()
    }, bow)
    drawPath(Path().apply {
        moveTo(c.x, c.y - s * 0.33f); lineTo(c.x + s * 0.16f, c.y - s * 0.26f); lineTo(c.x + s * 0.18f, c.y - s * 0.4f); close()
    }, bow)
    // rosto iluminado por dentro
    val glow = Color(0xFFFFEB3B)
    drawPath(Path().apply {
        moveTo(c.x - s * 0.2f, c.y - s * 0.02f); lineTo(c.x - s * 0.12f, c.y - s * 0.14f); lineTo(c.x - s * 0.04f, c.y - s * 0.02f); close()
    }, glow)
    drawPath(Path().apply {
        moveTo(c.x + s * 0.04f, c.y - s * 0.02f); lineTo(c.x + s * 0.12f, c.y - s * 0.14f); lineTo(c.x + s * 0.2f, c.y - s * 0.02f); close()
    }, glow)
    drawPath(Path().apply {
        moveTo(c.x - s * 0.22f, c.y + s * 0.06f)
        lineTo(c.x - s * 0.12f, c.y + s * 0.12f); lineTo(c.x - s * 0.06f, c.y + s * 0.07f)
        lineTo(c.x, c.y + s * 0.13f); lineTo(c.x + s * 0.06f, c.y + s * 0.07f)
        lineTo(c.x + s * 0.12f, c.y + s * 0.12f); lineTo(c.x + s * 0.22f, c.y + s * 0.06f)
        quadraticTo(c.x, c.y + s * 0.3f, c.x - s * 0.22f, c.y + s * 0.06f)
        close()
    }, glow)
}

/** Máscara de Carnaval com penas. */
private fun DrawScope.drawCarnivalMask() {
    val s = size.minDimension
    val c = Offset(size.width / 2f, size.height * 0.55f)
    // penas
    rotate(-25f, c) {
        drawOval(Color(0xFFFF4081), topLeft = Offset(c.x + s * 0.12f, c.y - s * 0.55f), size = Size(s * 0.14f, s * 0.42f))
    }
    drawOval(Color(0xFF00E676), topLeft = Offset(c.x + s * 0.22f, c.y - s * 0.52f), size = Size(s * 0.12f, s * 0.4f))
    rotate(25f, c) {
        drawOval(Color(0xFFFFD740), topLeft = Offset(c.x + s * 0.22f, c.y - s * 0.42f), size = Size(s * 0.12f, s * 0.36f))
    }
    // máscara
    val mask = Path().apply {
        moveTo(c.x - s * 0.45f, c.y - s * 0.1f)
        quadraticTo(c.x - s * 0.25f, c.y - s * 0.3f, c.x, c.y - s * 0.12f)
        quadraticTo(c.x + s * 0.25f, c.y - s * 0.3f, c.x + s * 0.45f, c.y - s * 0.1f)
        quadraticTo(c.x + s * 0.4f, c.y + s * 0.2f, c.x + s * 0.12f, c.y + s * 0.16f)
        quadraticTo(c.x, c.y + s * 0.05f, c.x - s * 0.12f, c.y + s * 0.16f)
        quadraticTo(c.x - s * 0.4f, c.y + s * 0.2f, c.x - s * 0.45f, c.y - s * 0.1f)
        close()
    }
    drawPath(mask, Color(0xFF7B1FA2))
    drawPath(mask, Color(0xFFFFD54F), style = Stroke(width = s * 0.04f))
    // furos dos olhos
    drawOval(Color(0xFF1A1033), topLeft = Offset(c.x - s * 0.33f, c.y - s * 0.1f), size = Size(s * 0.22f, s * 0.13f))
    drawOval(Color(0xFF1A1033), topLeft = Offset(c.x + s * 0.11f, c.y - s * 0.1f), size = Size(s * 0.22f, s * 0.13f))
    // brilhinhos
    drawCircle(Color(0xFFFFD54F), radius = s * 0.025f, center = Offset(c.x, c.y - s * 0.02f))
    drawCircle(Color(0xFFFFD54F), radius = s * 0.02f, center = Offset(c.x - s * 0.38f, c.y + s * 0.05f))
    drawCircle(Color(0xFFFFD54F), radius = s * 0.02f, center = Offset(c.x + s * 0.38f, c.y + s * 0.05f))
}
