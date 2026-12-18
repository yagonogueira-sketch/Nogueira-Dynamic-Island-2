package com.seupacote.dynamicisland.characters

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import com.seupacote.dynamicisland.data.AvatarConfig
import com.seupacote.dynamicisland.data.AvatarPalettes
import com.seupacote.dynamicisland.data.at
import com.seupacote.dynamicisland.data.BeardStyle
import com.seupacote.dynamicisland.data.BodyType
import com.seupacote.dynamicisland.data.BottomStyle
import com.seupacote.dynamicisland.data.BrowStyle
import com.seupacote.dynamicisland.data.EarringStyle
import com.seupacote.dynamicisland.data.EyeShape
import com.seupacote.dynamicisland.data.FaceShape
import com.seupacote.dynamicisland.data.GlassesStyle
import com.seupacote.dynamicisland.data.HairStyle
import com.seupacote.dynamicisland.data.HeadwearStyle
import com.seupacote.dynamicisland.data.TopStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * Avatar 3D desenhado em vetor com sombreamento (gradientes, brilho e sombra),
 * no estilo "cabeção" dos avatares de redes sociais.
 * Coordenadas normalizadas: (0,0) canto superior esquerdo, (1,1) inferior direito.
 */

internal const val PI_F = PI.toFloat()

/** Pose e expressão num quadro da animação. */
internal data class Pose(
    val open: Float = 1f,        // abertura dos olhos (piscar)
    val eyeScale: Float = 1f,    // olhos arregalados
    val angry: Float = 0f,       // 0..1 bravo
    val happy: Float = 0f,       // 0..1 sorriso aberto
    val surprised: Float = 0f,   // 0..1 boca em "O"
    val wink: Boolean = false,
    val look: Float = 0f,        // -1 esquerda .. 1 direita
    val lookUp: Float = 0f,      // 0..1 olhando para cima
    val armL: Float = 12f,       // ângulo do braço (0 = para baixo, 90 = para o lado, 180 = para cima)
    val armR: Float = 12f,
    val thumb: Boolean = false,  // joinha na mão direita
    val phone: Boolean = false,  // celular na mão direita
    val heartHands: Boolean = false,
)

internal val White = Color.White
private val Ink = Color(0xFF1B1416)

// ------------------------------------------------------------------
// Helpers
// ------------------------------------------------------------------

internal fun DrawScope.pt(x: Float, y: Float) = Offset(x * size.width, y * size.height)
internal fun DrawScope.sz(w: Float, h: Float) = Size(w * size.width, h * size.height)
internal fun DrawScope.u(v: Float) = v * size.minDimension

private fun shade(c: Color, f: Float): Color = if (f >= 0f) lerp(c, Color.White, f) else lerp(c, Color.Black, -f)

private class PB(private val w: Float, private val h: Float) {
    val path = Path()
    fun m(x: Float, y: Float) = path.moveTo(x * w, y * h)
    fun l(x: Float, y: Float) = path.lineTo(x * w, y * h)
    fun q(x1: Float, y1: Float, x: Float, y: Float) = path.quadraticTo(x1 * w, y1 * h, x * w, y * h)
    fun cb(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
        path.cubicTo(x1 * w, y1 * h, x2 * w, y2 * h, x * w, y * h)
    fun close() = path.close()
}

private inline fun DrawScope.shape(block: PB.() -> Unit): Path = PB(size.width, size.height).apply(block).path

/** Preenche um caminho com gradiente de luz (canto superior esquerdo) e sombra (inferior direito). */
private fun DrawScope.fill3D(path: Path, c: Color, light: Float = 0.22f, dark: Float = 0.28f, alpha: Float = 1f) {
    val b = path.getBounds()
    drawPath(
        path,
        Brush.linearGradient(
            listOf(shade(c, light), c, shade(c, -dark)),
            start = Offset(b.left + b.width * 0.15f, b.top),
            end = Offset(b.right - b.width * 0.15f, b.bottom)
        ),
        alpha = alpha
    )
}

/** Elipse "esférica" com brilho. cx/cy = centro, rx/ry = raios (normalizados). */
private fun DrawScope.ball(c: Color, cx: Float, cy: Float, rx: Float, ry: Float, light: Float = 0.28f, dark: Float = 0.25f, alpha: Float = 1f) {
    drawOval(
        Brush.radialGradient(
            listOf(shade(c, light), c, shade(c, -dark)),
            center = pt(cx - rx * 0.35f, cy - ry * 0.4f),
            radius = u(max(rx, ry)) * 1.6f
        ),
        topLeft = pt(cx - rx, cy - ry), size = sz(rx * 2f, ry * 2f), alpha = alpha
    )
}

private fun DrawScope.oval(c: Color, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float = 1f) =
    drawOval(c, topLeft = pt(cx - rx, cy - ry), size = sz(rx * 2f, ry * 2f), alpha = alpha)

private fun DrawScope.dot(c: Color, cx: Float, cy: Float, r: Float, alpha: Float = 1f) =
    drawCircle(c, radius = u(r), center = pt(cx, cy), alpha = alpha)

private fun DrawScope.stroke(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, alpha: Float = 1f) =
    drawLine(c, pt(x1, y1), pt(x2, y2), strokeWidth = u(w), cap = StrokeCap.Round, alpha = alpha)

private fun DrawScope.arc(c: Color, cx: Float, cy: Float, rx: Float, ry: Float, start: Float, sweep: Float, w: Float, alpha: Float = 1f) =
    drawArc(
        c, startAngle = start, sweepAngle = sweep, useCenter = false,
        topLeft = pt(cx - rx, cy - ry), size = sz(rx * 2f, ry * 2f), alpha = alpha,
        style = Stroke(width = u(w), cap = StrokeCap.Round)
    )

private fun DrawScope.rrect3D(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float) {
    val p = Path().apply {
        addRoundRect(RoundRect(Rect(pt(x, y), sz(w, h)), CornerRadius(u(r), u(r))))
    }
    fill3D(p, c)
}

/** Estrela de 4 pontas (brilhos). Centro e raio em px. */
internal fun DrawScope.sparkle(c: Color, center: Offset, r: Float, alpha: Float = 1f) {
    val path = Path()
    for (i in 0 until 8) {
        val a = i * PI_F / 4f - PI_F / 2f
        val rr = if (i % 2 == 0) r else r * 0.3f
        val x = center.x + cos(a) * rr
        val y = center.y + sin(a) * rr
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, c, alpha = alpha.coerceIn(0f, 1f))
}

/** Coração (px). */
internal fun DrawScope.heart(c: Color, center: Offset, r: Float, alpha: Float = 1f) {
    val p = Path().apply {
        moveTo(center.x, center.y + r * 0.9f)
        cubicTo(center.x - r * 1.4f, center.y - r * 0.1f, center.x - r * 0.6f, center.y - r * 1.2f, center.x, center.y - r * 0.4f)
        cubicTo(center.x + r * 0.6f, center.y - r * 1.2f, center.x + r * 1.4f, center.y - r * 0.1f, center.x, center.y + r * 0.9f)
        close()
    }
    drawPath(
        p,
        Brush.radialGradient(listOf(shade(c, 0.35f), c, shade(c, -0.2f)), center = Offset(center.x - r * 0.4f, center.y - r * 0.4f), radius = r * 2f),
        alpha = alpha.coerceIn(0f, 1f)
    )
}

internal inline fun DrawScope.withAlpha(a: Float, block: DrawScope.() -> Unit) {
    val paint = Paint().apply { alpha = a.coerceIn(0f, 1f) }
    drawContext.canvas.saveLayer(Rect(-size.width * 4f, -size.height * 4f, size.width * 5f, size.height * 5f), paint)
    block()
    drawContext.canvas.restore()
}

// ------------------------------------------------------------------
// Medidas do corpo
// ------------------------------------------------------------------

private const val HX = 0.5f
private const val HY = 0.3f

private class Dims(cfg: AvatarConfig) {
    val female = cfg.body == BodyType.FEMALE
    val rx = when (cfg.face) { FaceShape.OVAL -> 0.188f; FaceShape.SQUARE -> 0.2f; else -> 0.203f }
    val ry = when (cfg.face) { FaceShape.OVAL -> 0.225f; else -> 0.213f }
    val shoulder = if (female) 0.165f else 0.2f
    val waist = if (female) 0.128f else 0.165f
    val armW = if (female) 0.062f else 0.075f
    val legW = if (female) 0.082f else 0.095f
    val eyeY = HY + 0.02f
    val eyeDx = 0.078f
    val mouthY = HY + 0.128f
}

private fun DrawScope.headPath(cfg: AvatarConfig, d: Dims): Path = when (cfg.face) {
    FaceShape.SQUARE -> Path().apply {
        addRoundRect(RoundRect(Rect(pt(HX - d.rx, HY - d.ry), sz(d.rx * 2f, d.ry * 2f)), CornerRadius(u(0.11f), u(0.11f))))
    }
    FaceShape.HEART -> shape {
        m(HX - d.rx, HY - 0.02f)
        cb(HX - d.rx, HY - d.ry * 1.3f, HX + d.rx, HY - d.ry * 1.3f, HX + d.rx, HY - 0.02f)
        cb(HX + d.rx, HY + d.ry * 0.55f, HX + d.rx * 0.35f, HY + d.ry, HX, HY + d.ry)
        cb(HX - d.rx * 0.35f, HY + d.ry, HX - d.rx, HY + d.ry * 0.55f, HX - d.rx, HY - 0.02f)
        close()
    }
    else -> Path().apply { addOval(Rect(pt(HX - d.rx, HY - d.ry), sz(d.rx * 2f, d.ry * 2f))) }
}

// ------------------------------------------------------------------
// Avatar completo
// ------------------------------------------------------------------

internal fun DrawScope.drawAvatar(cfg: AvatarConfig, pose: Pose) {
    val d = Dims(cfg)
    val skin = Color(AvatarPalettes.skin.at(cfg.skin))
    val hair = Color(AvatarPalettes.hair.at(cfg.hairColor))
    val topC = Color(AvatarPalettes.clothes.at(cfg.topColor))
    val bottomC = Color(AvatarPalettes.clothes.at(cfg.bottomColor))
    val shoeC = Color(AvatarPalettes.clothes.at(cfg.shoeColor))

    // sombra no chão
    oval(Color.Black, 0.5f, 0.972f, 0.24f, 0.022f, alpha = 0.22f)

    hairBack(cfg, d, hair)
    if (cfg.top == TopStyle.HOODIE) fill3D(shape {
        m(0.36f, 0.56f); q(0.5f, 0.47f, 0.64f, 0.56f); l(0.6f, 0.6f); q(0.5f, 0.55f, 0.4f, 0.6f); close()
    }, shade(topC, -0.15f))

    legs(cfg, d, skin, bottomC, shoeC)
    // pescoço
    fill3D(shape { m(0.455f, 0.47f); l(0.545f, 0.47f); l(0.55f, 0.56f); l(0.45f, 0.56f); close() }, shade(skin, -0.12f))
    torso(cfg, d, skin, topC, bottomC)
    arms(cfg, d, pose, skin, topC)
    head(cfg, d, pose, skin, hair, topC)
    hands(d, pose, skin)
}

// ------------------------------------------------------------------
// Pernas, tronco e braços
// ------------------------------------------------------------------

private fun DrawScope.legs(cfg: AvatarConfig, d: Dims, skin: Color, bottomC: Color, shoeC: Color) {
    val dress = cfg.top == TopStyle.DRESS
    val bottom = if (dress) BottomStyle.SKIRT else cfg.bottom
    val lx = 0.5f - 0.075f
    val rx = 0.5f + 0.075f
    val top = 0.75f
    val foot = 0.935f
    val legColor = when (bottom) {
        BottomStyle.SHORTS, BottomStyle.SKIRT -> skin
        else -> bottomC
    }
    for (x in listOf(lx, rx)) rrect3D(legColor, x - d.legW / 2f, top, d.legW, foot - top, 0.035f)
    when (bottom) {
        BottomStyle.SHORTS -> for (x in listOf(lx, rx)) rrect3D(bottomC, x - d.legW / 2f - 0.006f, top, d.legW + 0.012f, 0.085f, 0.025f)
        BottomStyle.JEANS -> for (x in listOf(lx, rx)) stroke(shade(bottomC, 0.3f), x + d.legW * 0.25f, top + 0.02f, x + d.legW * 0.25f, foot - 0.02f, 0.006f, alpha = 0.6f)
        BottomStyle.JOGGER -> for (x in listOf(lx, rx)) rrect3D(shade(bottomC, -0.2f), x - d.legW / 2f, foot - 0.03f, d.legW, 0.03f, 0.015f)
        else -> Unit
    }
    if (bottom != BottomStyle.SKIRT) rrect3D(bottomC, 0.5f - d.waist, 0.74f, d.waist * 2f, 0.06f, 0.03f)
    // sapatos
    for (x in listOf(lx, rx)) {
        ball(shoeC, x + 0.01f, 0.94f, 0.062f, 0.028f)
        stroke(Color.White, x - 0.045f, 0.962f, x + 0.065f, 0.962f, 0.01f, alpha = 0.8f)
    }
}

private fun DrawScope.torsoPath(d: Dims, bottomY: Float, flare: Float = 0f): Path = shape {
    val s = d.shoulder
    m(HX - s, 0.6f)
    q(HX - s, 0.535f, HX - s + 0.06f, 0.535f)
    l(HX + s - 0.06f, 0.535f)
    q(HX + s, 0.535f, HX + s, 0.6f)
    l(HX + d.waist + flare, bottomY)
    l(HX - d.waist - flare, bottomY)
    close()
}

private fun DrawScope.torso(cfg: AvatarConfig, d: Dims, skin: Color, c: Color, bottomC: Color) {
    val accent = if (c.luminance3() > 0.6f) Color(0xFF263238) else Color.White
    when (cfg.top) {
        TopStyle.DRESS -> {
            fill3D(torsoPath(d, 0.86f, flare = 0.07f), c)
            stroke(shade(c, -0.3f), HX - d.waist, 0.72f, HX + d.waist, 0.72f, 0.012f, alpha = 0.6f)
            arc(shade(c, -0.25f), HX, 0.54f, 0.06f, 0.03f, 0f, 180f, 0.01f)
        }
        else -> {
            if (cfg.top == TopStyle.CROP) {
                fill3D(torsoPath(d, 0.78f), skin)
                fill3D(torsoPath(d, 0.69f), c)
                dot(shade(skin, -0.3f), HX, 0.735f, 0.006f)
            } else {
                fill3D(torsoPath(d, 0.78f), c)
            }
            when (cfg.top) {
                TopStyle.TSHIRT, TopStyle.CROP -> arc(shade(c, -0.3f), HX, 0.535f, 0.055f, 0.03f, 0f, 180f, 0.012f)
                TopStyle.HOODIE -> {
                    fill3D(shape { m(0.42f, 0.69f); l(0.58f, 0.69f); l(0.6f, 0.76f); l(0.4f, 0.76f); close() }, shade(c, -0.12f))
                    stroke(White, 0.47f, 0.56f, 0.465f, 0.63f, 0.008f, alpha = 0.9f)
                    stroke(White, 0.53f, 0.56f, 0.535f, 0.63f, 0.008f, alpha = 0.9f)
                }
                TopStyle.JACKET, TopStyle.BLAZER -> {
                    val inner = if (cfg.top == TopStyle.BLAZER) Color(0xFFF5F5F5) else accent
                    fill3D(shape { m(0.455f, 0.535f); l(0.545f, 0.535f); l(0.53f, 0.78f); l(0.47f, 0.78f); close() }, inner)
                    fill3D(shape { m(0.455f, 0.535f); l(0.42f, 0.6f); l(0.47f, 0.66f); close() }, shade(c, 0.15f))
                    fill3D(shape { m(0.545f, 0.535f); l(0.58f, 0.6f); l(0.53f, 0.66f); close() }, shade(c, 0.15f))
                    if (cfg.top == TopStyle.BLAZER) dot(shade(c, -0.4f), 0.5f, 0.72f, 0.008f)
                }
                TopStyle.SHIRT_TIE -> {
                    val tie = if (c.red > 0.7f && c.green < 0.4f) Color(0xFF1A237E) else Color(0xFFB71C1C)
                    fill3D(shape { m(0.46f, 0.535f); l(0.5f, 0.57f); l(0.43f, 0.585f); close() }, shade(c, 0.25f))
                    fill3D(shape { m(0.54f, 0.535f); l(0.5f, 0.57f); l(0.57f, 0.585f); close() }, shade(c, 0.25f))
                    fill3D(shape { m(0.49f, 0.565f); l(0.51f, 0.565f); l(0.525f, 0.7f); l(0.5f, 0.73f); l(0.475f, 0.7f); close() }, tie)
                }
                TopStyle.SWEATER -> {
                    arc(shade(c, -0.25f), HX, 0.535f, 0.06f, 0.035f, 0f, 180f, 0.02f)
                    stroke(shade(c, -0.2f), HX - d.waist, 0.765f, HX + d.waist, 0.765f, 0.02f)
                }
                TopStyle.TANK -> {
                    fill3D(shape { m(HX - d.shoulder, 0.6f); q(HX - d.shoulder, 0.535f, HX - d.shoulder + 0.07f, 0.535f); l(HX - 0.07f, 0.535f); l(HX - 0.09f, 0.62f); close() }, skin)
                    fill3D(shape { m(HX + d.shoulder, 0.6f); q(HX + d.shoulder, 0.535f, HX + d.shoulder - 0.07f, 0.535f); l(HX + 0.07f, 0.535f); l(HX + 0.09f, 0.62f); close() }, skin)
                }
                TopStyle.JERSEY -> {
                    fill3D(shape { m(0.45f, 0.535f); l(0.5f, 0.6f); l(0.55f, 0.535f); close() }, accent)
                    stroke(accent, HX - d.shoulder + 0.02f, 0.6f, HX - d.waist + 0.005f, 0.77f, 0.015f, alpha = 0.9f)
                    stroke(accent, HX + d.shoulder - 0.02f, 0.6f, HX + d.waist - 0.005f, 0.77f, 0.015f, alpha = 0.9f)
                }
                else -> Unit
            }
        }
    }
    if (cfg.bottom == BottomStyle.SKIRT && cfg.top != TopStyle.DRESS) {
        fill3D(shape { m(HX - d.waist, 0.74f); l(HX + d.waist, 0.74f); l(HX + d.waist + 0.06f, 0.86f); l(HX - d.waist - 0.06f, 0.86f); close() }, bottomC)
    }
}

private fun Color.luminance3() = 0.299f * red + 0.587f * green + 0.114f * blue

private const val ARM_LEN = 0.19f
private const val SHOULDER_Y = 0.575f

private fun shoulderX(d: Dims, side: Float) = HX + side * (d.shoulder - 0.02f)

/** Posição normalizada da mão. side = -1 esquerda, 1 direita. */
private fun handPos(d: Dims, side: Float, angleDeg: Float): Offset {
    val a = angleDeg * PI_F / 180f
    return Offset(shoulderX(d, side) + side * sin(a) * ARM_LEN, SHOULDER_Y + cos(a) * ARM_LEN)
}

private fun DrawScope.arms(cfg: AvatarConfig, d: Dims, pose: Pose, skin: Color, topC: Color) {
    val sleeveFull = cfg.top in listOf(TopStyle.HOODIE, TopStyle.JACKET, TopStyle.SHIRT_TIE, TopStyle.BLAZER, TopStyle.SWEATER)
    val noSleeve = cfg.top == TopStyle.TANK || cfg.top == TopStyle.DRESS
    for (side in listOf(-1f, 1f)) {
        val ang = if (side < 0) pose.armL else pose.armR
        val sx = shoulderX(d, side)
        val h = handPos(d, side, ang)
        stroke(shade(skin, -0.05f), sx, SHOULDER_Y, h.x, h.y, d.armW)
        if (!noSleeve) {
            val t = if (sleeveFull) 0.9f else 0.45f
            val ex = sx + (h.x - sx) * t
            val ey = SHOULDER_Y + (h.y - SHOULDER_Y) * t
            stroke(topC, sx, SHOULDER_Y, ex, ey, d.armW + 0.012f)
            stroke(shade(topC, 0.25f), sx - side * 0.006f, SHOULDER_Y - 0.004f, ex - side * 0.006f, ey - 0.004f, d.armW * 0.35f, alpha = 0.5f)
        }
    }
}

private fun DrawScope.hands(d: Dims, pose: Pose, skin: Color) {
    for (side in listOf(-1f, 1f)) {
        val ang = if (side < 0) pose.armL else pose.armR
        val h = handPos(d, side, ang)
        ball(skin, h.x, h.y, 0.036f, 0.036f)
    }
    val r = handPos(d, 1f, pose.armR)
    if (pose.thumb) {
        ball(skin, r.x, r.y - 0.045f, 0.016f, 0.03f)
    }
    if (pose.phone) {
        rrect3D(Color(0xFF263238), r.x - 0.035f, r.y - 0.11f, 0.07f, 0.12f, 0.015f)
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF80DEEA), Color(0xFF7C4DFF))),
            topLeft = pt(r.x - 0.028f, r.y - 0.1f), size = sz(0.056f, 0.098f), cornerRadius = CornerRadius(u(0.01f), u(0.01f))
        )
        ball(Color(0xFFFFD7B5), r.x, r.y, 0.03f, 0.03f)
    }
    if (pose.heartHands) heart(Color(0xFFFF4081), pt(HX, 0.6f), u(0.06f))
}

// ------------------------------------------------------------------
// Cabeça
// ------------------------------------------------------------------

private fun DrawScope.head(cfg: AvatarConfig, d: Dims, pose: Pose, skin: Color, hair: Color, topC: Color) {
    // orelhas
    for (side in listOf(-1f, 1f)) ball(skin, HX + side * d.rx, HY + 0.025f, 0.034f, 0.045f, dark = 0.3f)
    val hp = headPath(cfg, d)
    drawPath(
        hp,
        Brush.radialGradient(
            listOf(shade(skin, 0.18f), skin, shade(skin, -0.22f)),
            center = pt(HX - 0.06f, HY - 0.08f), radius = u(0.32f)
        )
    )
    // sombra sob o cabelo / bochechas
    dot(Color(0xFFFF6E6E), HX - 0.12f, HY + 0.075f, 0.035f, alpha = 0.18f + 0.12f * pose.happy)
    dot(Color(0xFFFF6E6E), HX + 0.12f, HY + 0.075f, 0.035f, alpha = 0.18f + 0.12f * pose.happy)
    if (cfg.freckles) {
        listOf(-0.13f to 0.055f, -0.1f to 0.07f, -0.115f to 0.085f, 0.13f to 0.055f, 0.1f to 0.07f, 0.115f to 0.085f).forEach { (x, y) ->
            dot(Color(0xFF8D5A3B), HX + x, HY + y, 0.005f, alpha = 0.7f)
        }
    }
    if (pose.angry > 0.05f) drawPath(hp, Color(0xFFFF1744), alpha = 0.14f * pose.angry)

    eyes(cfg, d, pose)
    brows(cfg, d, pose, hair)
    // nariz
    arc(shade(skin, -0.28f), HX, HY + 0.075f, 0.022f, 0.012f, 20f, 140f, 0.009f, alpha = 0.8f)
    dot(White, HX - 0.008f, HY + 0.055f, 0.007f, alpha = 0.35f)

    beard(cfg, d, hp, hair)
    mouth(cfg, d, pose, skin)
    glasses(cfg, d)
    earrings(cfg, d)
    hairFront(cfg, d, hair)
    headwear(cfg, d, topC)
}

private fun DrawScope.eyes(cfg: AvatarConfig, d: Dims, pose: Pose) {
    val iris = Color(AvatarPalettes.eyes.at(cfg.eyeColor))
    val (w, h) = when (cfg.eyes) {
        EyeShape.ROUND -> 0.033f to 0.036f
        EyeShape.ALMOND -> 0.037f to 0.026f
        EyeShape.BIG -> 0.039f to 0.044f
        EyeShape.SLEEPY -> 0.034f to 0.022f
    }
    for (side in listOf(-1f, 1f)) {
        val cx = HX + side * d.eyeDx
        val cy = d.eyeY
        val winked = pose.wink && side < 0
        if (winked || pose.open < 0.25f) {
            arc(Ink, cx, cy, w, h * 0.7f, 20f, 140f, 0.009f)
            continue
        }
        val ww = w * pose.eyeScale
        val hh = h * pose.eyeScale * pose.open
        oval(White, cx, cy, ww, hh)
        val ir = minOf(ww, hh) * 0.72f
        val ix = cx + pose.look * ww * 0.35f
        val iy = cy - pose.lookUp * hh * 0.35f
        drawCircle(
            Brush.radialGradient(listOf(shade(iris, 0.35f), iris, shade(iris, -0.4f)), center = pt(ix, iy + ir * 0.3f), radius = u(ir)),
            radius = u(ir), center = pt(ix, iy)
        )
        dot(Ink, ix, iy, ir * 0.5f)
        dot(White, ix - ir * 0.35f, iy - ir * 0.4f, ir * 0.3f)
        // pálpebra / cílios
        arc(Ink, cx, cy, ww, hh, 195f, 150f, if (d.female) 0.011f else 0.008f)
        if (d.female) stroke(Ink, cx + side * ww * 0.95f, cy - hh * 0.4f, cx + side * (ww + 0.012f), cy - hh * 0.75f, 0.007f)
        if (cfg.eyes == EyeShape.SLEEPY) {
            drawOval(
                Color(AvatarPalettes.skin.at(cfg.skin)), topLeft = pt(cx - ww * 1.05f, cy - hh * 1.2f), size = sz(ww * 2.1f, hh * 1.1f)
            )
            stroke(Ink, cx - ww, cy - hh * 0.12f, cx + ww, cy - hh * 0.12f, 0.008f)
        }
    }
}

private fun DrawScope.brows(cfg: AvatarConfig, d: Dims, pose: Pose, hair: Color) {
    val c = shade(hair, -0.15f)
    val w = when (cfg.brows) { BrowStyle.THICK -> 0.016f; BrowStyle.THIN -> 0.007f; else -> 0.011f }
    val y = d.eyeY - 0.058f - 0.015f * pose.eyeScale.minus(1f).coerceAtLeast(0f) * 2f
    for (side in listOf(-1f, 1f)) {
        val cx = HX + side * d.eyeDx
        if (pose.angry > 0.05f) {
            stroke(c, cx - side * 0.035f, y + 0.012f * pose.angry, cx + side * 0.03f, y - 0.01f, w * 1.2f)
        } else if (cfg.brows == BrowStyle.ARCHED) {
            arc(c, cx, y + 0.012f, 0.036f, 0.02f, 200f, 140f, w)
        } else {
            arc(c, cx, y + 0.02f, 0.034f, 0.022f, 215f, 110f, w)
        }
    }
}

private fun DrawScope.mouth(cfg: AvatarConfig, d: Dims, pose: Pose, skin: Color) {
    val y = d.mouthY
    val lip = AvatarPalettes.lips.at(cfg.lipColor)
    val lipC = if (lip == 0L) shade(skin, -0.35f) else Color(lip)
    when {
        pose.surprised > 0.3f -> {
            oval(Color(0xFF5D1A1A), HX, y + 0.004f, 0.018f, 0.024f * pose.surprised)
            if (lip != 0L) drawOval(lipC, topLeft = pt(HX - 0.022f, y - 0.022f), size = sz(0.044f, 0.054f), style = Stroke(u(0.008f)))
        }
        pose.angry > 0.3f -> arc(Color(0xFF5D1A1A), HX, y + 0.02f, 0.03f, 0.015f, 200f, 140f, 0.01f)
        pose.happy > 0.3f -> {
            val mp = shape {
                m(HX - 0.042f, y - 0.006f)
                q(HX, y - 0.004f, HX + 0.042f, y - 0.006f)
                q(HX + 0.036f, y + 0.05f * pose.happy, HX, y + 0.05f * pose.happy)
                q(HX - 0.036f, y + 0.05f * pose.happy, HX - 0.042f, y - 0.006f)
                close()
            }
            drawPath(mp, Color(0xFF5D1A1A))
            clipPath(mp) {
                drawRect(White, topLeft = pt(HX - 0.05f, y - 0.01f), size = sz(0.1f, 0.016f))
                oval(Color(0xFFE57373), HX, y + 0.045f * pose.happy, 0.025f, 0.015f)
            }
            if (lip != 0L) drawPath(mp, lipC, style = Stroke(u(0.007f)))
        }
        else -> {
            if (lip != 0L) {
                oval(lipC, HX, y + 0.004f, 0.03f, 0.012f)
                oval(shade(lipC, 0.25f), HX, y + 0.008f, 0.02f, 0.006f, alpha = 0.6f)
                arc(shade(lipC, -0.35f), HX, y - 0.004f, 0.03f, 0.012f, 20f, 140f, 0.005f)
            } else {
                arc(Color(0xFF6D2A2A), HX, y - 0.008f, 0.032f, 0.02f, 25f, 130f, 0.009f)
            }
        }
    }
}

private fun DrawScope.beard(cfg: AvatarConfig, d: Dims, head: Path, hair: Color) {
    val c = shade(hair, -0.05f)
    val chinY = HY + d.ry
    when (cfg.beard) {
        BeardStyle.NONE -> Unit
        BeardStyle.STUBBLE -> clipPath(head) {
            drawRect(c, topLeft = pt(0f, HY + 0.045f), size = sz(1f, 0.3f), alpha = 0.22f)
            drawOval(Color(AvatarPalettes.skin.at(cfg.skin)), topLeft = pt(HX - 0.075f, HY + 0.035f), size = sz(0.15f, 0.06f), alpha = 0.7f)
        }
        BeardStyle.MUSTACHE -> mustache(d, c)
        BeardStyle.GOATEE -> {
            mustache(d, c)
            fill3D(shape { m(HX - 0.035f, d.mouthY + 0.02f); q(HX, d.mouthY + 0.1f, HX + 0.035f, d.mouthY + 0.02f); q(HX, d.mouthY + 0.04f, HX - 0.035f, d.mouthY + 0.02f); close() }, c)
        }
        BeardStyle.CHIN_STRAP -> clipPath(head) {
            drawOval(c, topLeft = pt(HX - d.rx, HY - d.ry + 0.02f), size = sz(d.rx * 2f, d.ry * 2f), style = Stroke(u(0.03f)), alpha = 0.95f)
            drawRect(Color(AvatarPalettes.skin.at(cfg.skin)), topLeft = pt(0f, 0f), size = sz(1f, HY - 0.005f))
        }
        BeardStyle.FULL, BeardStyle.LONG -> {
            val extra = if (cfg.beard == BeardStyle.LONG) 0.09f else 0.025f
            val p = shape {
                m(HX - d.rx, HY - 0.01f)
                q(HX - d.rx + 0.005f, HY + 0.1f, HX - 0.07f, chinY - 0.005f)
                q(HX, chinY + extra * 2f, HX + 0.07f, chinY - 0.005f)
                q(HX + d.rx - 0.005f, HY + 0.1f, HX + d.rx, HY - 0.01f)
                l(HX + d.rx - 0.03f, HY - 0.01f)
                q(HX + 0.09f, HY + 0.09f, HX, HY + 0.095f)
                q(HX - 0.09f, HY + 0.09f, HX - d.rx + 0.03f, HY - 0.01f)
                close()
            }
            fill3D(p, c)
            mustache(d, c)
        }
    }
}

private fun DrawScope.mustache(d: Dims, c: Color) {
    val y = d.mouthY - 0.02f
    fill3D(shape {
        m(HX, y - 0.004f)
        q(HX - 0.03f, y - 0.018f, HX - 0.052f, y + 0.012f)
        q(HX - 0.03f, y + 0.004f, HX, y + 0.008f)
        q(HX + 0.03f, y + 0.004f, HX + 0.052f, y + 0.012f)
        q(HX + 0.03f, y - 0.018f, HX, y - 0.004f)
        close()
    }, c)
}

private fun DrawScope.glasses(cfg: AvatarConfig, d: Dims) {
    val y = d.eyeY
    val frame = Color(0xFF212121)
    when (cfg.glasses) {
        GlassesStyle.NONE -> return
        GlassesStyle.ROUND -> for (s in listOf(-1f, 1f)) {
            drawCircle(frame, radius = u(0.047f), center = pt(HX + s * d.eyeDx, y), style = Stroke(u(0.009f)))
            dot(White, HX + s * d.eyeDx, y, 0.045f, alpha = 0.12f)
        }
        GlassesStyle.SQUARE -> for (s in listOf(-1f, 1f)) {
            drawRoundRect(frame, topLeft = pt(HX + s * d.eyeDx - 0.05f, y - 0.037f), size = sz(0.1f, 0.074f), cornerRadius = CornerRadius(u(0.015f), u(0.015f)), style = Stroke(u(0.011f)))
        }
        GlassesStyle.CAT -> for (s in listOf(-1f, 1f)) {
            val cx = HX + s * d.eyeDx
            drawPath(shape {
                m(cx - s * 0.04f, y + 0.02f); q(cx, y + 0.045f, cx + s * 0.045f, y + 0.015f)
                l(cx + s * 0.058f, y - 0.045f); q(cx, y - 0.04f, cx - s * 0.048f, y - 0.02f); close()
            }, Color(0xFF880E4F), style = Stroke(u(0.01f)))
        }
        GlassesStyle.SUN -> for (s in listOf(-1f, 1f)) {
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF37474F), Color(0xFF0D0D0D)), startY = u(y - 0.04f), endY = u(y + 0.04f)),
                topLeft = pt(HX + s * d.eyeDx - 0.052f, y - 0.038f), size = sz(0.104f, 0.078f), cornerRadius = CornerRadius(u(0.025f), u(0.025f))
            )
            stroke(White, HX + s * d.eyeDx - 0.03f, y - 0.02f, HX + s * d.eyeDx - 0.012f, y - 0.03f, 0.007f, alpha = 0.6f)
        }
    }
    stroke(frame, HX - d.eyeDx + 0.045f, y - 0.008f, HX + d.eyeDx - 0.045f, y - 0.008f, 0.008f)
    stroke(frame, HX - d.eyeDx - 0.048f, y - 0.01f, HX - d.rx + 0.005f, y - 0.005f, 0.007f)
    stroke(frame, HX + d.eyeDx + 0.048f, y - 0.01f, HX + d.rx - 0.005f, y - 0.005f, 0.007f)
}

private fun DrawScope.earrings(cfg: AvatarConfig, d: Dims) {
    val gold = Color(0xFFFFC94A)
    for (s in listOf(-1f, 1f)) {
        val x = HX + s * (d.rx + 0.005f)
        val y = HY + 0.07f
        when (cfg.earrings) {
            EarringStyle.NONE -> Unit
            EarringStyle.STUD -> ball(Color(0xFFE0F7FA), x, y, 0.011f, 0.011f, light = 0.6f)
            EarringStyle.HOOP -> drawCircle(gold, radius = u(0.022f), center = pt(x, y + 0.02f), style = Stroke(u(0.007f)))
        }
    }
}

// ------------------------------------------------------------------
// Cabelo
// ------------------------------------------------------------------

/** Parte de trás do cabelo (atrás da cabeça e do corpo). */
private fun DrawScope.hairBack(cfg: AvatarConfig, d: Dims, c: Color) {
    val rx = d.rx
    when (cfg.hair) {
        HairStyle.LONG, HairStyle.WAVY -> {
            val wave = if (cfg.hair == HairStyle.WAVY) 0.025f else 0f
            fill3D(shape {
                m(HX - rx - 0.02f, HY - 0.05f)
                cb(HX - rx - 0.05f, HY + 0.15f, HX - rx - 0.03f - wave, 0.55f, HX - rx + 0.01f, 0.64f)
                q(HX, 0.67f + wave, HX + rx - 0.01f, 0.64f)
                cb(HX + rx + 0.03f + wave, 0.55f, HX + rx + 0.05f, HY + 0.15f, HX + rx + 0.02f, HY - 0.05f)
                close()
            }, shade(c, -0.12f))
        }
        HairStyle.BOB -> fill3D(shape {
            m(HX - rx - 0.035f, HY - 0.05f)
            q(HX - rx - 0.05f, HY + 0.12f, HX - rx + 0.01f, HY + 0.15f)
            l(HX + rx - 0.01f, HY + 0.15f)
            q(HX + rx + 0.05f, HY + 0.12f, HX + rx + 0.035f, HY - 0.05f)
            close()
        }, shade(c, -0.12f))
        HairStyle.AFRO -> ball(c, HX, HY - 0.06f, 0.3f, 0.27f, light = 0.15f)
        HairStyle.CURLY -> for (i in 0 until 9) {
            val a = PI_F * (0.95f + i * 0.14f)
            ball(c, HX + cos(a) * (rx + 0.03f), HY - 0.02f + sin(a) * (d.ry + 0.02f) * 0.95f, 0.06f, 0.06f, light = 0.2f)
        }
        HairStyle.PONYTAIL -> {
            fill3D(shape {
                m(HX + rx - 0.04f, HY - 0.1f)
                cb(HX + rx + 0.12f, HY - 0.05f, HX + rx + 0.1f, HY + 0.2f, HX + rx + 0.02f, 0.56f)
                q(HX + rx + 0.01f, HY + 0.12f, HX + rx - 0.06f, HY - 0.04f)
                close()
            }, c)
        }
        HairStyle.MAN_BUN -> ball(c, HX + 0.02f, HY - d.ry - 0.005f, 0.055f, 0.045f)
        HairStyle.BUN -> ball(c, HX, HY - d.ry - 0.04f, 0.075f, 0.065f)
        HairStyle.PIGTAILS -> for (s in listOf(-1f, 1f)) {
            fill3D(shape {
                m(HX + s * (rx - 0.01f), HY - 0.08f)
                cb(HX + s * (rx + 0.14f), HY - 0.06f, HX + s * (rx + 0.13f), HY + 0.16f, HX + s * (rx + 0.06f), HY + 0.24f)
                q(HX + s * (rx + 0.04f), HY + 0.05f, HX + s * (rx - 0.02f), HY - 0.02f)
                close()
            }, c)
        }
        else -> Unit
    }
}

/** Topo do cabelo, que cobre a testa (desenhado por cima da cabeça). */
private fun DrawScope.cap(d: Dims, c: Color, hairlineY: Float, sideY: Float, alpha: Float = 1f, part: Float = 0f) {
    val rx = d.rx
    fill3D(shape {
        m(HX - rx - 0.012f, sideY)
        cb(HX - rx - 0.03f, HY - d.ry - 0.075f, HX + rx + 0.03f, HY - d.ry - 0.075f, HX + rx + 0.012f, sideY)
        l(HX + rx - 0.012f, sideY)
        q(HX + rx - 0.025f, hairlineY, HX + 0.06f + part, hairlineY)
        q(HX + part, hairlineY + 0.02f, HX - 0.06f + part, hairlineY)
        q(HX - rx + 0.025f, hairlineY, HX - rx + 0.012f, sideY)
        close()
    }, c, alpha = alpha)
}

private fun DrawScope.hairFront(cfg: AvatarConfig, d: Dims, c: Color) {
    val rx = d.rx
    val top = HY - d.ry
    when (cfg.hair) {
        HairStyle.BALD -> dot(White, HX - 0.06f, top + 0.05f, 0.03f, alpha = 0.18f)
        HairStyle.BUZZ -> cap(d, c, HY - 0.13f, HY - 0.03f, alpha = 0.6f)
        HairStyle.SHORT -> {
            cap(d, c, HY - 0.11f, HY + 0.0f)
            fill3D(shape { m(HX - 0.08f, HY - 0.12f); q(HX - 0.02f, HY - 0.06f, HX + 0.05f, HY - 0.1f); q(HX, HY - 0.15f, HX - 0.08f, HY - 0.12f); close() }, c)
        }
        HairStyle.SIDE_PART -> {
            cap(d, c, HY - 0.1f, HY + 0.01f, part = -0.05f)
            fill3D(shape { m(HX - rx, HY - 0.06f); q(HX - 0.05f, HY - 0.2f, HX + rx - 0.02f, HY - 0.11f); q(HX - 0.02f, HY - 0.13f, HX - rx, HY - 0.06f); close() }, shade(c, 0.08f))
            stroke(shade(c, -0.35f), HX - 0.06f, top + 0.01f, HX - 0.05f, HY - 0.12f, 0.006f, alpha = 0.7f)
        }
        HairStyle.SPIKY -> {
            cap(d, c, HY - 0.11f, HY + 0.0f)
            for (i in 0 until 6) {
                val x = HX - rx + 0.03f + i * (rx * 2f - 0.06f) / 5f
                fill3D(shape { m(x - 0.04f, top + 0.05f); l(x + (i - 2.5f) * 0.008f, top - 0.06f); l(x + 0.04f, top + 0.05f); close() }, c)
            }
        }
        HairStyle.QUIFF -> {
            cap(d, c, HY - 0.11f, HY + 0.0f)
            ball(c, HX - 0.02f, top + 0.01f, 0.14f, 0.065f, light = 0.3f)
        }
        HairStyle.MOHAWK -> {
            cap(d, c, HY - 0.13f, HY - 0.05f, alpha = 0.35f)
            fill3D(shape { m(HX - 0.045f, HY - 0.12f); q(HX - 0.06f, top - 0.1f, HX, top - 0.12f); q(HX + 0.06f, top - 0.1f, HX + 0.045f, HY - 0.12f); close() }, c)
        }
        HairStyle.CURLY, HairStyle.AFRO -> {
            cap(d, c, HY - 0.11f, HY - 0.01f)
            for (i in 0 until 7) {
                val x = HX - rx + 0.02f + i * (rx * 2f - 0.04f) / 6f
                ball(c, x, HY - 0.115f + if (i % 2 == 0) 0f else 0.012f, 0.035f, 0.032f, light = 0.3f)
            }
        }
        HairStyle.MAN_BUN, HairStyle.PONYTAIL, HairStyle.BUN -> {
            cap(d, c, HY - 0.12f, HY - 0.01f)
            stroke(shade(c, 0.25f), HX - 0.1f, top + 0.03f, HX + 0.06f, top + 0.02f, 0.005f, alpha = 0.5f)
            if (cfg.hair == HairStyle.PONYTAIL) ball(Color(0xFFEC407A), HX + rx + 0.0f, HY - 0.07f, 0.02f, 0.02f)
        }
        HairStyle.BOB -> {
            cap(d, c, HY - 0.075f, HY + 0.13f)
            stroke(shade(c, 0.2f), HX - 0.1f, HY - 0.075f, HX + 0.1f, HY - 0.075f, 0.01f, alpha = 0.4f)
        }
        HairStyle.LONG, HairStyle.WAVY, HairStyle.BRAIDS, HairStyle.PIGTAILS -> {
            // repartido no meio com mechas emoldurando o rosto
            fill3D(shape {
                m(HX - rx - 0.015f, HY + 0.17f)
                cb(HX - rx - 0.035f, top - 0.07f, HX + rx + 0.035f, top - 0.07f, HX + rx + 0.015f, HY + 0.17f)
                q(HX + rx - 0.02f, HY + 0.05f, HX + rx - 0.04f, HY - 0.04f)
                q(HX + 0.05f, HY - 0.1f, HX, top + 0.035f)
                q(HX - 0.05f, HY - 0.1f, HX - rx + 0.04f, HY - 0.04f)
                q(HX - rx + 0.02f, HY + 0.05f, HX - rx - 0.015f, HY + 0.17f)
                close()
            }, c)
            if (cfg.hair == HairStyle.BRAIDS) {
                for (s in listOf(-1f, 1f)) for (k in 0 until 6) {
                    ball(c, HX + s * (rx - 0.005f), HY + 0.17f + k * 0.065f, 0.032f, 0.036f, light = 0.3f)
                }
            }
            if (cfg.hair == HairStyle.PIGTAILS) for (s in listOf(-1f, 1f)) ball(Color(0xFFFFCA28), HX + s * (rx - 0.005f), HY - 0.07f, 0.018f, 0.018f)
        }
    }
}

private fun DrawScope.headwear(cfg: AvatarConfig, d: Dims, topC: Color) {
    val rx = d.rx
    val top = HY - d.ry
    val c = if (topC.luminance3() > 0.85f) Color(0xFF263238) else topC
    when (cfg.headwear) {
        HeadwearStyle.NONE -> Unit
        HeadwearStyle.CAP -> {
            fill3D(shape {
                m(HX - rx - 0.01f, HY - 0.07f)
                cb(HX - rx - 0.02f, top - 0.07f, HX + rx + 0.02f, top - 0.07f, HX + rx + 0.01f, HY - 0.07f)
                close()
            }, c)
            ball(shade(c, -0.15f), HX - 0.02f, HY - 0.075f, rx + 0.06f, 0.028f, light = 0.15f)
            dot(shade(c, 0.3f), HX, top - 0.01f, 0.012f)
        }
        HeadwearStyle.BEANIE -> {
            fill3D(shape {
                m(HX - rx - 0.015f, HY - 0.06f)
                cb(HX - rx - 0.02f, top - 0.09f, HX + rx + 0.02f, top - 0.09f, HX + rx + 0.015f, HY - 0.06f)
                close()
            }, c)
            rrect3D(shade(c, -0.12f), HX - rx - 0.02f, HY - 0.1f, (rx + 0.02f) * 2f, 0.055f, 0.025f)
            ball(shade(c, 0.2f), HX, top - 0.05f, 0.04f, 0.04f)
        }
        HeadwearStyle.HEADPHONES -> {
            drawArc(
                Color(0xFF263238), 180f, 180f, false,
                topLeft = pt(HX - rx - 0.02f, top - 0.04f), size = sz((rx + 0.02f) * 2f, d.ry * 2f),
                style = Stroke(u(0.022f), cap = StrokeCap.Round)
            )
            for (s in listOf(-1f, 1f)) ball(c, HX + s * (rx + 0.01f), HY + 0.02f, 0.035f, 0.055f)
        }
        HeadwearStyle.BANDANA -> {
            rrect3D(c, HX - rx - 0.005f, HY - 0.12f, (rx + 0.005f) * 2f, 0.045f, 0.02f)
            ball(c, HX + rx + 0.02f, HY - 0.1f, 0.025f, 0.02f)
        }
    }
}
