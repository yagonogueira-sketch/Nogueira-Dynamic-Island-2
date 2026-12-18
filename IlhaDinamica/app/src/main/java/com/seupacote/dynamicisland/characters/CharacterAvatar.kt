package com.seupacote.dynamicisland.characters

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.seupacote.dynamicisland.data.CustomCharacterType
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.Reaction
import java.io.File
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Avatar do personagem com:
 *  - animação "idle" (respira e pisca)
 *  - animação curta de reação sempre que [reactionTick] muda (nova notificação / toque)
 */
@Composable
fun CharacterAvatar(
    settings: IslandSettings,
    size: Dp,
    reactionTick: Int,
    modifier: Modifier = Modifier,
    characterIdOverride: String? = null,
    /** Atraso da reação (usado no modo equipe para as aranhas descerem uma após a outra). */
    reactionDelayMs: Long = 0L,
) {
    val characterId = characterIdOverride ?: settings.characterId
    val isCustom = characterId == CUSTOM_CHARACTER_ID && settings.customCharacterPath != null
    val def = Characters.byId(characterId)
    val reaction = if (characterId == CUSTOM_CHARACTER_ID) settings.customReaction else def.reaction

    val progress = remember { Animatable(1f) }
    LaunchedEffect(reactionTick) {
        if (reactionTick > 0) {
            progress.snapTo(0f)
            if (reactionDelayMs > 0) delay(reactionDelayMs)
            val duration = if (reaction == Reaction.DESCEND) 1700 else 850
            progress.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
        }
    }

    val idle = rememberInfiniteTransition(label = "idle")
    val breath by idle.animateFloat(
        initialValue = 0.97f, targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse), label = "breath"
    )
    val eyeOpen by idle.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                1f at 3800
                0.08f at 3920
                1f at 4050
            }
        ),
        label = "blink"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                applyReaction(reaction, progress.value, this.size.minDimension)
                scaleX *= breath
                scaleY *= breath
            },
        contentAlignment = Alignment.Center
    ) {
        if (isCustom) {
            val path = settings.customCharacterPath!!
            when (settings.customCharacterType) {
                CustomCharacterType.LOTTIE -> {
                    val composition by rememberLottieComposition(LottieCompositionSpec.File(path))
                    LottieAnimation(
                        composition = composition,
                        iterations = LottieConstants.IterateForever,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> AsyncImage(
                    model = File(path),
                    contentDescription = settings.customCharacterName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                )
            }
        } else {
            val p = progress.value
            val fx = if (p < 1f) sin(p * PI.toFloat()) else 0f
            Canvas(Modifier.fillMaxSize()) { drawCharacter(def, eyeOpen, fx, p) }
        }
    }
}

private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)

private fun GraphicsLayerScope.applyReaction(r: Reaction, p: Float, px: Float) {
    if (p >= 1f) return
    val pi = PI.toFloat()
    val decay = 1f - p
    when (r) {
        Reaction.BOUNCE -> translationY = -abs(sin(p * pi * 2f)) * decay * px * 0.35f
        Reaction.SPIN -> rotationZ = 360f * easeOut(p)
        Reaction.SHAKE -> rotationZ = sin(p * pi * 8f) * decay * 18f
        Reaction.PULSE -> {
            val k = 1f + sin(p * pi) * 0.3f
            scaleX = k; scaleY = k
        }
        Reaction.FLIP -> {
            cameraDistance = 12f * density
            rotationY = 360f * easeOut(p)
        }
        Reaction.FLOAT -> {
            translationY = -sin(p * pi) * px * 0.25f
            alpha = 1f - sin(p * pi) * 0.5f
        }
        Reaction.SQUASH -> {
            val k = sin(p * pi * 4f) * decay * 0.25f
            scaleX = 1f + k; scaleY = 1f - k
        }
        Reaction.DESCEND -> {
            // Desce pela teia (com quiquezinho), balança e fica pendurado apontando para cima
            val t = (p / 0.4f).coerceAtMost(1f)
            val c1 = 1.70158f
            val c3 = c1 + 1f
            val back = 1f + c3 * (t - 1f) * (t - 1f) * (t - 1f) + c1 * (t - 1f) * (t - 1f)
            translationY = -(1f - back) * px * 1.4f
            rotationZ = if (p > 0.4f) sin((p - 0.4f) * pi * 4f) * (1f - p) * 10f else 0f
        }
        Reaction.WOBBLE -> {
            rotationZ = sin(p * pi * 5f) * decay * 14f
            translationX = sin(p * pi * 5f) * decay * px * 0.08f
        }
    }
}

// ------------------------------------------------------------------
// Desenho vetorial dos personagens (coordenadas normalizadas 0..1)
// ------------------------------------------------------------------

private val Dark = Color(0xFF14141C)
private val White = Color.White

private fun DrawScope.pt(x: Float, y: Float) = Offset(x * size.width, y * size.height)
private fun DrawScope.sz(w: Float, h: Float) = Size(w * size.width, h * size.height)
private fun DrawScope.u(v: Float) = v * size.minDimension

private fun DrawScope.oval(c: Color, cx: Float, cy: Float, w: Float, h: Float, alpha: Float = 1f) =
    drawOval(c, topLeft = pt(cx - w / 2, cy - h / 2), size = sz(w, h), alpha = alpha)

private fun DrawScope.circle(c: Color, cx: Float, cy: Float, r: Float, alpha: Float = 1f) =
    drawCircle(c, radius = u(r), center = pt(cx, cy), alpha = alpha)

private fun DrawScope.rrect(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(c, topLeft = pt(x, y), size = sz(w, h), cornerRadius = CornerRadius(u(r), u(r)))

private fun DrawScope.tri(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    val path = Path().apply {
        moveTo(x1 * size.width, y1 * size.height)
        lineTo(x2 * size.width, y2 * size.height)
        lineTo(x3 * size.width, y3 * size.height)
        close()
    }
    drawPath(path, c)
}

private fun DrawScope.arcLine(c: Color, cx: Float, cy: Float, w: Float, h: Float, start: Float, sweep: Float, stroke: Float) =
    drawArc(
        c, startAngle = start, sweepAngle = sweep, useCenter = false,
        topLeft = pt(cx - w / 2, cy - h / 2), size = sz(w, h),
        style = Stroke(width = u(stroke), cap = StrokeCap.Round)
    )

private fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, stroke: Float) =
    drawLine(c, pt(x1, y1), pt(x2, y2), strokeWidth = u(stroke), cap = StrokeCap.Round)

/** Olho oval que "pisca" achatando a altura. */
private fun DrawScope.eye(c: Color, cx: Float, cy: Float, w: Float, h: Float, open: Float, shine: Boolean = true) {
    val hh = (h * open).coerceAtLeast(0.015f)
    oval(c, cx, cy, w, hh)
    if (shine && open > 0.5f) circle(White, cx - w * 0.18f, cy - hh * 0.2f, w * 0.18f)
}

/** [p] = progresso da reação (0..1; 1 = parado). */
fun DrawScope.drawCharacter(def: CharacterDef, open: Float, fx: Float, p: Float = 1f) {
    when (def.id) {
        "tece", "pulinho", "tita" -> drawSpider(def, open, p)
        "byte" -> drawByte(def, open, fx)
        "mochi" -> drawMochi(def, open)
        "boo" -> drawBoo(def, open)
        "draco" -> drawDraco(def, open, fx)
        "kitsune" -> drawKitsu(def, open)
        "slime" -> drawGloop(def, open)
        "zorb" -> drawZorb(def, open)
        "kage" -> drawKage(def, open)
        else -> drawByte(def, open, fx)
    }
}

private fun DrawScope.drawByte(d: CharacterDef, open: Float, fx: Float) {
    line(d.secondary, 0.5f, 0.24f, 0.5f, 0.11f, 0.04f)
    circle(d.secondary, 0.5f, 0.1f, 0.08f, alpha = 0.25f + 0.6f * fx)
    circle(d.secondary, 0.5f, 0.1f, 0.055f)
    rrect(d.secondary, 0.07f, 0.42f, 0.08f, 0.2f, 0.03f)
    rrect(d.secondary, 0.85f, 0.42f, 0.08f, 0.2f, 0.03f)
    rrect(d.primary, 0.13f, 0.22f, 0.74f, 0.62f, 0.2f)
    rrect(Color(0xFF0B1A2A), 0.21f, 0.32f, 0.58f, 0.4f, 0.13f)
    val eh = 0.15f * open.coerceAtLeast(0.1f)
    rrect(d.primary, 0.33f, 0.5f - eh / 2, 0.1f, eh, 0.04f)
    rrect(d.primary, 0.57f, 0.5f - eh / 2, 0.1f, eh, 0.04f)
    arcLine(d.primary, 0.5f, 0.6f, 0.16f, 0.08f, 20f, 140f, 0.03f)
}

private fun DrawScope.drawMochi(d: CharacterDef, open: Float) {
    val inner = Color(0xFFFFC1D6)
    tri(d.primary, 0.16f, 0.46f, 0.22f, 0.08f, 0.47f, 0.3f)
    tri(d.primary, 0.84f, 0.46f, 0.78f, 0.08f, 0.53f, 0.3f)
    tri(inner, 0.22f, 0.38f, 0.25f, 0.17f, 0.4f, 0.3f)
    tri(inner, 0.78f, 0.38f, 0.75f, 0.17f, 0.6f, 0.3f)
    circle(d.primary, 0.5f, 0.57f, 0.36f)
    eye(d.secondary, 0.36f, 0.55f, 0.13f, 0.18f, open)
    eye(d.secondary, 0.64f, 0.55f, 0.13f, 0.18f, open)
    oval(Color(0xFFFF4F7B), 0.24f, 0.68f, 0.12f, 0.06f, alpha = 0.45f)
    oval(Color(0xFFFF4F7B), 0.76f, 0.68f, 0.12f, 0.06f, alpha = 0.45f)
    arcLine(d.secondary, 0.465f, 0.69f, 0.07f, 0.06f, 0f, 180f, 0.022f)
    arcLine(d.secondary, 0.535f, 0.69f, 0.07f, 0.06f, 0f, 180f, 0.022f)
}

private fun DrawScope.drawBoo(d: CharacterDef, open: Float) {
    val w = size.width; val h = size.height
    val body = Path().apply {
        moveTo(0.16f * w, 0.52f * h)
        cubicTo(0.16f * w, 0.1f * h, 0.84f * w, 0.1f * h, 0.84f * w, 0.52f * h)
        lineTo(0.84f * w, 0.86f * h)
        quadraticTo(0.755f * w, 0.76f * h, 0.67f * w, 0.86f * h)
        quadraticTo(0.585f * w, 0.96f * h, 0.5f * w, 0.86f * h)
        quadraticTo(0.415f * w, 0.76f * h, 0.33f * w, 0.86f * h)
        quadraticTo(0.245f * w, 0.96f * h, 0.16f * w, 0.86f * h)
        close()
    }
    drawPath(body, d.primary)
    eye(Dark, 0.38f, 0.46f, 0.1f, 0.16f, open)
    eye(Dark, 0.62f, 0.46f, 0.1f, 0.16f, open)
    oval(d.secondary, 0.27f, 0.58f, 0.1f, 0.05f, alpha = 0.45f)
    oval(d.secondary, 0.73f, 0.58f, 0.1f, 0.05f, alpha = 0.45f)
    oval(Dark, 0.5f, 0.62f, 0.08f, 0.1f)
}

private fun DrawScope.drawDraco(d: CharacterDef, open: Float, fx: Float) {
    tri(d.secondary, 0.26f, 0.32f, 0.2f, 0.05f, 0.42f, 0.24f)
    tri(d.secondary, 0.74f, 0.32f, 0.8f, 0.05f, 0.58f, 0.24f)
    circle(d.primary, 0.5f, 0.54f, 0.34f)
    oval(Color(0xFFA5D6A7), 0.5f, 0.7f, 0.42f, 0.24f)
    circle(Color(0xFF1B5E20), 0.44f, 0.68f, 0.02f)
    circle(Color(0xFF1B5E20), 0.56f, 0.68f, 0.02f)
    circle(White, 0.36f, 0.45f, 0.085f)
    circle(White, 0.64f, 0.45f, 0.085f)
    eye(Dark, 0.37f, 0.46f, 0.07f, 0.1f, open)
    eye(Dark, 0.63f, 0.46f, 0.07f, 0.1f, open)
    if (fx > 0.02f) {
        circle(Color(0xFFFF6D00), 0.5f, 0.9f, 0.1f * fx, alpha = 0.9f)
        circle(Color(0xFFFFEA00), 0.5f, 0.9f, 0.055f * fx)
    }
}

private fun DrawScope.drawKitsu(d: CharacterDef, open: Float) {
    tri(d.primary, 0.12f, 0.52f, 0.17f, 0.04f, 0.46f, 0.3f)
    tri(d.primary, 0.88f, 0.52f, 0.83f, 0.04f, 0.54f, 0.3f)
    tri(Dark, 0.165f, 0.16f, 0.17f, 0.04f, 0.24f, 0.12f)
    tri(Dark, 0.835f, 0.16f, 0.83f, 0.04f, 0.76f, 0.12f)
    circle(d.primary, 0.5f, 0.56f, 0.33f)
    oval(d.secondary, 0.5f, 0.72f, 0.5f, 0.3f)
    if (open > 0.5f) {
        arcLine(Dark, 0.37f, 0.52f, 0.13f, 0.1f, 200f, 140f, 0.028f)
        arcLine(Dark, 0.63f, 0.52f, 0.13f, 0.1f, 200f, 140f, 0.028f)
    } else {
        line(Dark, 0.31f, 0.5f, 0.43f, 0.5f, 0.024f)
        line(Dark, 0.57f, 0.5f, 0.69f, 0.5f, 0.024f)
    }
    circle(Dark, 0.5f, 0.64f, 0.03f)
    arcLine(Dark, 0.5f, 0.7f, 0.1f, 0.05f, 20f, 140f, 0.018f)
}

private fun DrawScope.drawGloop(d: CharacterDef, open: Float) {
    val w = size.width; val h = size.height
    val body = Path().apply {
        moveTo(0.5f * w, 0.14f * h)
        cubicTo(0.7f * w, 0.3f * h, 0.93f * w, 0.5f * h, 0.9f * w, 0.72f * h)
        cubicTo(0.88f * w, 0.92f * h, 0.12f * w, 0.92f * h, 0.1f * w, 0.72f * h)
        cubicTo(0.07f * w, 0.5f * h, 0.3f * w, 0.3f * h, 0.5f * w, 0.14f * h)
        close()
    }
    drawPath(body, d.primary, alpha = 0.95f)
    oval(d.secondary, 0.3f, 0.45f, 0.1f, 0.16f, alpha = 0.75f)
    eye(Dark, 0.4f, 0.6f, 0.08f, 0.14f, open)
    eye(Dark, 0.6f, 0.6f, 0.08f, 0.14f, open)
    arcLine(Dark, 0.5f, 0.7f, 0.12f, 0.07f, 20f, 140f, 0.022f)
}

private fun DrawScope.drawZorb(d: CharacterDef, open: Float) {
    line(d.secondary, 0.37f, 0.28f, 0.25f, 0.08f, 0.03f)
    line(d.secondary, 0.63f, 0.28f, 0.75f, 0.08f, 0.03f)
    circle(d.primary, 0.25f, 0.08f, 0.05f)
    circle(d.primary, 0.75f, 0.08f, 0.05f)
    oval(d.primary, 0.5f, 0.56f, 0.72f, 0.66f)
    listOf(0.32f to 0.52f, 0.5f to 0.42f, 0.68f to 0.52f).forEach { (x, y) ->
        circle(White, x, y, 0.085f)
        eye(Dark, x, y, 0.07f, 0.1f, open)
    }
    arcLine(d.secondary, 0.5f, 0.7f, 0.2f, 0.1f, 20f, 140f, 0.03f)
}

private fun DrawScope.drawKage(d: CharacterDef, open: Float) {
    line(d.secondary, 0.82f, 0.3f, 0.98f, 0.2f, 0.05f)
    line(d.secondary, 0.82f, 0.32f, 0.96f, 0.42f, 0.05f)
    circle(d.primary, 0.5f, 0.53f, 0.36f)
    rrect(d.secondary, 0.15f, 0.25f, 0.7f, 0.09f, 0.03f)
    rrect(Color(0xFFB0BEC5), 0.41f, 0.24f, 0.18f, 0.11f, 0.02f)
    rrect(Color(0xFFFFE0B2), 0.2f, 0.4f, 0.6f, 0.18f, 0.09f)
    eye(Dark, 0.38f, 0.49f, 0.08f, 0.1f, open, shine = false)
    eye(Dark, 0.62f, 0.49f, 0.08f, 0.1f, open, shine = false)
    line(Dark, 0.31f, 0.42f, 0.44f, 0.45f, 0.022f)
    line(Dark, 0.69f, 0.42f, 0.56f, 0.45f, 0.022f)
}

// ------------------------------------------------------------------
// Aranhinhas originais (Tecê, Pulinho e Tita)
// ------------------------------------------------------------------

private fun smooth(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun DrawScope.drawSpider(d: CharacterDef, open: Float, p: Float) {
    val reacting = p < 1f
    val legColor = lerp(d.primary, Color.Black, 0.45f)
    val legW = when (d.id) { "tita" -> 0.055f; "pulinho" -> 0.045f; else -> 0.035f }

    // Fio da teia: aparece enquanto ela desce e fica pendurada
    if (reacting) {
        val fade = 1f - smooth(0.85f, 1f, p)
        drawLine(
            Color.White.copy(alpha = 0.85f * fade), pt(0.5f, -4f), pt(0.5f, 0.34f),
            strokeWidth = u(0.025f), cap = StrokeCap.Round
        )
    }

    // Quanto a perna da frente está levantada (apontando para cima)
    val raise = if (reacting) smooth(0.42f, 0.55f, p) * (1f - smooth(0.88f, 1f, p)) else 0f

    // Pernas: 4 de cada lado (base, joelho, pé)
    val ys = listOf(0.5f, 0.58f, 0.66f, 0.74f)
    ys.forEachIndexed { i, y ->
        val kneeY = y - 0.1f + i * 0.02f
        val footY = y + 0.14f + i * 0.02f
        // esquerda
        line(legColor, 0.32f, y, 0.13f, kneeY, legW)
        line(legColor, 0.13f, kneeY, 0.05f, footY, legW)
        // direita (a primeira pode apontar para cima)
        if (i == 0 && raise > 0f) {
            val kx = 0.87f + (0.8f - 0.87f) * raise
            val ky = kneeY + (0.3f - kneeY) * raise
            val fx = 0.95f + (0.86f - 0.95f) * raise
            val fy = footY + (0.02f - footY) * raise
            line(legColor, 0.68f, y, kx, ky, legW)
            line(legColor, kx, ky, fx, fy, legW)
        } else {
            line(legColor, 0.68f, y, 0.87f, kneeY, legW)
            line(legColor, 0.87f, kneeY, 0.95f, footY, legW)
        }
        if (d.id == "tita") {
            circle(d.secondary, 0.13f, kneeY, 0.025f)
            if (!(i == 0 && raise > 0f)) circle(d.secondary, 0.87f, kneeY, 0.025f)
        }
    }

    // Corpo
    if (d.id == "tita") {
        // pelinhos da caranguejeira
        for (k in 0 until 14) {
            val a = (k / 14f) * 2f * PI.toFloat()
            circle(lerp(d.primary, Color.White, 0.25f), 0.5f + kotlin.math.cos(a) * 0.27f, 0.6f + sin(a) * 0.27f, 0.05f)
        }
    }
    circle(d.primary, 0.5f, 0.6f, 0.29f)

    when (d.id) {
        "tece" -> {
            circle(d.secondary, 0.5f, 0.42f, 0.03f)
            circle(d.secondary, 0.4f, 0.46f, 0.022f)
            circle(d.secondary, 0.6f, 0.46f, 0.022f)
            circle(White, 0.41f, 0.6f, 0.08f)
            circle(White, 0.59f, 0.6f, 0.08f)
            eye(Dark, 0.42f, 0.61f, 0.08f, 0.1f, open)
            eye(Dark, 0.58f, 0.61f, 0.08f, 0.1f, open)
            arcLine(Dark, 0.5f, 0.72f, 0.12f, 0.06f, 20f, 140f, 0.022f)
        }
        "pulinho" -> {
            arcLine(d.secondary, 0.5f, 0.5f, 0.42f, 0.2f, 200f, 140f, 0.05f)
            circle(Dark, 0.34f, 0.47f, 0.03f)
            circle(Dark, 0.66f, 0.47f, 0.03f)
            eye(Dark, 0.4f, 0.62f, 0.2f, 0.2f, open)
            eye(Dark, 0.6f, 0.62f, 0.2f, 0.2f, open)
            if (open > 0.5f) {
                circle(White, 0.36f, 0.58f, 0.03f)
                circle(White, 0.56f, 0.58f, 0.03f)
            }
            arcLine(d.secondary, 0.5f, 0.76f, 0.08f, 0.04f, 20f, 140f, 0.02f)
        }
        else -> { // tita
            eye(Dark, 0.43f, 0.58f, 0.09f, 0.11f, open)
            eye(Dark, 0.57f, 0.58f, 0.09f, 0.11f, open)
            circle(Dark, 0.36f, 0.5f, 0.018f)
            circle(Dark, 0.64f, 0.5f, 0.018f)
            circle(Dark, 0.45f, 0.48f, 0.015f)
            circle(Dark, 0.55f, 0.48f, 0.015f)
            oval(Color(0xFFFF8A80), 0.34f, 0.7f, 0.08f, 0.04f, alpha = 0.6f)
            oval(Color(0xFFFF8A80), 0.66f, 0.7f, 0.08f, 0.04f, alpha = 0.6f)
            arcLine(Dark, 0.5f, 0.7f, 0.1f, 0.05f, 20f, 140f, 0.02f)
        }
    }
}
