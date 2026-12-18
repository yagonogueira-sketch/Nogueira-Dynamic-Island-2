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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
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
import com.seupacote.dynamicisland.data.AvatarConfig
import com.seupacote.dynamicisland.data.AvatarMove
import com.seupacote.dynamicisland.data.CustomCharacterType
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.Reaction
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

// ------------------------------------------------------------------
// Estado da animação (compartilhado entre avatar, efeitos e notificação)
// ------------------------------------------------------------------

@Stable
class AvatarAnim {
    val progress = Animatable(1f)
    var kind by mutableStateOf(AnimKind.SIGNATURE)
}

fun durationFor(kind: AnimKind) = when (kind) {
    AnimKind.SIGNATURE -> 2100
    AnimKind.GROUP -> 1500
    AnimKind.TAP -> 650
    AnimKind.SURPRISED -> 1200
    AnimKind.ANGRY -> 1400
}

/**
 * A cada novo [tick] toca a animação [kind].
 * [shouldPlay] evita repetir uma animação já vista (ex.: quando a ilha reaparece).
 */
@Composable
fun rememberAvatarAnim(
    tick: Int,
    kind: AnimKind,
    delayMs: Long = 0L,
    shouldPlay: (Int) -> Boolean = { true },
    onPlay: (Int) -> Unit = {},
): AvatarAnim {
    val anim = remember { AvatarAnim() }
    LaunchedEffect(tick) {
        if (tick > 0 && shouldPlay(tick)) {
            onPlay(tick)
            anim.kind = kind
            anim.progress.snapTo(0f)
            if (delayMs > 0) delay(delayMs)
            anim.progress.animateTo(1f, tween(durationMillis = durationFor(kind), easing = LinearEasing))
        }
    }
    return anim
}

/** Onde está a notificação em relação ao centro do avatar (em px). */
data class InteractionTargets(val icon: Offset, val content: Offset)

/** Enquadramento: corpo inteiro ou só o rosto (miniaturas do editor). */
enum class AvatarFocus { FULL, HEAD }

/**
 * Avatar 3D de corpo inteiro (ou a imagem/Lottie importada):
 *  - respira e pisca o tempo todo
 *  - toca a animação de [anim] (ou uma própria, a partir de [reactionTick] e [kind])
 */
@Composable
fun CharacterAvatar(
    settings: IslandSettings,
    size: Dp,
    reactionTick: Int,
    modifier: Modifier = Modifier,
    characterIdOverride: String? = null,
    avatarOverride: AvatarConfig? = null,
    reactionDelayMs: Long = 0L,
    kind: AnimKind = AnimKind.SIGNATURE,
    anim: AvatarAnim? = null,
    focus: AvatarFocus = AvatarFocus.FULL,
    /** 0 = corpo inteiro, 1 = rosto em close (usado no círculo da ilha). */
    headZoom: () -> Float = { 0f },
    targets: () -> InteractionTargets? = { null },
) {
    val own = rememberAvatarAnim(if (anim == null) reactionTick else 0, kind, reactionDelayMs)
    val a = anim ?: own

    val wantsCustom = (characterIdOverride ?: settings.characterId) == CUSTOM_CHARACTER_ID
    val isCustom = avatarOverride == null && wantsCustom && settings.customCharacterPath != null
    val cfg = avatarOverride ?: settings.avatar

    val idle = rememberInfiniteTransition(label = "idle")
    val breath by idle.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "breath"
    )
    val eyeOpen by idle.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 4300
                1f at 3900
                0.05f at 4010
                1f at 4130
            }
        ),
        label = "blink"
    )

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = a.progress.value
                    if (isCustom && a.kind == AnimKind.SIGNATURE) {
                        applyCustomReaction(settings.customReaction, p, this.size.minDimension)
                    } else {
                        applyMotion(cfg.move, a.kind, p, this.size.minDimension)
                    }
                    if (focus == AvatarFocus.FULL) {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleY *= 1f + 0.012f * breath
                    }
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
                    val p = a.progress.value
                    val pose = poseFor(cfg.move, a.kind, p, eyeOpen)
                    val draw: DrawScope.() -> Unit = {
                        if (a.kind == AnimKind.GROUP && p < 1f) drawClones(cfg, pose, p)
                        drawAvatar(cfg, pose)
                    }
                    val z = if (focus == AvatarFocus.HEAD) 1f else headZoom().coerceIn(0f, 1f)
                    if (z <= 0.01f) {
                        draw()
                    } else {
                        // Zoom no rosto, cortando só embaixo (o avatar ainda pode sair pelos lados e por cima)
                        clipRect(-this.size.width * 3f, -this.size.height * 3f, this.size.width * 4f, this.size.height) {
                            scale(1f + 0.75f * z, pt(0.5f, 0.1f)) { draw() }
                        }
                    }
                }
            }
        }

        // Efeitos na frente ("!" de surpresa, marca de bravo)
        Canvas(Modifier.fillMaxSize()) {
            avatarEffects(a.kind, a.progress.value)
        }
    }
}

// ------------------------------------------------------------------
// Curvas
// ------------------------------------------------------------------

internal fun easeIn(t: Float) = t * t
internal fun easeOutCubic(t: Float): Float { val u = 1f - t; return 1f - u * u * u }
internal fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f; val c3 = c1 + 1f; val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}
internal fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
internal fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun seg(p: Float, a: Float, b: Float) = ((p - a) / (b - a)).coerceIn(0f, 1f)
/** Sobe de 0 a 1 entre a..b, fica em 1 e volta a 0 entre c..d. */
internal fun window(p: Float, a: Float, b: Float, c: Float, d: Float) = smooth(a, b, p) * (1f - smooth(c, d, p))
private fun GraphicsLayerScope.sc(v: Float) { scaleX = v; scaleY = v }

// ------------------------------------------------------------------
// Movimento do corpo
// ------------------------------------------------------------------

private fun GraphicsLayerScope.applyMotion(move: AvatarMove, kind: AnimKind, p: Float, px: Float) {
    if (p >= 1f) return
    val d = 1f - p
    when (kind) {
        AnimKind.TAP -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val k = sin(p * PI_F * 2f) * d * 0.1f
            scaleX = 1f + k; scaleY = 1f - k
        }
        AnimKind.SURPRISED -> {
            translationY = -sin(seg(p, 0f, 0.35f) * PI_F) * px * 0.3f
        }
        AnimKind.ANGRY -> {
            translationX = sin(p * PI_F * 16f) * d * px * 0.04f
            rotationZ = sin(p * PI_F * 10f) * d * 5f
        }
        AnimKind.GROUP -> { translationY = -abs(sin(p * PI_F * 2f)) * d * px * 0.15f }
        AnimKind.SIGNATURE -> moveMotion(move, p, px)
    }
}

private fun GraphicsLayerScope.moveMotion(move: AvatarMove, p: Float, px: Float) {
    when (move) {
        AvatarMove.WAVE -> { rotationZ = 4f * sin(p * PI_F * 4f) * window(p, 0.05f, 0.15f, 0.8f, 0.95f) }
        AvatarMove.JUMP -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val t = seg(p, 0f, 0.8f)
            val hop = abs(sin(t * PI_F * 2f))
            translationY = -hop * px * 0.32f * (1f - t * 0.3f)
            val land = (1f - hop).let { if (t > 0f && t < 1f) it * it else 0f }
            scaleY = 1f - 0.1f * land; scaleX = 1f + 0.08f * land
        }
        AvatarMove.DANCE -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val w = window(p, 0f, 0.08f, 0.85f, 1f)
            rotationZ = sin(p * PI_F * 6f) * 9f * w
            translationX = sin(p * PI_F * 6f) * px * 0.05f * w
            translationY = -abs(sin(p * PI_F * 12f)) * px * 0.05f * w
        }
        AvatarMove.THUMBS_UP -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            sc(1f + 0.06f * sin(seg(p, 0.12f, 0.32f) * PI_F))
        }
        AvatarMove.PHONE -> { rotationZ = -4f * window(p, 0.08f, 0.2f, 0.75f, 0.9f) }
        AvatarMove.HEARTS -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationZ = sin(p * PI_F * 3f) * 4f * window(p, 0.1f, 0.2f, 0.8f, 0.95f)
        }
        AvatarMove.SPIN -> {
            cameraDistance = 14f * density
            rotationY = 360f * easeOutCubic(seg(p, 0.05f, 0.6f))
            translationY = -sin(seg(p, 0.05f, 0.6f) * PI_F) * px * 0.15f
        }
        AvatarMove.PEEK -> {
            when {
                p < 0.22f -> { translationY = easeIn(seg(p, 0f, 0.22f)) * px * 1.1f }
                p < 0.3f -> { translationY = px * 1.1f; alpha = 0f }
                p < 0.48f -> {
                    val e = easeOutBack(seg(p, 0.3f, 0.48f))
                    translationX = px * 0.32f; translationY = mix(px * 1.1f, px * 0.25f, e); rotationZ = -18f
                }
                p < 0.72f -> { translationX = px * 0.32f; translationY = px * 0.25f; rotationZ = -18f + 4f * sin(p * PI_F * 8f) }
                else -> {
                    val e = easeOutCubic(seg(p, 0.72f, 0.92f))
                    translationX = px * 0.32f * (1f - e); translationY = px * 0.25f * (1f - e); rotationZ = -18f * (1f - e)
                }
            }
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

// ------------------------------------------------------------------
// Pose (braços, expressão) em cada quadro
// ------------------------------------------------------------------

private fun poseFor(move: AvatarMove, kind: AnimKind, p: Float, eyeOpen: Float): Pose {
    val base = Pose(open = eyeOpen)
    if (p >= 1f) return base
    return when (kind) {
        AnimKind.TAP -> base.copy(armR = 12f + 140f * sin(p * PI_F), happy = sin(p * PI_F))
        AnimKind.SURPRISED -> {
            val w = window(p, 0f, 0.1f, 0.8f, 1f)
            base.copy(open = 1f, eyeScale = 1f + 0.35f * w, surprised = w, armL = 12f + 120f * w, armR = 12f + 120f * w)
        }
        AnimKind.ANGRY -> {
            val w = 1f - smooth(0.85f, 1f, p)
            val shake = sin(p * PI_F * 16f) * 12f * w
            base.copy(angry = w, armL = 12f + (35f + shake) * w, armR = 12f + (35f - shake) * w)
        }
        AnimKind.GROUP -> {
            val w = sin(p * PI_F)
            base.copy(happy = w, armL = 12f + 140f * w, armR = 12f + (140f + 20f * sin(p * PI_F * 6f)) * w)
        }
        AnimKind.SIGNATURE -> movePose(move, base, p)
    }
}

private fun movePose(move: AvatarMove, b: Pose, p: Float): Pose = when (move) {
    AvatarMove.WAVE -> {
        val w = window(p, 0.05f, 0.15f, 0.8f, 0.95f)
        b.copy(armR = 12f + (138f + 22f * sin(p * PI_F * 7f)) * w, happy = w, look = 0.2f * w)
    }
    AvatarMove.JUMP -> {
        val w = window(p, 0f, 0.08f, 0.8f, 0.95f)
        b.copy(armL = 12f + 150f * w, armR = 12f + 150f * w, happy = w)
    }
    AvatarMove.DANCE -> {
        val w = window(p, 0f, 0.08f, 0.85f, 1f)
        val s = sin(p * PI_F * 6f)
        b.copy(armL = 12f + (90f + 60f * s) * w, armR = 12f + (90f - 60f * s) * w, happy = w, wink = p in 0.86f..0.98f)
    }
    AvatarMove.THUMBS_UP -> {
        val w = window(p, 0.05f, 0.15f, 0.82f, 0.95f)
        b.copy(armR = 12f + 88f * w, thumb = w > 0.6f, wink = p in 0.3f..0.75f, happy = w)
    }
    AvatarMove.PHONE -> {
        val w = window(p, 0.05f, 0.15f, 0.82f, 0.95f)
        val lookPhone = window(p, 0.15f, 0.22f, 0.5f, 0.58f)
        b.copy(
            armR = 12f + 128f * w, phone = w > 0.5f,
            look = 0.8f * lookPhone, lookUp = 0.5f * lookPhone,
            surprised = window(p, 0.24f, 0.28f, 0.36f, 0.42f),
            happy = window(p, 0.55f, 0.62f, 0.85f, 0.95f)
        )
    }
    AvatarMove.HEARTS -> {
        val w = window(p, 0.05f, 0.12f, 0.45f, 0.55f)
        b.copy(armL = 12f - 42f * w, armR = 12f - 42f * w, heartHands = w > 0.6f, happy = window(p, 0.05f, 0.12f, 0.85f, 0.95f))
    }
    AvatarMove.SPIN -> {
        val w = window(p, 0.03f, 0.1f, 0.65f, 0.8f)
        b.copy(armL = 12f + 78f * w, armR = 12f + 78f * w, happy = window(p, 0.05f, 0.1f, 0.85f, 0.95f))
    }
    AvatarMove.PEEK -> {
        val w = window(p, 0.3f, 0.4f, 0.72f, 0.85f)
        b.copy(look = -0.9f * w, armL = 12f + 100f * w, happy = w * 0.8f, wink = p in 0.6f..0.7f)
    }
}

// ------------------------------------------------------------------
// Efeitos em volta do avatar
// ------------------------------------------------------------------

/** Mensagem de grupo: dois "amigos" (clones) saem do círculo para os lados e voltam acenando. */
private fun DrawScope.drawClones(cfg: AvatarConfig, pose: Pose, p: Float) {
    val spread = sin(p * PI_F)
    for (side in listOf(-1f, 1f)) {
        translate(left = side * spread * size.width * 0.85f, top = spread * size.height * 0.03f) {
            withAlpha(0.6f * spread) { drawAvatar(cfg, pose.copy(look = -side * 0.6f)) }
        }
    }
}

private fun DrawScope.avatarEffects(kind: AnimKind, p: Float) {
    if (p >= 1f) return
    when (kind) {
        AnimKind.SURPRISED -> {
            val s = easeOutBack(seg(p, 0f, 0.2f)) * (1f - smooth(0.85f, 1f, p))
            if (s > 0f) {
                val x = size.width * 0.95f
                val y = size.height * 0.02f
                val w = size.minDimension
                drawRoundRect(
                    Color(0xFF1B1416), topLeft = Offset(x - w * 0.065f, y - w * 0.28f * s),
                    size = androidx.compose.ui.geometry.Size(w * 0.13f, w * 0.28f * s),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.065f)
                )
                drawRoundRect(
                    Color(0xFFFFEB3B), topLeft = Offset(x - w * 0.04f, y - w * 0.26f * s),
                    size = androidx.compose.ui.geometry.Size(w * 0.08f, w * 0.22f * s),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f)
                )
                drawCircle(Color(0xFFFFEB3B), radius = w * 0.045f * s, center = Offset(x, y + w * 0.07f * s))
            }
        }
        AnimKind.ANGRY -> {
            val s = (0.9f + 0.15f * sin(p * PI_F * 8f)) * (1f - smooth(0.85f, 1f, p)) * smooth(0f, 0.1f, p)
            val w = size.minDimension
            val c = Offset(size.width * 0.86f, size.height * 0.06f)
            val r = w * 0.065f * s
            val red = Color(0xFFFF1744)
            val st = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.032f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            for ((dx, dy, start) in listOf(Triple(-1f, -1f, 0f), Triple(1f, -1f, 90f), Triple(1f, 1f, 180f), Triple(-1f, 1f, 270f))) {
                drawArc(
                    red, startAngle = start, sweepAngle = 90f, useCenter = false,
                    topLeft = Offset(c.x + dx * r - r, c.y + dy * r - r), size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f), style = st
                )
            }
            for (k in 0 until 2) {
                val t = ((p * 2f + k * 0.5f) % 1f)
                drawCircle(
                    Color(0xFFBDBDBD), radius = w * (0.03f + 0.045f * t),
                    center = Offset(size.width * (0.38f + k * 0.24f), size.height * (0.02f - t * 0.35f)), alpha = 0.6f * (1f - t)
                )
            }
        }
        else -> Unit
    }
}

/** Miniatura estática do avatar (usada nas opções do editor). */
@Composable
fun AvatarThumb(cfg: AvatarConfig, size: Dp, modifier: Modifier = Modifier, focus: AvatarFocus = AvatarFocus.FULL) {
    Canvas(modifier.size(size)) {
        val draw: DrawScope.() -> Unit = { drawAvatar(cfg, Pose()) }
        if (focus == AvatarFocus.HEAD) scale(1.75f, pt(0.5f, 0.1f)) { draw() } else draw()
    }
}
