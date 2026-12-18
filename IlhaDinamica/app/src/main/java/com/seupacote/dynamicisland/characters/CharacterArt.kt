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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Desenho vetorial dos personagens de corpo inteiro (estilo chibi).
 * Coordenadas normalizadas: (0,0) canto superior esquerdo, (1,1) inferior direito.
 * A cabeça é desenhada num "espaço de cabeça" (centro 0.5,0.55 raio 0.36) e reduzida
 * para o topo do corpo pela função head { }.
 */

internal const val PI_F = PI.toFloat()

/** Objeto na mão do personagem. */
internal enum class Prop { NONE, SHURIKEN, WAND, SWORD, BOMB, GUNS, SCROLL }

/** Pose e expressão num quadro da animação. */
internal data class Face(
    val open: Float = 1f,        // abertura dos olhos (piscar)
    val eyeScale: Float = 1f,    // olhos arregalados (surpreso)
    val angry: Float = 0f,       // sobrancelhas de bravo
    val glow: Float = 0f,        // olhos brilhando
    val wink: Boolean = false,   // piscadinha
    val shadesY: Float = 0f,     // óculos escuros (+ = abaixados, - = caindo do céu)
    val look: Float = 0f,        // -1 olha p/ esquerda, 1 p/ direita
    val browUp: Boolean = false, // sobrancelha levantada (desconfiado)
    val armL: Float = 18f,       // ângulo do braço esquerdo (0 = para baixo, 90 = para o lado, 180 = para cima)
    val armR: Float = 18f,
    val reach: Float = 1f,       // >1 = soco (braço direito esticado)
    val prop: Prop = Prop.NONE,
    val crossed: Boolean = false, // braços cruzados
)

internal val Dark = Color(0xFF14141C)
internal val White = Color.White
internal val Skin = Color(0xFFFFD7B5)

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

internal fun DrawScope.tri(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    val path = Path().apply {
        moveTo(x1 * size.width, y1 * size.height)
        lineTo(x2 * size.width, y2 * size.height)
        lineTo(x3 * size.width, y3 * size.height)
        close()
    }
    drawPath(path, c)
}

internal fun DrawScope.poly(c: Color, vararg xy: Float, alpha: Float = 1f) {
    val path = Path()
    var i = 0
    while (i + 1 < xy.size) {
        val x = xy[i] * size.width; val y = xy[i + 1] * size.height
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

/** Estrela de 4 pontas (brilhos, shuriken). Centro e raio em pixels. */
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

/** Desenha o bloco com transparência (usado nos clones). */
internal inline fun DrawScope.withAlpha(a: Float, block: DrawScope.() -> Unit) {
    val paint = Paint().apply { alpha = a.coerceIn(0f, 1f) }
    drawContext.canvas.saveLayer(Rect(-size.width * 4f, -size.height * 4f, size.width * 5f, size.height * 5f), paint)
    block()
    drawContext.canvas.restore()
}

/** Olho que pisca, arregala, olha para os lados e dá piscadinha. */
private fun DrawScope.eye(c: Color, cx0: Float, cy: Float, w: Float, h: Float, f: Face, left: Boolean, shine: Boolean = true) {
    val cx = cx0 + f.look * w * 0.35f
    if (f.wink && left) {
        arcLine(c, cx, cy + h * 0.1f, w * 1.1f, h * 0.6f, 200f, 140f, 0.025f)
        return
    }
    val ww = w * f.eyeScale
    val hh = (h * f.eyeScale * f.open).coerceAtLeast(0.015f)
    oval(c, cx, cy, ww, hh)
    if (shine && f.open > 0.5f) circle(White, cx - ww * 0.18f, cy - hh * 0.2f, ww * 0.18f)
}

/** Desenha a cabeça (feita no "espaço de cabeça") reduzida sobre o corpo. */
private inline fun DrawScope.head(block: DrawScope.() -> Unit) {
    translate(top = -0.24f * size.height) {
        scale(0.667f, pivot = pt(0.5f, 0.55f)) { block() }
    }
}

/** Sobrancelhas de bravo / surpreso / desconfiado (no espaço de cabeça). */
private fun DrawScope.brows(def: CharacterDef, f: Face) {
    val y = def.eyeY - 0.1f
    val l = 0.5f - def.eyeDx
    val r = 0.5f + def.eyeDx
    when {
        f.angry > 0.05f -> {
            val w = 0.035f * f.angry
            line(Dark, l - 0.07f, y - 0.03f, l + 0.06f, y + 0.02f, w)
            line(Dark, r + 0.07f, y - 0.03f, r - 0.06f, y + 0.02f, w)
            circle(Color(0xFFFF1744), 0.5f, 0.55f, 0.36f, alpha = 0.16f * f.angry)
        }
        f.eyeScale > 1.1f -> {
            arcLine(Dark, l, y - 0.03f, 0.12f, 0.06f, 200f, 140f, 0.022f)
            arcLine(Dark, r, y - 0.03f, 0.12f, 0.06f, 200f, 140f, 0.022f)
        }
        f.browUp -> {
            line(Dark, l - 0.06f, y + 0.01f, l + 0.06f, y + 0.01f, 0.025f)
            arcLine(Dark, r, y - 0.05f, 0.14f, 0.08f, 200f, 140f, 0.025f)
        }
    }
}

// ---------------- corpo ----------------

private data class Outfit(
    val torso: Color,
    val legs: Color,
    val sleeve: Color,
    val shoe: Color,
    val belt: Color? = null,
    val robe: Boolean = false,
)

private const val SHOULDER_Y = 0.6f
private const val SHOULDER_DX = 0.15f
private const val ARM_LEN = 0.2f

/** Posição normalizada da mão. side = -1 esquerda, 1 direita. */
private fun hand(side: Float, angleDeg: Float, reach: Float): Offset {
    val a = angleDeg * PI_F / 180f
    return Offset(0.5f + side * SHOULDER_DX + side * sin(a) * ARM_LEN * reach, SHOULDER_Y + cos(a) * ARM_LEN * reach)
}

private fun DrawScope.legsAndTorso(o: Outfit) {
    if (o.robe) {
        poly(o.torso, 0.36f, 0.52f, 0.64f, 0.52f, 0.74f, 0.93f, 0.26f, 0.93f)
        oval(o.shoe, 0.4f, 0.95f, 0.14f, 0.05f)
        oval(o.shoe, 0.6f, 0.95f, 0.14f, 0.05f)
    } else {
        rrect(o.legs, 0.38f, 0.74f, 0.105f, 0.17f, 0.04f)
        rrect(o.legs, 0.515f, 0.74f, 0.105f, 0.17f, 0.04f)
        oval(o.shoe, 0.42f, 0.93f, 0.15f, 0.06f)
        oval(o.shoe, 0.58f, 0.93f, 0.15f, 0.06f)
        rrect(o.torso, 0.34f, 0.52f, 0.32f, 0.26f, 0.1f)
    }
    o.belt?.let { rrect(it, 0.34f, 0.72f, 0.32f, 0.04f, 0.02f) }
}

private fun DrawScope.arms(o: Outfit, f: Face) {
    if (f.crossed) {
        rrect(o.sleeve, 0.31f, 0.6f, 0.38f, 0.085f, 0.04f)
        circle(Skin, 0.36f, 0.645f, 0.042f)
        circle(Skin, 0.64f, 0.645f, 0.042f)
        return
    }
    for (side in listOf(-1f, 1f)) {
        val angle = if (side < 0) f.armL else f.armR
        val reach = if (side > 0) f.reach else 1f
        val h = hand(side, angle, reach)
        line(o.sleeve, 0.5f + side * SHOULDER_DX, SHOULDER_Y, h.x, h.y, 0.075f)
        circle(Skin, h.x, h.y, if (reach > 1.2f && side > 0) 0.055f else 0.042f)
    }
}

/** Objeto na mão (shuriken, varinha, espada, bomba, armas, pergaminho). */
private fun DrawScope.prop(f: Face, def: CharacterDef) {
    val rh = hand(1f, f.armR, f.reach)
    val dim = size.minDimension
    when (f.prop) {
        Prop.NONE -> Unit
        Prop.SHURIKEN -> star4(Color(0xFF90A4AE), pt(rh.x, rh.y), dim * 0.07f, 0.35f)
        Prop.WAND -> {
            val a = f.armR * PI_F / 180f
            val tip = Offset(rh.x + sin(a) * 0.16f, rh.y + cos(a) * 0.16f - 0.06f)
            line(Color(0xFF6D4C41), rh.x, rh.y, tip.x, tip.y, 0.025f)
            star4(def.secondary, pt(tip.x, tip.y), dim * 0.05f, 0.35f)
        }
        Prop.SWORD -> {
            val a = f.armR * PI_F / 180f
            val tip = Offset(rh.x + sin(a) * 0.34f, rh.y + cos(a) * 0.34f)
            line(Color(0xFFE0E0E0), rh.x, rh.y, tip.x, tip.y, 0.03f)
            line(Color(0xFFFFC107), rh.x - cos(a) * 0.04f, rh.y + sin(a) * 0.04f, rh.x + cos(a) * 0.04f, rh.y - sin(a) * 0.04f, 0.025f)
        }
        Prop.BOMB -> {
            circle(Color(0xFF263238), rh.x, rh.y - 0.02f, 0.055f)
            line(Color(0xFF8D6E63), rh.x + 0.02f, rh.y - 0.07f, rh.x + 0.05f, rh.y - 0.1f, 0.015f)
            circle(Color(0xFFFFC107), rh.x + 0.055f, rh.y - 0.105f, 0.018f)
        }
        Prop.SCROLL -> rrect(Color(0xFFF3E5AB), rh.x - 0.05f, rh.y - 0.03f, 0.1f, 0.06f, 0.02f)
        Prop.GUNS -> for (side in listOf(-1f, 1f)) {
            val angle = if (side < 0) f.armL else f.armR
            val h = hand(side, angle, 1f)
            val a = angle * PI_F / 180f
            val end = Offset(h.x + side * sin(a) * 0.1f, h.y + cos(a) * 0.1f)
            line(Color(0xFF37474F), h.x, h.y, end.x, end.y, 0.045f)
        }
    }
}

// ---------------- personagens ----------------

internal fun DrawScope.drawCharacter(def: CharacterDef, f: Face) {
    when (def.id) {
        "kaze" -> drawKaze(def, f)
        "volt" -> drawVolt(def, f)
        "nova" -> drawNova(def, f)
        "grimo" -> drawGrimo(def, f)
        "ronin" -> drawRonin(def, f)
        "umbra" -> drawUmbra(def, f)
        "kiai" -> drawKiai(def, f)
        "caos" -> drawCaos(def, f)
        "vigia" -> drawVigia(def, f)
        else -> drawKaze(def, f)
    }
}

/** Ninja de capuz verde-azulado e cachecol âmbar. */
private fun DrawScope.drawKaze(d: CharacterDef, f: Face) {
    val o = Outfit(d.primary, Color(0xFF00695C), d.primary, Dark, d.secondary)
    line(d.secondary, 0.58f, 0.53f, 0.86f, 0.6f, 0.05f)
    line(d.secondary, 0.58f, 0.55f, 0.82f, 0.7f, 0.045f)
    legsAndTorso(o)
    head {
        circle(d.primary, 0.5f, 0.55f, 0.36f)
        circle(d.primary, 0.5f, 0.2f, 0.05f)
        rrect(Skin, 0.22f, 0.4f, 0.56f, 0.2f, 0.1f)
        eye(Dark, 0.38f, 0.5f, 0.08f, 0.1f, f, left = true)
        eye(Dark, 0.62f, 0.5f, 0.08f, 0.1f, f, left = false)
        rrect(d.secondary, 0.2f, 0.68f, 0.6f, 0.11f, 0.055f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Herói voador: capa magenta, uniforme azul-marinho e óculos de aviador. */
private fun DrawScope.drawVolt(d: CharacterDef, f: Face) {
    val o = Outfit(Color(0xFF1A237E), Color(0xFF1A237E), Color(0xFF1A237E), d.primary, Color(0xFFFFC107))
    poly(d.primary, 0.36f, 0.53f, 0.64f, 0.53f, 0.82f, 0.92f, 0.18f, 0.92f)
    legsAndTorso(o)
    tri(Color(0xFFFFC107), 0.45f, 0.58f, 0.55f, 0.58f, 0.5f, 0.66f)
    head {
        val hair = Color(0xFF3E2723)
        circle(Skin, 0.5f, 0.55f, 0.32f)
        oval(hair, 0.5f, 0.33f, 0.66f, 0.3f)
        tri(hair, 0.6f, 0.24f, 0.9f, 0.44f, 0.62f, 0.4f)
        rrect(Color(0xFF455A64), 0.26f, 0.3f, 0.48f, 0.07f, 0.03f)
        circle(d.secondary, 0.38f, 0.335f, 0.065f)
        circle(d.secondary, 0.62f, 0.335f, 0.065f)
        eye(Dark, 0.4f, 0.56f, 0.07f, 0.1f, f, left = true)
        eye(Dark, 0.6f, 0.56f, 0.07f, 0.1f, f, left = false)
        arcLine(Dark, 0.5f, 0.68f, 0.14f, 0.07f, 20f, 140f, 0.022f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Heroína cósmica: cabelo lilás, traje branco e gema de energia. */
private fun DrawScope.drawNova(d: CharacterDef, f: Face) {
    val o = Outfit(Color(0xFFECEFF1), Color(0xFF7E57C2), Color(0xFFECEFF1), d.secondary, d.secondary)
    head { oval(d.primary, 0.5f, 0.68f, 0.86f, 0.86f) }
    legsAndTorso(o)
    circle(d.secondary, 0.5f, 0.6f, 0.025f)
    head {
        circle(Skin, 0.5f, 0.56f, 0.3f)
        oval(d.primary, 0.5f, 0.33f, 0.64f, 0.26f)
        rrect(Color(0xFFECEFF1), 0.24f, 0.37f, 0.52f, 0.05f, 0.02f)
        circle(d.secondary, 0.5f, 0.395f, 0.06f, alpha = 0.35f)
        circle(d.secondary, 0.5f, 0.395f, 0.04f)
        eye(Dark, 0.41f, 0.57f, 0.08f, 0.11f, f, left = true)
        eye(Dark, 0.59f, 0.57f, 0.08f, 0.11f, f, left = false)
        oval(Color(0xFFFF8A80), 0.33f, 0.66f, 0.08f, 0.04f, alpha = 0.5f)
        oval(Color(0xFFFF8A80), 0.67f, 0.66f, 0.08f, 0.04f, alpha = 0.5f)
        arcLine(Dark, 0.5f, 0.69f, 0.1f, 0.05f, 20f, 140f, 0.02f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Mago de túnica azul estrelada, chapéu pontudo e varinha. */
private fun DrawScope.drawGrimo(d: CharacterDef, f: Face) {
    val o = Outfit(d.primary, d.primary, d.primary, Color(0xFF4E342E), d.secondary, robe = true)
    legsAndTorso(o)
    circle(d.secondary, 0.44f, 0.82f, 0.015f)
    circle(d.secondary, 0.58f, 0.66f, 0.012f)
    circle(d.secondary, 0.62f, 0.86f, 0.015f)
    head {
        circle(Skin, 0.5f, 0.63f, 0.29f)
        oval(Color(0xFFE0E0E0), 0.5f, 0.5f, 0.64f, 0.2f)
        tri(d.primary, 0.24f, 0.43f, 0.76f, 0.43f, 0.66f, 0.0f)
        oval(d.primary, 0.5f, 0.43f, 0.88f, 0.14f)
        circle(d.secondary, 0.53f, 0.27f, 0.05f)
        circle(d.primary, 0.555f, 0.26f, 0.043f)
        eye(Dark, 0.41f, 0.64f, 0.07f, 0.1f, f, left = true)
        eye(Dark, 0.59f, 0.64f, 0.07f, 0.1f, f, left = false)
        oval(Dark, 0.5f, 0.75f, 0.05f, 0.05f)
        brows(d, f)
    }
    arms(o, f)
    prop(if (f.prop == Prop.NONE) f.copy(prop = Prop.WAND) else f, d)
}

/** Espadachim de kimono índigo, faixa branca e espada nas costas. */
private fun DrawScope.drawRonin(d: CharacterDef, f: Face) {
    val o = Outfit(d.primary, Color(0xFF37474F), d.primary, Dark, d.secondary)
    line(Color(0xFF5D4037), 0.3f, 0.46f, 0.74f, 0.88f, 0.05f)
    if (f.prop != Prop.SWORD) circle(Color(0xFFFFC107), 0.33f, 0.49f, 0.028f)
    legsAndTorso(o)
    tri(White, 0.43f, 0.52f, 0.57f, 0.52f, 0.5f, 0.64f)
    head {
        circle(Skin, 0.5f, 0.55f, 0.31f)
        oval(Dark, 0.5f, 0.35f, 0.62f, 0.24f)
        circle(Dark, 0.5f, 0.16f, 0.07f)
        rrect(d.secondary, 0.2f, 0.39f, 0.6f, 0.06f, 0.03f)
        line(d.secondary, 0.2f, 0.42f, 0.07f, 0.53f, 0.035f)
        eye(Dark, 0.41f, 0.56f, 0.07f, 0.08f, f, left = true)
        eye(Dark, 0.59f, 0.56f, 0.07f, 0.08f, f, left = false)
        line(Dark, 0.45f, 0.69f, 0.55f, 0.69f, 0.02f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Caçador das sombras de capa violeta e olhos que brilham. */
private fun DrawScope.drawUmbra(d: CharacterDef, f: Face) {
    val o = Outfit(Color(0xFF1A1033), Color(0xFF1A1033), d.primary, Dark, d.secondary)
    poly(d.primary, 0.32f, 0.5f, 0.68f, 0.5f, 0.8f, 0.94f, 0.2f, 0.94f)
    legsAndTorso(o)
    head {
        tri(d.primary, 0.5f, 0.04f, 0.28f, 0.32f, 0.72f, 0.32f)
        circle(d.primary, 0.5f, 0.56f, 0.37f)
        oval(Color(0xFF120A2A), 0.5f, 0.6f, 0.48f, 0.42f)
        val glow = 0.35f + 0.65f * f.glow
        for (x in listOf(0.4f, 0.6f)) circle(d.secondary, x + f.look * 0.03f, 0.58f, 0.05f + 0.07f * f.glow, alpha = 0.3f * glow)
        val h = (0.05f * f.open * f.eyeScale).coerceAtLeast(0.012f)
        oval(d.secondary, 0.4f + f.look * 0.03f, 0.58f, 0.1f * f.eyeScale, h)
        oval(d.secondary, 0.6f + f.look * 0.03f, 0.58f, 0.1f * f.eyeScale, h)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Lutador de kimono de treino verde, faixa vermelha e trança. */
private fun DrawScope.drawKiai(d: CharacterDef, f: Face) {
    val o = Outfit(d.primary, d.primary, d.primary, Skin, Dark)
    legsAndTorso(o)
    tri(Color(0xFF1B5E20), 0.44f, 0.52f, 0.56f, 0.52f, 0.5f, 0.63f)
    head {
        val hair = Color(0xFF5D4037)
        circle(hair, 0.82f, 0.55f, 0.06f)
        circle(hair, 0.86f, 0.65f, 0.05f)
        circle(Skin, 0.5f, 0.55f, 0.31f)
        oval(hair, 0.5f, 0.33f, 0.64f, 0.24f)
        rrect(d.secondary, 0.19f, 0.36f, 0.62f, 0.07f, 0.03f)
        line(d.secondary, 0.8f, 0.39f, 0.96f, 0.31f, 0.035f)
        eye(Dark, 0.41f, 0.56f, 0.07f, 0.09f, f, left = true)
        eye(Dark, 0.59f, 0.56f, 0.07f, 0.09f, f, left = false)
        arcLine(Dark, 0.5f, 0.69f, 0.14f, 0.07f, 10f, 160f, 0.022f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Mercenário piadista de máscara verde-limão com zigue-zague roxo. */
private fun DrawScope.drawCaos(d: CharacterDef, f: Face) {
    val o = Outfit(d.primary, d.secondary, d.primary, d.secondary, d.secondary)
    legsAndTorso(o)
    rrect(Color(0xFF4A148C), 0.36f, 0.7f, 0.07f, 0.07f, 0.015f)
    rrect(Color(0xFF4A148C), 0.57f, 0.7f, 0.07f, 0.07f, 0.015f)
    head {
        circle(d.primary, 0.5f, 0.55f, 0.36f)
        val w = size.width; val h = size.height
        val zig = Path().apply {
            moveTo(0.2f * w, 0.34f * h)
            lineTo(0.32f * w, 0.26f * h); lineTo(0.42f * w, 0.34f * h)
            lineTo(0.5f * w, 0.24f * h); lineTo(0.58f * w, 0.34f * h)
            lineTo(0.68f * w, 0.26f * h); lineTo(0.8f * w, 0.34f * h)
        }
        drawPath(zig, d.secondary, style = Stroke(width = u(0.04f), cap = StrokeCap.Round))
        oval(d.secondary, 0.37f, 0.5f, 0.2f, 0.17f)
        oval(d.secondary, 0.63f, 0.5f, 0.2f, 0.17f)
        oval(White, 0.37f, 0.5f, 0.16f, 0.13f * (if (f.wink) 0.2f else 1f))
        oval(White, 0.63f, 0.5f, 0.16f, 0.13f)
        eye(Dark, 0.38f, 0.51f, 0.05f, 0.06f, f, left = true, shine = false)
        eye(Dark, 0.62f, 0.51f, 0.05f, 0.06f, f, left = false, shine = false)
        drawArc(
            Color(0xFF4A148C), startAngle = 0f, sweepAngle = 180f, useCenter = true,
            topLeft = pt(0.36f, 0.6f), size = sz(0.28f, 0.2f)
        )
        rrect(White, 0.39f, 0.695f, 0.22f, 0.035f, 0.01f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}

/** Vigilante de jaqueta jeans, cabelo ruivo cacheado e óculos escuros. */
private fun DrawScope.drawVigia(d: CharacterDef, f: Face) {
    val o = Outfit(d.primary, Color(0xFF263238), d.primary, Color(0xFF5D4037))
    legsAndTorso(o)
    rrect(Color(0xFF37474F), 0.45f, 0.53f, 0.1f, 0.24f, 0.02f)
    tri(Color(0xFF64B5F6), 0.36f, 0.52f, 0.46f, 0.53f, 0.42f, 0.62f)
    tri(Color(0xFF64B5F6), 0.64f, 0.52f, 0.54f, 0.53f, 0.58f, 0.62f)
    head {
        circle(Skin, 0.5f, 0.55f, 0.31f)
        listOf(0.28f to 0.36f, 0.38f to 0.29f, 0.5f to 0.26f, 0.62f to 0.29f, 0.72f to 0.36f).forEach { (x, y) ->
            circle(d.secondary, x, y, 0.09f)
        }
        eye(Dark, 0.41f, 0.56f, 0.07f, 0.09f, f, left = true)
        eye(Dark, 0.59f, 0.56f, 0.07f, 0.09f, f, left = false)
        val y = 0.56f + f.shadesY
        rrect(Color(0xFF212121), 0.29f, y - 0.05f, 0.18f, 0.1f, 0.03f)
        rrect(Color(0xFF212121), 0.53f, y - 0.05f, 0.18f, 0.1f, 0.03f)
        line(Color(0xFF212121), 0.46f, y - 0.03f, 0.54f, y - 0.03f, 0.02f)
        rrect(Color(0xFF546E7A), 0.31f, y - 0.035f, 0.06f, 0.025f, 0.01f, alpha = 0.7f)
        rrect(Color(0xFF546E7A), 0.55f, y - 0.035f, 0.06f, 0.025f, 0.01f, alpha = 0.7f)
        arcLine(Dark, 0.54f, 0.7f, 0.12f, 0.05f, 10f, 120f, 0.02f)
        brows(d, f)
    }
    arms(o, f)
    prop(f, d)
}
