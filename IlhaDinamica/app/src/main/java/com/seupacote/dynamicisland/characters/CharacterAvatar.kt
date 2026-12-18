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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.CustomCharacterType
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.Reaction
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Estado do rosto num quadro da animação. */
private data class Face(
    val open: Float = 1f,       // abertura dos olhos (piscar)
    val eyeScale: Float = 1f,   // olhos arregalados (surpreso)
    val angry: Float = 0f,      // 0..1 sobrancelhas de bravo
    val glow: Float = 0f,       // olhos brilhando (sombras)
    val wink: Boolean = false,  // piscadinha
    val shadesY: Float = 0f,    // deslocamento dos óculos escuros
)

private const val PI_F = PI.toFloat()

private fun durationFor(kind: AnimKind) = when (kind) {
    AnimKind.SIGNATURE -> 1500
    AnimKind.GROUP -> 1300
    AnimKind.TAP -> 520
    AnimKind.SURPRISED -> 1200
    AnimKind.ANGRY -> 1400
}

/**
 * Avatar do personagem:
 *  - "idle": respira e pisca o tempo todo
 *  - a cada mudança de [reactionTick] toca a animação [kind]
 *    (característica, grupo, toque, surpreso ou bravo).
 * Os efeitos podem sair da área do avatar (fora do círculo) e voltar.
 */
@Composable
fun CharacterAvatar(
    settings: IslandSettings,
    size: Dp,
    reactionTick: Int,
    modifier: Modifier = Modifier,
    characterIdOverride: String? = null,
    reactionDelayMs: Long = 0L,
    kind: AnimKind = AnimKind.SIGNATURE,
) {
    val characterId = characterIdOverride ?: settings.characterId
    val isCustom = characterId == CUSTOM_CHARACTER_ID && settings.customCharacterPath != null
    val def = Characters.byId(characterId)

    val progress = remember { Animatable(1f) }
    var playing by remember { mutableStateOf(AnimKind.SIGNATURE) }
    LaunchedEffect(reactionTick) {
        if (reactionTick > 0) {
            playing = kind
            progress.snapTo(0f)
            if (reactionDelayMs > 0) delay(reactionDelayMs)
            progress.animateTo(1f, tween(durationMillis = durationFor(kind), easing = LinearEasing))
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

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // Efeitos atrás do personagem (aura, anéis, sombra, círculo mágico)
        Canvas(Modifier.fillMaxSize()) {
            drawEffects(def, playing, progress.value, behind = true, custom = isCustom)
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    if (isCustom && playing == AnimKind.SIGNATURE) {
                        applyCustomReaction(settings.customReaction, p, this.size.minDimension)
                    } else {
                        applyMotion(def.signature, playing, p, this.size.minDimension)
                    }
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
                Canvas(Modifier.fillMaxSize()) {
                    val p = progress.value
                    val face = faceFor(def, playing, p, eyeOpen)
                    if (playing == AnimKind.GROUP && p < 1f) drawClones(def, face, p)
                    drawCharacter(def, face)
                }
            }
        }

        // Efeitos na frente (fumaça, corte, faíscas, "!" de surpresa, marca de bravo)
        Canvas(Modifier.fillMaxSize()) {
            drawEffects(def, playing, progress.value, behind = false, custom = isCustom)
        }
    }
}

// ------------------------------------------------------------------
// Curvas de animação
// ------------------------------------------------------------------

private fun easeIn(t: Float) = t * t
private fun easeOutCubic(t: Float): Float { val u = 1f - t; return 1f - u * u * u }
private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f; val c3 = c1 + 1f; val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}
private fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun seg(p: Float, a: Float, b: Float) = ((p - a) / (b - a)).coerceIn(0f, 1f)
private fun GraphicsLayerScope.sc(v: Float) { scaleX = v; scaleY = v }

// ------------------------------------------------------------------
// Movimento do personagem (graphicsLayer)
// ------------------------------------------------------------------

private fun GraphicsLayerScope.applyMotion(sig: Signature, kind: AnimKind, p: Float, px: Float) {
    if (p >= 1f) return
    val d = 1f - p
    when (kind) {
        AnimKind.TAP -> {
            val k = sin(p * PI_F * 2f) * d * 0.2f
            scaleX = 1f + k; scaleY = 1f - k
        }
        AnimKind.SURPRISED -> {
            translationY = -sin(seg(p, 0f, 0.4f) * PI_F) * px * 0.45f
            sc(1f + 0.12f * sin(p * PI_F))
        }
        AnimKind.ANGRY -> {
            rotationZ = sin(p * PI_F * 10f) * d * 9f
            translationX = sin(p * PI_F * 14f) * d * px * 0.06f
        }
        AnimKind.GROUP -> { translationY = -abs(sin(p * PI_F * 2f)) * d * px * 0.22f }
        AnimKind.SIGNATURE -> signatureMotion(sig, p, px)
    }
}

private fun GraphicsLayerScope.signatureMotion(sig: Signature, p: Float, px: Float) {
    when (sig) {
        Signature.SMOKE -> when {
            p < 0.18f -> sc(1f - easeIn(seg(p, 0f, 0.18f)))
            p < 0.3f -> sc(0f)
            p < 0.42f -> { translationX = px * 1.15f; sc(easeOutBack(seg(p, 0.3f, 0.42f))) }
            p < 0.52f -> { translationX = px * 1.15f; rotationZ = sin(seg(p, 0.42f, 0.52f) * PI_F) * -12f }
            p < 0.6f -> { translationX = px * 1.15f; sc(1f - seg(p, 0.52f, 0.6f)) }
            p < 0.66f -> sc(0f)
            else -> sc(easeOutBack(seg(p, 0.66f, 0.86f)))
        }
        Signature.FLY -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            when {
                p < 0.15f -> {
                    val t = seg(p, 0f, 0.15f)
                    scaleY = 1f - 0.18f * sin(t * PI_F); scaleX = 1f + 0.12f * sin(t * PI_F)
                }
                p < 0.45f -> {
                    val t = seg(p, 0.15f, 0.45f)
                    translationY = -t * t * px * 2.6f
                    scaleY = 1f + 0.15f * t; scaleX = 1f - 0.1f * t
                }
                p < 0.55f -> { translationY = -px * 2.6f }
                p < 0.85f -> { translationY = -(1f - easeOutCubic(seg(p, 0.55f, 0.85f))) * px * 2.6f }
                else -> {
                    val k = sin(seg(p, 0.85f, 1f) * PI_F) * 0.18f
                    scaleX = 1f + k; scaleY = 1f - k
                }
            }
        }
        Signature.SHIELD -> sc(1f + 0.12f * sin(p * PI_F))
        Signature.SPELL -> {
            translationY = -sin(p * PI_F) * px * 0.18f
            rotationZ = sin(p * PI_F * 2f) * 8f * (1f - p)
        }
        Signature.SLASH -> when {
            p < 0.18f -> { translationX = -easeOutCubic(seg(p, 0f, 0.18f)) * px * 0.9f }
            p < 0.3f -> { translationX = mix(-0.9f, 1.3f, seg(p, 0.18f, 0.3f)) * px; scaleX = 1.25f; scaleY = 0.9f }
            p < 0.45f -> { translationX = px * 1.3f }
            p < 0.8f -> { translationX = (1f - easeOutBack(seg(p, 0.45f, 0.8f))) * px * 1.3f }
            else -> Unit
        }
        Signature.SHADOW -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            when {
                p < 0.3f -> {
                    val t = easeIn(seg(p, 0f, 0.3f))
                    translationY = t * px * 0.9f; alpha = 1f - t * 0.9f; scaleY = 1f - 0.4f * t
                }
                p < 0.42f -> { translationY = px * 0.9f; alpha = 0.1f; scaleY = 0.6f }
                p < 0.8f -> {
                    val t = easeOutCubic(seg(p, 0.42f, 0.8f))
                    translationY = (1f - t) * px * 0.9f; alpha = 0.1f + 0.9f * t; scaleY = 0.6f + 0.4f * t
                }
                else -> Unit
            }
        }
        Signature.POWER -> when {
            p < 0.6f -> { translationX = sin(p * PI_F * 36f) * px * 0.035f * smooth(0f, 0.1f, p) }
            p < 0.78f -> sc(1f + 0.28f * sin(seg(p, 0.6f, 0.78f) * PI_F))
            else -> Unit
        }
        Signature.CARTWHEEL -> when {
            p < 0.42f -> {
                val t = easeIn(seg(p, 0f, 0.42f))
                translationX = t * px * 1.6f; rotationZ = t * 360f; translationY = -sin(t * PI_F) * px * 0.3f
            }
            p < 0.5f -> { translationX = px * 1.6f; alpha = 0f }
            p < 0.85f -> {
                val t = easeOutCubic(seg(p, 0.5f, 0.85f))
                translationX = -(1f - t) * px * 1.6f; rotationZ = -(1f - t) * 360f
                translationY = -sin(t * PI_F) * px * 0.3f
            }
            else -> Unit
        }
        Signature.SHADES -> {
            if (p in 0.3f..0.4f) sc(1f - 0.06f * sin(seg(p, 0.3f, 0.4f) * PI_F))
            if (p in 0.38f..0.8f) rotationZ = -10f * sin(seg(p, 0.38f, 0.8f) * PI_F)
        }
    }
}

/** Reação escolhida para o personagem personalizado (imagem/Lottie). */
private fun GraphicsLayerScope.applyCustomReaction(r: Reaction, p: Float, px: Float) {
    if (p >= 1f) return
    val decay = 1f - p
    when (r) {
        Reaction.BOUNCE -> { translationY = -abs(sin(p * PI_F * 2f)) * decay * px * 0.35f }
        Reaction.SPIN -> { rotationZ = 360f * easeOutCubic(p) }
        Reaction.SHAKE -> { rotationZ = sin(p * PI_F * 8f) * decay * 18f }
        Reaction.PULSE -> sc(1f + sin(p * PI_F) * 0.3f)
        Reaction.FLIP -> { cameraDistance = 12f * density; rotationY = 360f * easeOutCubic(p) }
        Reaction.FLOAT -> { translationY = -sin(p * PI_F) * px * 0.25f; alpha = 1f - sin(p * PI_F) * 0.5f }
        Reaction.SQUASH -> { val k = sin(p * PI_F * 4f) * decay * 0.25f; scaleX = 1f + k; scaleY = 1f - k }
        Reaction.WOBBLE -> {
            rotationZ = sin(p * PI_F * 5f) * decay * 14f
            translationX = sin(p * PI_F * 5f) * decay * px * 0.08f
        }
        Reaction.DESCEND -> {
            translationY = -(1f - easeOutBack(seg(p, 0f, 0.4f))) * px * 1.4f
            rotationZ = if (p > 0.4f) sin((p - 0.4f) * PI_F * 4f) * decay * 10f else 0f
        }
    }
}

private fun faceFor(def: CharacterDef, kind: AnimKind, p: Float, eyeOpen: Float): Face {
    val active = p < 1f
    var face = Face(open = eyeOpen)
    if (!active) return face
    face = when (kind) {
        AnimKind.SURPRISED -> face.copy(open = 1f, eyeScale = 1f + 0.5f * smooth(0f, 0.12f, p) * (1f - smooth(0.8f, 1f, p)))
        AnimKind.ANGRY -> face.copy(angry = 1f - smooth(0.85f, 1f, p))
        AnimKind.SIGNATURE -> when (def.signature) {
            Signature.SHADOW -> face.copy(glow = if (p > 0.42f) sin(seg(p, 0.42f, 1f) * PI_F) else 0f)
            Signature.CARTWHEEL -> face.copy(wink = p in 0.86f..0.98f)
            Signature.SHADES -> face.copy(shadesY = if (p < 0.35f) -(1f - easeOutCubic(seg(p, 0f, 0.35f))) * 0.85f else 0f)
            Signature.POWER -> face.copy(angry = 0.6f * (1f - smooth(0.6f, 0.75f, p)))
            else -> face
        }
        else -> face
    }
    return face
}

// ------------------------------------------------------------------
// Helpers de desenho (coordenadas normalizadas 0..1)
// ------------------------------------------------------------------

private val Dark = Color(0xFF14141C)
private val White = Color.White
private val Skin = Color(0xFFFFD7B5)

private fun DrawScope.pt(x: Float, y: Float) = Offset(x * size.width, y * size.height)
private fun DrawScope.sz(w: Float, h: Float) = Size(w * size.width, h * size.height)
private fun DrawScope.u(v: Float) = v * size.minDimension

private fun DrawScope.oval(c: Color, cx: Float, cy: Float, w: Float, h: Float, alpha: Float = 1f) =
    drawOval(c, topLeft = pt(cx - w / 2, cy - h / 2), size = sz(w, h), alpha = alpha)

private fun DrawScope.circle(c: Color, cx: Float, cy: Float, r: Float, alpha: Float = 1f) =
    drawCircle(c, radius = u(r), center = pt(cx, cy), alpha = alpha)

private fun DrawScope.rrect(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float, alpha: Float = 1f) =
    drawRoundRect(c, topLeft = pt(x, y), size = sz(w, h), cornerRadius = CornerRadius(u(r), u(r)), alpha = alpha)

private fun DrawScope.tri(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
    val path = Path().apply {
        moveTo(x1 * size.width, y1 * size.height)
        lineTo(x2 * size.width, y2 * size.height)
        lineTo(x3 * size.width, y3 * size.height)
        close()
    }
    drawPath(path, c)
}

private fun DrawScope.arcLine(c: Color, cx: Float, cy: Float, w: Float, h: Float, start: Float, sweep: Float, stroke: Float, alpha: Float = 1f) =
    drawArc(
        c, startAngle = start, sweepAngle = sweep, useCenter = false,
        topLeft = pt(cx - w / 2, cy - h / 2), size = sz(w, h), alpha = alpha,
        style = Stroke(width = u(stroke), cap = StrokeCap.Round)
    )

private fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, stroke: Float, alpha: Float = 1f) =
    drawLine(c, pt(x1, y1), pt(x2, y2), strokeWidth = u(stroke), cap = StrokeCap.Round, alpha = alpha)

/** Olho que pisca, arregala e dá piscadinha. */
private fun DrawScope.eye(c: Color, cx: Float, cy: Float, w: Float, h: Float, f: Face, left: Boolean, shine: Boolean = true) {
    if (f.wink && left) {
        arcLine(c, cx, cy + h * 0.1f, w * 1.1f, h * 0.6f, 200f, 140f, 0.025f)
        return
    }
    val ww = w * f.eyeScale
    val hh = (h * f.eyeScale * f.open).coerceAtLeast(0.015f)
    oval(c, cx, cy, ww, hh)
    if (shine && f.open > 0.5f) circle(White, cx - ww * 0.18f, cy - hh * 0.2f, ww * 0.18f)
}

/** Estrela de 4 pontas (brilhos e shuriken). */
private fun DrawScope.star4(c: Color, center: Offset, r: Float, inner: Float = 0.3f, alpha: Float = 1f) {
    val path = Path()
    for (i in 0 until 8) {
        val a = i * PI_F / 4f - PI_F / 2f
        val rr = if (i % 2 == 0) r else r * inner
        val x = center.x + cos(a) * rr
        val y = center.y + sin(a) * rr
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, c, alpha = alpha)
}

private inline fun DrawScope.withAlpha(a: Float, block: DrawScope.() -> Unit) {
    val paint = Paint().apply { alpha = a.coerceIn(0f, 1f) }
    drawContext.canvas.saveLayer(
        Rect(-size.width * 3f, -size.height * 3f, size.width * 4f, size.height * 4f), paint
    )
    block()
    drawContext.canvas.restore()
}

/** Sobrancelhas de bravo / surpreso, posicionadas pelos olhos do personagem. */
private fun DrawScope.drawBrows(def: CharacterDef, f: Face) {
    val y = def.eyeY - 0.1f
    val l = 0.5f - def.eyeDx
    val r = 0.5f + def.eyeDx
    if (f.angry > 0.05f) {
        val w = 0.035f * f.angry
        line(Dark, l - 0.07f, y - 0.03f, l + 0.06f, y + 0.02f, w)
        line(Dark, r + 0.07f, y - 0.03f, r - 0.06f, y + 0.02f, w)
        circle(Color(0xFFFF1744), 0.5f, 0.55f, 0.36f, alpha = 0.16f * f.angry)
    } else if (f.eyeScale > 1.1f) {
        arcLine(Dark, l, y - 0.03f, 0.12f, 0.06f, 200f, 140f, 0.022f)
        arcLine(Dark, r, y - 0.03f, 0.12f, 0.06f, 200f, 140f, 0.022f)
    }
}

/** Mensagem de grupo: dois "clones" saem do círculo para os lados e voltam. */
private fun DrawScope.drawClones(def: CharacterDef, face: Face, p: Float) {
    val spread = sin(p * PI_F)
    for (side in listOf(-1f, 1f)) {
        translate(left = side * spread * size.width * 0.95f, top = spread * size.height * 0.06f) {
            withAlpha(0.55f * spread) { drawCharacter(def, face) }
        }
    }
}

// ------------------------------------------------------------------
// Efeitos (fora do personagem; podem sair do círculo)
// ------------------------------------------------------------------

private fun DrawScope.puff(cx: Float, cy: Float, t: Float, color: Color = Color(0xFFE0E0E0)) {
    if (t <= 0f || t >= 1f) return
    val a = 1f - t
    val r = 0.12f + 0.25f * easeOutCubic(t)
    for (k in 0 until 6) {
        val ang = k * PI_F / 3f + t
        circle(color, cx + cos(ang) * r * 0.9f, cy + sin(ang) * r * 0.7f, 0.1f + 0.12f * t, alpha = 0.75f * a)
    }
    circle(color, cx, cy, r * 0.8f, alpha = 0.8f * a)
}

private fun DrawScope.drawEffects(def: CharacterDef, kind: AnimKind, p: Float, behind: Boolean, custom: Boolean) {
    if (p >= 1f) return
    val dim = size.minDimension
    val c = center

    if (!behind) {
        when (kind) {
            AnimKind.SURPRISED -> {
                val s = easeOutBack(seg(p, 0f, 0.2f)) * (1f - smooth(0.85f, 1f, p))
                if (s > 0f) {
                    val x = 1.02f; val y = -0.02f
                    rrect(Dark, x - 0.07f, y - 0.3f * s, 0.14f, 0.3f * s, 0.07f)
                    rrect(Color(0xFFFFEB3B), x - 0.045f, y - 0.28f * s, 0.09f, 0.24f * s, 0.045f)
                    circle(Color(0xFFFFEB3B), x, y + 0.07f * s, 0.05f * s)
                }
            }
            AnimKind.ANGRY -> {
                val s = (0.9f + 0.15f * sin(p * PI_F * 8f)) * (1f - smooth(0.85f, 1f, p)) * smooth(0f, 0.1f, p)
                val ax = 0.95f; val ay = 0.05f; val r = 0.07f * s
                val red = Color(0xFFFF1744)
                // marca de "veia" de bravo (4 arcos)
                arcLine(red, ax - r, ay - r, r * 2f, r * 2f, 0f, 90f, 0.035f)
                arcLine(red, ax + r, ay - r, r * 2f, r * 2f, 90f, 90f, 0.035f)
                arcLine(red, ax + r, ay + r, r * 2f, r * 2f, 180f, 90f, 0.035f)
                arcLine(red, ax - r, ay + r, r * 2f, r * 2f, 270f, 90f, 0.035f)
                // vapor saindo da cabeça
                for (k in 0 until 2) {
                    val t = ((p * 2f + k * 0.5f) % 1f)
                    circle(Color(0xFFBDBDBD), 0.35f + k * 0.3f, 0.12f - t * 0.4f, 0.04f + 0.05f * t, alpha = 0.6f * (1f - t))
                }
            }
            else -> Unit
        }
    }

    if (custom || kind != AnimKind.SIGNATURE) return

    if (behind) {
        when (def.signature) {
            Signature.SHIELD -> for (i in 0 until 3) {
                val t = seg(p, i * 0.15f, i * 0.15f + 0.6f)
                if (t > 0f && t < 1f) {
                    drawCircle(
                        def.secondary, radius = dim * (0.35f + 0.9f * t), center = c, alpha = (1f - t) * 0.8f,
                        style = Stroke(width = dim * 0.06f * (1f - t) + 1f)
                    )
                }
            }
            Signature.SPELL -> {
                val a = sin(p * PI_F)
                rotate(p * 220f, c) {
                    drawCircle(def.secondary, radius = dim * 0.66f, center = c, alpha = 0.8f * a, style = Stroke(dim * 0.025f))
                    drawCircle(def.secondary, radius = dim * 0.52f, center = c, alpha = 0.6f * a, style = Stroke(dim * 0.015f))
                    for (k in 0 until 8) {
                        val ang = k * PI_F / 4f
                        drawLine(
                            def.secondary,
                            Offset(c.x + cos(ang) * dim * 0.52f, c.y + sin(ang) * dim * 0.52f),
                            Offset(c.x + cos(ang) * dim * 0.66f, c.y + sin(ang) * dim * 0.66f),
                            strokeWidth = dim * 0.02f, alpha = 0.7f * a
                        )
                    }
                }
            }
            Signature.POWER -> {
                val k = smooth(0f, 0.15f, p) * (1f - smooth(0.8f, 1f, p))
                val aura = Color(0xFFB3E5FC)
                drawCircle(aura, radius = dim * (0.55f + 0.05f * sin(p * PI_F * 20f)), center = c, alpha = 0.3f * k)
                for (i in 0 until 10) {
                    val ang = i * PI_F / 5f + p * PI_F * 4f
                    val rr = dim * (0.42f + 0.08f * sin(p * PI_F * 12f + i))
                    drawCircle(
                        aura, radius = dim * (0.12f + 0.05f * sin(p * PI_F * 16f + i * 2f)),
                        center = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr), alpha = 0.55f * k
                    )
                }
            }
            Signature.SHADOW -> {
                val s = sin(seg(p, 0f, 0.85f) * PI_F)
                oval(Color(0xFF120A2A), 0.5f, 0.92f, 1.1f * s, 0.22f * s, alpha = 0.9f)
                drawOval(
                    def.secondary, topLeft = pt(0.5f - 0.55f * s, 0.92f - 0.11f * s), size = sz(1.1f * s, 0.22f * s),
                    alpha = 0.6f * s, style = Stroke(dim * 0.02f)
                )
            }
            else -> Unit
        }
        return
    }

    // Efeitos na frente
    when (def.signature) {
        Signature.SMOKE -> {
            puff(0.5f, 0.55f, seg(p, 0f, 0.35f))
            puff(1.65f, 0.55f, seg(p, 0.26f, 0.46f))
            puff(1.65f, 0.55f, seg(p, 0.5f, 0.68f))
            puff(0.5f, 0.55f, seg(p, 0.6f, 0.86f))
            val t = seg(p, 0.42f, 0.56f)
            if (t > 0f && t < 1f) {
                val x = mix(1.5f, -0.8f, t)
                rotate(t * 720f, pt(x, 0.5f)) { star4(Color(0xFF90A4AE), pt(x, 0.5f), dim * 0.12f, 0.35f) }
            }
        }
        Signature.FLY -> {
            val t = seg(p, 0.15f, 0.5f)
            if (t > 0f && t < 1f) {
                for (k in 0 until 3) {
                    val x = 0.35f + k * 0.15f
                    line(White, x, 0.3f - t * 1.5f, x, 1.1f - t * 1.2f, 0.025f, alpha = 0.7f * (1f - t))
                }
            }
            val l = seg(p, 0.85f, 1f)
            if (l > 0f) {
                puff(0.15f, 1.0f, l)
                puff(0.85f, 1.0f, l)
            }
        }
        Signature.SPELL -> {
            val a = sin(p * PI_F)
            for (i in 0 until 6) {
                val ang = p * PI_F * 3f + i * PI_F / 3f
                val center = Offset(c.x + cos(ang) * dim * 0.72f, c.y + sin(ang) * dim * 0.72f)
                star4(if (i % 2 == 0) def.secondary else White, center, dim * (0.07f + 0.04f * sin(p * PI_F * 10f + i)), 0.3f, a)
            }
        }
        Signature.SLASH -> {
            val t = seg(p, 0.22f, 0.5f)
            if (t > 0f && t < 1f) {
                line(White, -0.6f, 1.1f, 1.7f, -0.15f, 0.09f * (1f - t), alpha = 1f - t)
                line(def.secondary, -0.6f, 1.16f, 1.7f, -0.09f, 0.03f * (1f - t), alpha = 0.8f * (1f - t))
            }
        }
        Signature.POWER -> {
            val t = seg(p, 0.6f, 0.85f)
            if (t > 0f && t < 1f) {
                for (k in 0 until 8) {
                    val ang = k * PI_F / 4f
                    val r1 = dim * (0.45f + 0.4f * t); val r2 = dim * (0.6f + 0.55f * t)
                    drawLine(
                        Color(0xFFFFF59D), Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
                        Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2), strokeWidth = dim * 0.04f * (1f - t),
                        cap = StrokeCap.Round, alpha = 1f - t
                    )
                }
            }
        }
        Signature.CARTWHEEL -> {
            val t = seg(p, 0.86f, 1f)
            if (t > 0f && t < 1f) star4(Color(0xFFFFEB3B), pt(0.2f, 0.32f), dim * 0.1f * sin(t * PI_F), 0.3f)
        }
        Signature.SHADES -> {
            val t = seg(p, 0.5f, 0.8f)
            if (t > 0f && t < 1f) star4(White, pt(0.66f, 0.5f), dim * 0.1f * sin(t * PI_F), 0.25f)
        }
        else -> Unit
    }
}

// ------------------------------------------------------------------
// Personagens
// ------------------------------------------------------------------

private fun DrawScope.drawCharacter(def: CharacterDef, f: Face) {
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
    drawBrows(def, f)
}

/** Ninja de capuz verde-azulado e cachecol âmbar. */
private fun DrawScope.drawKaze(d: CharacterDef, f: Face) {
    line(d.secondary, 0.7f, 0.76f, 0.96f, 0.84f, 0.07f)
    line(d.secondary, 0.7f, 0.78f, 0.9f, 0.97f, 0.06f)
    circle(d.primary, 0.5f, 0.55f, 0.36f)
    circle(d.primary, 0.5f, 0.2f, 0.05f)
    rrect(Skin, 0.22f, 0.4f, 0.56f, 0.2f, 0.1f)
    eye(Dark, 0.38f, 0.5f, 0.08f, 0.1f, f, left = true)
    eye(Dark, 0.62f, 0.5f, 0.08f, 0.1f, f, left = false)
    rrect(d.secondary, 0.2f, 0.68f, 0.6f, 0.11f, 0.055f)
}

/** Herói voador de óculos de aviador e capa magenta. */
private fun DrawScope.drawVolt(d: CharacterDef, f: Face) {
    val hair = Color(0xFF3E2723)
    oval(d.primary, 0.5f, 0.8f, 0.92f, 0.42f)
    circle(Skin, 0.5f, 0.55f, 0.32f)
    oval(hair, 0.5f, 0.33f, 0.66f, 0.3f)
    tri(hair, 0.6f, 0.24f, 0.9f, 0.44f, 0.62f, 0.4f)
    rrect(Color(0xFF455A64), 0.26f, 0.3f, 0.48f, 0.07f, 0.03f)
    circle(d.secondary, 0.38f, 0.335f, 0.065f)
    circle(d.secondary, 0.62f, 0.335f, 0.065f)
    circle(White, 0.36f, 0.32f, 0.02f, alpha = 0.8f)
    eye(Dark, 0.4f, 0.56f, 0.07f, 0.1f, f, left = true)
    eye(Dark, 0.6f, 0.56f, 0.07f, 0.1f, f, left = false)
    arcLine(Dark, 0.5f, 0.68f, 0.14f, 0.07f, 20f, 140f, 0.022f)
}

/** Heroína cósmica de cabelo lilás e tiara com gema de energia. */
private fun DrawScope.drawNova(d: CharacterDef, f: Face) {
    oval(d.primary, 0.5f, 0.64f, 0.86f, 0.8f)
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
}

/** Mago de chapéu pontudo azul com lua dourada. */
private fun DrawScope.drawGrimo(d: CharacterDef, f: Face) {
    circle(Skin, 0.5f, 0.63f, 0.29f)
    oval(Color(0xFFE0E0E0), 0.5f, 0.5f, 0.64f, 0.2f)
    tri(d.primary, 0.24f, 0.43f, 0.76f, 0.43f, 0.66f, 0.0f)
    oval(d.primary, 0.5f, 0.43f, 0.88f, 0.14f)
    circle(d.secondary, 0.53f, 0.27f, 0.05f)
    circle(d.primary, 0.555f, 0.26f, 0.043f)
    circle(d.secondary, 0.4f, 0.33f, 0.015f)
    eye(Dark, 0.41f, 0.64f, 0.07f, 0.1f, f, left = true)
    eye(Dark, 0.59f, 0.64f, 0.07f, 0.1f, f, left = false)
    oval(Dark, 0.5f, 0.75f, 0.05f, 0.05f)
}

/** Espadachim de coque, faixa branca e kimono índigo. */
private fun DrawScope.drawRonin(d: CharacterDef, f: Face) {
    line(Color(0xFF6D4C41), 0.8f, 0.1f, 0.62f, 0.42f, 0.05f)
    circle(Color(0xFFFFC107), 0.67f, 0.33f, 0.035f)
    oval(d.primary, 0.5f, 0.97f, 0.84f, 0.38f)
    tri(White, 0.4f, 0.8f, 0.6f, 0.8f, 0.5f, 0.97f)
    circle(Skin, 0.5f, 0.52f, 0.31f)
    oval(Dark, 0.5f, 0.32f, 0.62f, 0.24f)
    circle(Dark, 0.5f, 0.13f, 0.07f)
    rrect(d.secondary, 0.2f, 0.36f, 0.6f, 0.06f, 0.03f)
    line(d.secondary, 0.2f, 0.39f, 0.07f, 0.5f, 0.035f)
    eye(Dark, 0.41f, 0.53f, 0.07f, 0.08f, f, left = true)
    eye(Dark, 0.59f, 0.53f, 0.07f, 0.08f, f, left = false)
    line(Dark, 0.45f, 0.66f, 0.55f, 0.66f, 0.02f)
}

/** Caçador das sombras de capuz violeta e olhos que brilham. */
private fun DrawScope.drawUmbra(d: CharacterDef, f: Face) {
    tri(d.primary, 0.5f, 0.04f, 0.28f, 0.32f, 0.72f, 0.32f)
    circle(d.primary, 0.5f, 0.56f, 0.37f)
    oval(Color(0xFF120A2A), 0.5f, 0.6f, 0.48f, 0.42f)
    val glow = 0.35f + 0.65f * f.glow
    for (x in listOf(0.4f, 0.6f)) {
        circle(d.secondary, x, 0.58f, 0.05f + 0.07f * f.glow, alpha = 0.3f * glow)
    }
    val h = (0.05f * f.open * f.eyeScale).coerceAtLeast(0.012f)
    oval(d.secondary, 0.4f, 0.58f, 0.1f * f.eyeScale, h)
    oval(d.secondary, 0.6f, 0.58f, 0.1f * f.eyeScale, h)
}

/** Lutador de faixa vermelha, trança e kimono de treino verde. */
private fun DrawScope.drawKiai(d: CharacterDef, f: Face) {
    val hair = Color(0xFF5D4037)
    oval(d.primary, 0.5f, 0.97f, 0.86f, 0.38f)
    tri(Color(0xFF1B5E20), 0.42f, 0.8f, 0.58f, 0.8f, 0.5f, 0.94f)
    circle(hair, 0.82f, 0.52f, 0.06f)
    circle(hair, 0.86f, 0.62f, 0.05f)
    circle(Skin, 0.5f, 0.52f, 0.31f)
    oval(hair, 0.5f, 0.3f, 0.64f, 0.24f)
    rrect(d.secondary, 0.19f, 0.33f, 0.62f, 0.07f, 0.03f)
    line(d.secondary, 0.8f, 0.36f, 0.96f, 0.28f, 0.035f)
    line(d.secondary, 0.8f, 0.37f, 0.94f, 0.42f, 0.03f)
    eye(Dark, 0.41f, 0.53f, 0.07f, 0.09f, f, left = true)
    eye(Dark, 0.59f, 0.53f, 0.07f, 0.09f, f, left = false)
    arcLine(Dark, 0.5f, 0.66f, 0.14f, 0.07f, 10f, 160f, 0.022f)
}

/** Acrobata mascarado com máscara de lutador verde-limão e zigue-zague roxo. */
private fun DrawScope.drawCaos(d: CharacterDef, f: Face) {
    circle(d.primary, 0.5f, 0.55f, 0.36f)
    val w = size.width; val h = size.height
    val zig = Path().apply {
        moveTo(0.2f * w, 0.34f * h)
        lineTo(0.32f * w, 0.26f * h); lineTo(0.42f * w, 0.34f * h)
        lineTo(0.5f * w, 0.24f * h); lineTo(0.58f * w, 0.34f * h)
        lineTo(0.68f * w, 0.26f * h); lineTo(0.8f * w, 0.34f * h)
    }
    drawPath(zig, d.secondary, style = Stroke(width = u(0.04f), cap = StrokeCap.Round))
    // olhos grandes de máscara
    oval(d.secondary, 0.37f, 0.5f, 0.2f, 0.17f)
    oval(d.secondary, 0.63f, 0.5f, 0.2f, 0.17f)
    oval(White, 0.37f, 0.5f, 0.16f, 0.13f * (if (f.wink) 0.2f else 1f))
    oval(White, 0.63f, 0.5f, 0.16f, 0.13f)
    eye(Dark, 0.38f, 0.51f, 0.05f, 0.06f, f, left = true, shine = false)
    eye(Dark, 0.62f, 0.51f, 0.05f, 0.06f, f, left = false, shine = false)
    // sorrisão
    drawArc(
        Color(0xFF4A148C), startAngle = 0f, sweepAngle = 180f, useCenter = true,
        topLeft = pt(0.36f, 0.6f), size = sz(0.28f, 0.2f)
    )
    rrect(White, 0.39f, 0.695f, 0.22f, 0.035f, 0.01f)
}

/** Vigilante de cabelo ruivo cacheado, jaqueta jeans e óculos escuros. */
private fun DrawScope.drawVigia(d: CharacterDef, f: Face) {
    oval(d.primary, 0.5f, 0.97f, 0.88f, 0.38f)
    tri(Color(0xFF64B5F6), 0.3f, 0.8f, 0.46f, 0.82f, 0.4f, 0.95f)
    tri(Color(0xFF64B5F6), 0.7f, 0.8f, 0.54f, 0.82f, 0.6f, 0.95f)
    circle(Skin, 0.5f, 0.52f, 0.31f)
    listOf(0.28f to 0.33f, 0.38f to 0.26f, 0.5f to 0.23f, 0.62f to 0.26f, 0.72f to 0.33f).forEach { (x, y) ->
        circle(d.secondary, x, y, 0.09f)
    }
    eye(Dark, 0.41f, 0.53f, 0.07f, 0.09f, f, left = true)
    eye(Dark, 0.59f, 0.53f, 0.07f, 0.09f, f, left = false)
    // óculos escuros (caem do céu na animação característica)
    val y = 0.53f + f.shadesY
    rrect(Color(0xFF212121), 0.29f, y - 0.05f, 0.18f, 0.1f, 0.03f)
    rrect(Color(0xFF212121), 0.53f, y - 0.05f, 0.18f, 0.1f, 0.03f)
    line(Color(0xFF212121), 0.46f, y - 0.03f, 0.54f, y - 0.03f, 0.02f)
    rrect(Color(0xFF546E7A), 0.31f, y - 0.035f, 0.06f, 0.025f, 0.01f, alpha = 0.7f)
    rrect(Color(0xFF546E7A), 0.55f, y - 0.035f, 0.06f, 0.025f, 0.01f, alpha = 0.7f)
    arcLine(Dark, 0.54f, 0.67f, 0.12f, 0.05f, 10f, 120f, 0.02f)
}
