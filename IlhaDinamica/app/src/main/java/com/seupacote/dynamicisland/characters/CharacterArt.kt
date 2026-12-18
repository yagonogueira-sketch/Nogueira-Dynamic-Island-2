package com.seupacote.dynamicisland.characters

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Desenho vetorial dos mascotes fofos (corpo inteiro, estilo chibi).
 * Coordenadas normalizadas: (0,0) canto superior esquerdo, (1,1) inferior direito.
 */

internal const val PI_F = PI.toFloat()

/** Pose e expressão num quadro da animação. */
internal data class Face(
    val open: Float = 1f,       // abertura dos olhos (piscar)
    val eyeScale: Float = 1f,   // olhos arregalados (surpreso)
    val angry: Float = 0f,      // 0..1 bravo
    val glow: Float = 0f,       // brilho (fênix, fogo)
    val wink: Boolean = false,  // piscadinha
    val look: Float = 0f,       // -1 olha p/ esquerda, 1 p/ direita
    val flap: Float = 0f,       // 0 asas/barbatanas em repouso, 1 bem levantadas
    val tail: Float = 0f,       // -1..1 balanço do rabo
    val mouth: Float = 0f,      // 0 fechada, 1 bem aberta
    val ears: Float = 0f,       // orelhas em pé (raposa)
    val grab: Boolean = false,  // garras fechadas segurando algo (águia)
)

internal val Dark = Color(0xFF1B1B24)
internal val White = Color.White
private val Blush = Color(0xFFFF8A9A)

// ---------------- helpers ----------------

internal fun DrawScope.pt(x: Float, y: Float) = Offset(x * size.width, y * size.height)
internal fun DrawScope.sz(w: Float, h: Float) = Size(w * size.width, h * size.height)
internal fun DrawScope.u(v: Float) = v * size.minDimension

internal fun DrawScope.oval(c: Color, cx: Float, cy: Float, w: Float, h: Float, alpha: Float = 1f) =
    drawOval(c, topLeft = pt(cx - w / 2, cy - h / 2), size = sz(w, h), alpha = alpha)

internal fun DrawScope.circle(c: Color, cx: Float, cy: Float, r: Float, alpha: Float = 1f) =
    drawCircle(c, radius = u(r), center = pt(cx, cy), alpha = alpha)

internal fun DrawScope.rrect(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float, alpha: Float = 1f) =
    drawRoundRect(c, topLeft = pt(x, y), size = sz(w, h), cornerRadius = CornerRadius(u(r), u(r)), alpha = alpha)

internal fun DrawScope.poly(c: Color, vararg xy: Float, alpha: Float = 1f) {
    val path = Path()
    var i = 0
    while (i + 1 < xy.size) {
        val x = xy[i] * size.width
        val y = xy[i + 1] * size.height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        i += 2
    }
    path.close()
    drawPath(path, c, alpha = alpha)
}

internal fun DrawScope.arcLine(
    c: Color, cx: Float, cy: Float, w: Float, h: Float, start: Float, sweep: Float, stroke: Float, alpha: Float = 1f,
) = drawArc(
    c, startAngle = start, sweepAngle = sweep, useCenter = false,
    topLeft = pt(cx - w / 2, cy - h / 2), size = sz(w, h), alpha = alpha,
    style = Stroke(width = u(stroke), cap = StrokeCap.Round)
)

internal fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, stroke: Float, alpha: Float = 1f) =
    drawLine(c, pt(x1, y1), pt(x2, y2), strokeWidth = u(stroke), cap = StrokeCap.Round, alpha = alpha)

/** Estrela de 4 pontas (brilhos). Centro e raio em pixels. */
internal fun DrawScope.star4(c: Color, center: Offset, r: Float, inner: Float = 0.3f, alpha: Float = 1f) {
    val path = Path()
    for (i in 0 until 8) {
        val a = i * PI_F / 4f - PI_F / 2f
        val rr = if (i % 2 == 0) r else r * inner
        val x = center.x + cos(a) * rr
        val y = center.y + sin(a) * rr
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, c, alpha = alpha.coerceIn(0f, 1f))
}

/** Coraçãozinho (px). */
internal fun DrawScope.heart(c: Color, center: Offset, r: Float, alpha: Float = 1f) {
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.9f)
        cubicTo(center.x - r * 1.6f, center.y - r * 0.1f, center.x - r * 0.7f, center.y - r * 1.2f, center.x, center.y - r * 0.4f)
        cubicTo(center.x + r * 0.7f, center.y - r * 1.2f, center.x + r * 1.6f, center.y - r * 0.1f, center.x, center.y + r * 0.9f)
        close()
    }
    drawPath(path, c, alpha = alpha.coerceIn(0f, 1f))
}

/** Desenha o bloco com transparência (clones, fantasmas). */
internal inline fun DrawScope.withAlpha(a: Float, block: DrawScope.() -> Unit) {
    val paint = Paint().apply { alpha = a.coerceIn(0f, 1f) }
    drawContext.canvas.saveLayer(Rect(-size.width * 4f, -size.height * 4f, size.width * 5f, size.height * 5f), paint)
    block()
    drawContext.canvas.restore()
}

/** Olho fofo: grande, com dois brilhos; pisca, arregala, olha para os lados e dá piscadinha. */
private fun DrawScope.cuteEye(cx0: Float, cy: Float, r: Float, f: Face, left: Boolean, color: Color = Dark) {
    val cx = cx0 + f.look * r * 0.35f
    if (f.wink && left) {
        arcLine(color, cx, cy + r * 0.2f, r * 2.2f, r * 1.4f, 200f, 140f, 0.022f)
        return
    }
    val rr = r * f.eyeScale
    val h = (rr * 2f * f.open).coerceAtLeast(0.012f)
    oval(color, cx, cy, rr * 2f, h)
    if (f.open > 0.5f) {
        circle(White, cx - rr * 0.35f, cy - rr * 0.35f, rr * 0.38f)
        circle(White, cx + rr * 0.35f, cy + rr * 0.35f, rr * 0.16f)
    }
}

private fun DrawScope.cheeks(y: Float, dx: Float) {
    oval(Blush, 0.5f - dx, y, 0.08f, 0.04f, alpha = 0.55f)
    oval(Blush, 0.5f + dx, y, 0.08f, 0.04f, alpha = 0.55f)
}

/** Sobrancelhas de bravo / surpreso e o tom avermelhado de bravo. */
private fun DrawScope.brows(def: CharacterDef, f: Face) {
    val y = def.eyeY - 0.075f
    val l = 0.5f - def.eyeDx
    val r = 0.5f + def.eyeDx
    if (f.angry > 0.05f) {
        val w = 0.03f * f.angry
        line(Dark, l - 0.05f, y - 0.02f, l + 0.04f, y + 0.015f, w)
        line(Dark, r + 0.05f, y - 0.02f, r - 0.04f, y + 0.015f, w)
        circle(Color(0xFFFF1744), 0.5f, def.eyeY + 0.03f, 0.22f, alpha = 0.14f * f.angry)
    } else if (f.eyeScale > 1.1f) {
        arcLine(Dark, l, y - 0.02f, 0.09f, 0.05f, 200f, 140f, 0.018f)
        arcLine(Dark, r, y - 0.02f, 0.09f, 0.05f, 200f, 140f, 0.018f)
    }
}

private fun darker(c: Color, k: Float = 0.3f) = lerp(c, Color.Black, k)
private fun lighter(c: Color, k: Float = 0.35f) = lerp(c, Color.White, k)

// ---------------- mascotes ----------------

internal fun DrawScope.drawCharacter(def: CharacterDef, f: Face) {
    when (def.species) {
        Species.DRAGON -> drawDragon(def, f)
        Species.FOX -> drawFox(def, f)
        Species.PHOENIX -> drawPhoenix(def, f)
        Species.EAGLE -> drawEagle(def, f)
        Species.SHARK -> drawShark(def, f)
    }
    brows(def, f)
}

/** Asa (morcego/dragão ou de penas), girando no ombro conforme [flap]. side = -1 esquerda, 1 direita. */
private fun DrawScope.wing(side: Float, shoulderX: Float, shoulderY: Float, flap: Float, color: Color, inner: Color, feathered: Boolean) {
    val angle = side * (10f - 55f * flap)
    rotate(angle, pt(shoulderX, shoulderY)) {
        fun x(v: Float) = 0.5f + side * (v - 0.5f)
        if (feathered) {
            poly(color, x(0.37f), shoulderY, x(0.1f), shoulderY - 0.1f, x(0.06f), shoulderY + 0.02f,
                x(0.12f), shoulderY + 0.06f, x(0.1f), shoulderY + 0.13f, x(0.3f), shoulderY + 0.12f)
            poly(inner, x(0.34f), shoulderY + 0.02f, x(0.16f), shoulderY - 0.03f, x(0.17f), shoulderY + 0.07f, x(0.3f), shoulderY + 0.09f)
        } else {
            poly(color, x(0.4f), shoulderY, x(0.12f), shoulderY - 0.24f, x(0.14f), shoulderY - 0.1f,
                x(0.2f), shoulderY - 0.12f, x(0.22f), shoulderY - 0.02f, x(0.28f), shoulderY - 0.04f, x(0.3f), shoulderY + 0.06f)
            line(inner, x(0.4f), shoulderY, x(0.12f), shoulderY - 0.24f, 0.02f)
        }
    }
}

/** Dragãozinho gordinho com chifres, asinhas e rabo pontudo. */
private fun DrawScope.drawDragon(d: CharacterDef, f: Face) {
    val body = d.primary
    val belly = d.secondary
    // rabo
    rotate(f.tail * 18f, pt(0.4f, 0.8f)) {
        line(body, 0.42f, 0.8f, 0.2f, 0.88f, 0.09f)
        line(body, 0.2f, 0.88f, 0.1f, 0.74f, 0.07f)
        poly(d.accent, 0.05f, 0.73f, 0.15f, 0.72f, 0.09f, 0.61f)
    }
    // asas
    wing(-1f, 0.4f, 0.56f, f.flap, darker(body, 0.15f), d.accent, feathered = false)
    wing(1f, 0.6f, 0.56f, f.flap, darker(body, 0.15f), d.accent, feathered = false)
    // corpo
    oval(body, 0.5f, 0.68f, 0.46f, 0.4f)
    oval(belly, 0.5f, 0.72f, 0.28f, 0.28f)
    arcLine(darker(belly, 0.2f), 0.5f, 0.66f, 0.18f, 0.05f, 20f, 140f, 0.012f)
    arcLine(darker(belly, 0.2f), 0.5f, 0.74f, 0.2f, 0.05f, 20f, 140f, 0.012f)
    oval(body, 0.29f, 0.66f, 0.1f, 0.14f)
    oval(body, 0.71f, 0.66f, 0.1f, 0.14f)
    oval(body, 0.38f, 0.88f, 0.15f, 0.09f)
    oval(body, 0.62f, 0.88f, 0.15f, 0.09f)
    // cabeça
    poly(d.accent, 0.36f, 0.24f, 0.31f, 0.09f, 0.44f, 0.19f)
    poly(d.accent, 0.64f, 0.24f, 0.69f, 0.09f, 0.56f, 0.19f)
    circle(body, 0.5f, 0.36f, 0.2f)
    oval(lighter(body), 0.5f, 0.45f, 0.24f, 0.13f)
    circle(darker(body, 0.4f), 0.46f, 0.43f, 0.012f)
    circle(darker(body, 0.4f), 0.54f, 0.43f, 0.012f)
    cuteEye(0.42f, 0.33f, 0.05f, f, left = true)
    cuteEye(0.58f, 0.33f, 0.05f, f, left = false)
    cheeks(0.41f, 0.13f)
    if (f.mouth > 0.1f) {
        oval(Color(0xFF6D1B1B), 0.5f, 0.49f, 0.04f + 0.06f * f.mouth, 0.02f + 0.06f * f.mouth)
    } else {
        arcLine(darker(body, 0.5f), 0.5f, 0.47f, 0.08f, 0.04f, 20f, 140f, 0.014f)
    }
    if (f.glow > 0f) circle(Color(0xFFFFB74D), 0.5f, 0.5f, 0.42f, alpha = 0.18f * f.glow)
}

/** Raposinha sentada com rabo fofo de ponta branca. */
private fun DrawScope.drawFox(d: CharacterDef, f: Face) {
    val fur = d.primary
    val white = d.secondary
    val dark = d.accent
    // rabo
    rotate(25f + f.tail * 18f, pt(0.62f, 0.82f)) {
        oval(fur, 0.8f, 0.66f, 0.22f, 0.42f)
        oval(white, 0.82f, 0.48f, 0.14f, 0.13f)
    }
    // corpo
    oval(fur, 0.5f, 0.7f, 0.42f, 0.36f)
    oval(white, 0.5f, 0.66f, 0.2f, 0.22f)
    rrect(fur, 0.38f, 0.76f, 0.09f, 0.16f, 0.04f)
    rrect(fur, 0.53f, 0.76f, 0.09f, 0.16f, 0.04f)
    rrect(dark, 0.38f, 0.86f, 0.09f, 0.06f, 0.03f)
    rrect(dark, 0.53f, 0.86f, 0.09f, 0.06f, 0.03f)
    // orelhas
    val lift = 0.03f * f.ears
    poly(fur, 0.3f, 0.3f, 0.26f, 0.05f - lift, 0.46f, 0.2f)
    poly(fur, 0.7f, 0.3f, 0.74f, 0.05f - lift, 0.54f, 0.2f)
    poly(lighter(fur, 0.6f), 0.32f, 0.27f, 0.29f, 0.11f - lift, 0.42f, 0.21f)
    poly(lighter(fur, 0.6f), 0.68f, 0.27f, 0.71f, 0.11f - lift, 0.58f, 0.21f)
    poly(dark, 0.265f, 0.1f - lift, 0.26f, 0.05f - lift, 0.3f, 0.08f - lift)
    poly(dark, 0.735f, 0.1f - lift, 0.74f, 0.05f - lift, 0.7f, 0.08f - lift)
    // cabeça
    circle(fur, 0.5f, 0.37f, 0.21f)
    oval(white, 0.4f, 0.46f, 0.18f, 0.13f)
    oval(white, 0.6f, 0.46f, 0.18f, 0.13f)
    circle(Dark, 0.5f, 0.44f, 0.022f)
    cuteEye(0.42f, 0.36f, 0.045f, f, left = true)
    cuteEye(0.58f, 0.36f, 0.045f, f, left = false)
    cheeks(0.44f, 0.15f)
    if (f.mouth > 0.1f) {
        oval(Color(0xFF6D1B1B), 0.5f, 0.5f, 0.05f, 0.02f + 0.04f * f.mouth)
    } else {
        arcLine(Dark, 0.475f, 0.48f, 0.05f, 0.03f, 0f, 180f, 0.012f)
        arcLine(Dark, 0.525f, 0.48f, 0.05f, 0.03f, 0f, 180f, 0.012f)
    }
}

/** Fênix pequenina com penacho de chamas e cauda de fogo. */
private fun DrawScope.drawPhoenix(d: CharacterDef, f: Face) {
    val body = d.primary
    val belly = d.secondary
    if (f.glow > 0f) circle(d.secondary, 0.5f, 0.58f, 0.46f, alpha = 0.22f * f.glow)
    // cauda de fogo
    rotate(f.tail * 12f, pt(0.5f, 0.78f)) {
        line(body, 0.48f, 0.78f, 0.3f, 0.97f, 0.07f)
        line(d.accent, 0.5f, 0.78f, 0.5f, 1.0f, 0.07f)
        line(body, 0.52f, 0.78f, 0.7f, 0.97f, 0.07f)
        circle(belly, 0.3f, 0.97f, 0.035f)
        circle(belly, 0.5f, 1.0f, 0.035f)
        circle(belly, 0.7f, 0.97f, 0.035f)
    }
    wing(-1f, 0.37f, 0.6f, f.flap, d.accent, belly, feathered = true)
    wing(1f, 0.63f, 0.6f, f.flap, d.accent, belly, feathered = true)
    // corpo
    circle(body, 0.5f, 0.64f, 0.21f)
    oval(belly, 0.5f, 0.7f, 0.22f, 0.22f)
    line(d.accent, 0.45f, 0.83f, 0.44f, 0.92f, 0.022f)
    line(d.accent, 0.55f, 0.83f, 0.56f, 0.92f, 0.022f)
    // penacho
    poly(belly, 0.44f, 0.25f, 0.38f, 0.08f, 0.49f, 0.21f)
    poly(d.accent, 0.47f, 0.22f, 0.5f, 0.02f, 0.54f, 0.22f)
    poly(belly, 0.56f, 0.25f, 0.62f, 0.09f, 0.51f, 0.21f)
    // cabeça
    circle(body, 0.5f, 0.38f, 0.17f)
    cuteEye(0.44f, 0.36f, 0.04f, f, left = true)
    cuteEye(0.56f, 0.36f, 0.04f, f, left = false)
    cheeks(0.43f, 0.1f)
    val open = 0.015f * f.mouth
    poly(Color(0xFFFFB300), 0.46f, 0.42f - open, 0.54f, 0.42f - open, 0.5f, 0.48f)
    if (f.mouth > 0.1f) poly(Color(0xFFFF8F00), 0.47f, 0.44f + open, 0.53f, 0.44f + open, 0.5f, 0.5f + open)
}

/** Aguiazinha de cabeça clara, bico curvo amarelo e garrinhas. */
private fun DrawScope.drawEagle(d: CharacterDef, f: Face) {
    val body = d.primary
    val head = d.secondary
    val beak = d.accent
    // cauda em leque
    poly(darker(body, 0.15f), 0.42f, 0.78f, 0.58f, 0.78f, 0.67f, 0.96f, 0.33f, 0.96f)
    line(darker(body, 0.35f), 0.5f, 0.8f, 0.5f, 0.95f, 0.012f)
    wing(-1f, 0.36f, 0.58f, f.flap, darker(body, 0.1f), lighter(body, 0.25f), feathered = true)
    wing(1f, 0.64f, 0.58f, f.flap, darker(body, 0.1f), lighter(body, 0.25f), feathered = true)
    // corpo
    oval(body, 0.5f, 0.66f, 0.4f, 0.38f)
    arcLine(lighter(body, 0.25f), 0.5f, 0.62f, 0.18f, 0.06f, 20f, 140f, 0.014f)
    arcLine(lighter(body, 0.25f), 0.5f, 0.7f, 0.2f, 0.06f, 20f, 140f, 0.014f)
    // garras
    for (x in listOf(0.43f, 0.57f)) {
        line(beak, x, 0.82f, x, 0.9f, 0.025f)
        if (f.grab) {
            arcLine(darker(beak, 0.3f), x, 0.92f, 0.07f, 0.05f, 0f, 180f, 0.016f)
        } else {
            line(darker(beak, 0.2f), x, 0.9f, x - 0.035f, 0.93f, 0.014f)
            line(darker(beak, 0.2f), x, 0.9f, x, 0.94f, 0.014f)
            line(darker(beak, 0.2f), x, 0.9f, x + 0.035f, 0.93f, 0.014f)
        }
    }
    // cabeça
    circle(head, 0.5f, 0.37f, 0.19f)
    cuteEye(0.43f, 0.35f, 0.043f, f, left = true)
    cuteEye(0.57f, 0.35f, 0.043f, f, left = false)
    line(Dark, 0.38f, 0.3f, 0.46f, 0.31f, 0.014f, alpha = 0.6f)
    line(Dark, 0.62f, 0.3f, 0.54f, 0.31f, 0.014f, alpha = 0.6f)
    cheeks(0.42f, 0.12f)
    val open = 0.02f * f.mouth
    poly(beak, 0.44f, 0.41f - open, 0.56f, 0.41f - open, 0.55f, 0.46f, 0.5f, 0.51f, 0.47f, 0.46f)
    poly(darker(beak, 0.25f), 0.5f, 0.51f, 0.53f, 0.47f, 0.5f, 0.47f)
}

/** Tubarãozinho de pelúcia, barriga branca e sorriso com dentinhos. */
private fun DrawScope.drawShark(d: CharacterDef, f: Face) {
    val body = d.primary
    val belly = d.secondary
    rotate(f.tail * 20f, pt(0.62f, 0.8f)) {
        poly(body, 0.6f, 0.78f, 0.88f, 0.68f, 0.82f, 0.82f, 0.88f, 0.95f)
    }
    poly(body, 0.42f, 0.24f, 0.53f, 0.04f, 0.6f, 0.24f)
    // barbatanas laterais
    for (side in listOf(-1f, 1f)) {
        rotate(side * -40f * f.flap, pt(0.5f + side * 0.27f, 0.6f)) {
            poly(darker(body, 0.12f), 0.5f + side * 0.27f, 0.56f, 0.5f + side * 0.44f, 0.74f, 0.5f + side * 0.25f, 0.7f)
        }
    }
    // corpo
    oval(body, 0.5f, 0.56f, 0.6f, 0.64f)
    oval(belly, 0.5f, 0.68f, 0.42f, 0.36f)
    for (side in listOf(-1f, 1f)) for (k in 0 until 3) {
        val x = 0.5f + side * (0.22f + k * 0.025f)
        arcLine(darker(body, 0.3f), x, 0.52f, 0.02f, 0.06f, if (side < 0) 90f else -90f, 180f, 0.01f)
    }
    cuteEye(0.4f, 0.44f, 0.05f, f, left = true)
    cuteEye(0.6f, 0.44f, 0.05f, f, left = false)
    cheeks(0.52f, 0.17f)
    if (f.mouth > 0.1f) {
        oval(Color(0xFF6D1B1B), 0.5f, 0.6f, 0.16f, 0.03f + 0.09f * f.mouth)
        for (k in 0 until 4) {
            val x = 0.44f + k * 0.04f
            poly(White, x, 0.6f - 0.04f * f.mouth, x + 0.03f, 0.6f - 0.04f * f.mouth, x + 0.015f, 0.6f - 0.01f)
        }
    } else {
        arcLine(Dark, 0.5f, 0.55f, 0.18f, 0.08f, 20f, 140f, 0.016f)
        poly(White, 0.455f, 0.59f, 0.48f, 0.59f, 0.4675f, 0.615f)
        poly(White, 0.52f, 0.59f, 0.545f, 0.59f, 0.5325f, 0.615f)
    }
}
