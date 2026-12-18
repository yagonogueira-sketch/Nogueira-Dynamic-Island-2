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
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ------------------------------------------------------------------
// Estado da animação (compartilhado entre mascote, efeitos e notificação)
// ------------------------------------------------------------------

@Stable
class AvatarAnim {
    val progress = Animatable(1f)
    var kind by mutableStateOf(AnimKind.SIGNATURE)
}

fun durationFor(kind: AnimKind) = when (kind) {
    AnimKind.SIGNATURE -> 2400
    AnimKind.GROUP -> 1300
    AnimKind.TAP -> 600
    AnimKind.SURPRISED -> 1200
    AnimKind.ANGRY -> 1400
}

/**
 * A cada novo [tick] toca a animação [kind].
 * [shouldPlay] permite não repetir uma animação já vista (ex.: quando a ilha reaparece).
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

/** Onde está a notificação em relação ao centro do mascote (em px). */
data class InteractionTargets(
    val icon: Offset,
    val content: Offset,
    val contentW: Float,
    val contentH: Float,
)

/**
 * Mascote de corpo inteiro:
 *  - respira, pisca e balança o rabo o tempo todo
 *  - toca a animação de [anim] (ou uma própria, a partir de [reactionTick] e [kind])
 *  - [targets] diz onde está a notificação, para ir até ela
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
    anim: AvatarAnim? = null,
    targets: () -> InteractionTargets? = { null },
) {
    val own = rememberAvatarAnim(if (anim == null) reactionTick else 0, kind, reactionDelayMs)
    val a = anim ?: own

    val characterId = characterIdOverride ?: settings.characterId
    val isCustom = characterId == CUSTOM_CHARACTER_ID && settings.customCharacterPath != null
    val def = Characters.byId(characterId)

    val idle = rememberInfiniteTransition(label = "idle")
    val breath by idle.animateFloat(
        initialValue = 0.97f, targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse), label = "breath"
    )
    val sway by idle.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "sway"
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
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = a.progress.value
                    if (isCustom && a.kind == AnimKind.SIGNATURE) {
                        applyCustomReaction(settings.customReaction, p, this.size.minDimension)
                    } else {
                        applyMotion(def.signature, a.kind, p, this.size.minDimension, if (isCustom) null else targets())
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
                    val p = a.progress.value
                    val face = poseFor(def, a.kind, p, eyeOpen, sway)
                    if (a.kind == AnimKind.GROUP && p < 1f) drawClones(def, face, p)
                    drawCharacter(def, face)
                }
            }
        }

        // Efeitos em volta ("!" de surpresa, marca de bravo, fumacinha, renascer da fênix)
        Canvas(Modifier.fillMaxSize()) {
            avatarEffects(def, a.kind, a.progress.value, custom = isCustom)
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
internal fun easeOutBounce(t: Float): Float {
    val n1 = 7.5625f
    val d1 = 2.75f
    return when {
        t < 1f / d1 -> n1 * t * t
        t < 2f / d1 -> { val x = t - 1.5f / d1; n1 * x * x + 0.75f }
        t < 2.5f / d1 -> { val x = t - 2.25f / d1; n1 * x * x + 0.9375f }
        else -> { val x = t - 2.625f / d1; n1 * x * x + 0.984375f }
    }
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
// Trajetórias compartilhadas com a camada de interação
// ------------------------------------------------------------------

/** Fênix: posição (relativa ao centro do mascote) no voo em volta da notificação. */
internal fun phoenixPos(p: Float, t: InteractionTargets, s: Float): Offset {
    val c = t.content
    val rx = t.contentW / 2f + s * 0.15f
    val ry = t.contentH / 2f + s * 0.25f
    val start = Offset(c.x - rx, c.y)
    return when {
        p < 0.06f -> Offset(0f, -sin(seg(p, 0f, 0.06f) * PI_F) * s * 0.2f)
        p < 0.18f -> lerp(Offset.Zero, start, smooth(0f, 1f, seg(p, 0.06f, 0.18f)))
        p < 0.72f -> {
            val th = PI_F + seg(p, 0.18f, 0.72f) * 2f * PI_F
            Offset(c.x + rx * cos(th), c.y + ry * sin(th))
        }
        p < 0.86f -> lerp(start, Offset.Zero, smooth(0f, 1f, seg(p, 0.72f, 0.86f)))
        else -> Offset.Zero
    }
}

/** Raposa: posição sentada em cima do ícone. */
internal fun foxPerch(t: InteractionTargets, s: Float) = Offset(t.icon.x, t.icon.y - s * 0.42f)

/** Águia: onde as garras pegam o ícone. */
internal fun eagleGrab(t: InteractionTargets, s: Float) = Offset(t.icon.x, t.icon.y - s * 0.38f)

/** Altura (px) que a águia levanta o ícone. */
internal fun eagleLift(s: Float) = s * 0.35f

// ------------------------------------------------------------------
// Movimento do mascote
// ------------------------------------------------------------------

private fun GraphicsLayerScope.applyMotion(sig: Signature, kind: AnimKind, p: Float, px: Float, t: InteractionTargets?) {
    if (p >= 1f) return
    val d = 1f - p
    when (kind) {
        AnimKind.TAP -> {
            val k = sin(p * PI_F * 2f) * d * 0.15f
            scaleX = 1f + k; scaleY = 1f - k
        }
        AnimKind.SURPRISED -> {
            translationY = -sin(seg(p, 0f, 0.4f) * PI_F) * px * 0.45f
            sc(1f + 0.1f * sin(p * PI_F))
        }
        AnimKind.ANGRY -> {
            rotationZ = sin(p * PI_F * 10f) * d * 8f
            translationX = sin(p * PI_F * 14f) * d * px * 0.05f
        }
        AnimKind.GROUP -> { translationY = -abs(sin(p * PI_F * 2f)) * d * px * 0.2f }
        AnimKind.SIGNATURE -> signatureMotion(sig, p, px, t)
    }
}

private fun GraphicsLayerScope.signatureMotion(sig: Signature, p: Float, px: Float, t: InteractionTargets?) {
    when (sig) {
        // Dragão: enche o peito e sopra fogo (com um tranquinho para trás)
        Signature.FIRE -> when {
            p < 0.12f -> { sc(1f + 0.1f * seg(p, 0f, 0.12f)); rotationZ = -6f * seg(p, 0f, 0.12f) }
            p < 0.45f -> {
                sc(mix(1.1f, 1f, seg(p, 0.12f, 0.2f)))
                rotationZ = mix(-6f, 0f, seg(p, 0.12f, 0.2f))
                translationX = -px * 0.03f * (1f + sin(p * PI_F * 40f)) / 2f
            }
            else -> Unit
        }
        // Raposa: agacha, dá um bote, cai em cima do ícone, fica ali e volta pulando
        Signature.POUNCE -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val perch = if (t != null) foxPerch(t, px) else Offset(0f, -px * 0.3f)
            when {
                p < 0.12f -> {
                    val k = sin(seg(p, 0f, 0.12f) * PI_F)
                    scaleY = 1f - 0.2f * k; scaleX = 1f + 0.12f * k
                }
                p < 0.4f -> {
                    val e = seg(p, 0.12f, 0.4f)
                    val m = smooth(0f, 1f, e)
                    translationX = perch.x * m
                    translationY = perch.y * m - sin(e * PI_F) * px * 0.9f
                    rotationZ = 15f * sin(e * PI_F)
                }
                p < 0.7f -> {
                    translationX = perch.x; translationY = perch.y
                    val k = sin(seg(p, 0.4f, 0.48f) * PI_F)
                    scaleY = 1f - 0.2f * k; scaleX = 1f + 0.12f * k
                }
                p < 0.88f -> {
                    val e = seg(p, 0.7f, 0.88f)
                    val m = smooth(0f, 1f, e)
                    translationX = perch.x * (1f - m)
                    translationY = perch.y * (1f - m) - sin(e * PI_F) * px * 0.7f
                    rotationZ = -12f * sin(e * PI_F)
                }
                else -> {
                    val k = sin(seg(p, 0.88f, 1f) * PI_F)
                    scaleY = 1f - 0.15f * k; scaleX = 1f + 0.1f * k
                }
            }
        }
        // Fênix: voa em volta da notificação e volta
        Signature.PHOENIX -> {
            val pos = if (t != null) phoenixPos(p, t, px) else Offset(0f, -sin(p * PI_F) * px * 0.6f)
            translationX = pos.x
            translationY = pos.y
            if (p in 0.18f..0.72f) rotationZ = 12f * cos(PI_F + seg(p, 0.18f, 0.72f) * 2f * PI_F)
            if (p > 0.86f) sc(1f + 0.2f * sin(seg(p, 0.86f, 1f) * PI_F))
        }
        // Águia: sobe, mergulha do céu, pega o ícone com as garras, solta e volta
        Signature.SWOOP -> {
            val grab = if (t != null) eagleGrab(t, px) else Offset(0f, 0f)
            val lift = eagleLift(px)
            when {
                p < 0.18f -> { translationY = -easeIn(seg(p, 0f, 0.18f)) * px * 2.4f }
                p < 0.36f -> {
                    val e = easeIn(seg(p, 0.18f, 0.36f))
                    translationX = mix(grab.x + px * 1.4f, grab.x, e)
                    translationY = mix(grab.y - px * 2.2f, grab.y, e)
                    rotationZ = -25f * (1f - e)
                }
                p < 0.66f -> {
                    val l = smooth(0.36f, 0.48f, p)
                    translationX = grab.x + sin(p * PI_F * 10f) * px * 0.04f
                    translationY = grab.y - lift * l
                }
                p < 0.86f -> {
                    val e = smooth(0f, 1f, seg(p, 0.66f, 0.86f))
                    translationX = grab.x * (1f - e)
                    translationY = (grab.y - lift) * (1f - e) - sin(e * PI_F) * px * 0.8f
                    rotationZ = 10f * sin(e * PI_F)
                }
                else -> {
                    val k = sin(seg(p, 0.86f, 1f) * PI_F) * 0.12f
                    scaleX = 1f + k; scaleY = 1f - k
                }
            }
        }
        // Tubarão: mergulha, nada escondido e salta embaixo do ícone
        Signature.SHARK -> {
            val icon = t?.icon ?: Offset(0f, 0f)
            when {
                p < 0.15f -> {
                    val e = easeIn(seg(p, 0f, 0.15f))
                    translationY = e * px * 0.9f; alpha = 1f - e
                }
                p < 0.45f -> { alpha = 0f }
                p < 0.62f -> {
                    val e = seg(p, 0.45f, 0.62f)
                    translationX = icon.x
                    translationY = icon.y + px * 0.5f - sin(e * PI_F) * px * 1.0f
                    rotationZ = mix(-25f, 25f, e)
                    alpha = (e * 6f).coerceAtMost(1f)
                }
                p < 0.7f -> {
                    translationX = icon.x
                    translationY = icon.y + px * 0.5f + seg(p, 0.62f, 0.7f) * px * 0.3f
                    alpha = 1f - seg(p, 0.62f, 0.7f)
                }
                p < 0.74f -> { alpha = 0f }
                p < 0.9f -> {
                    val e = seg(p, 0.74f, 0.9f)
                    translationY = (1f - easeOutCubic(e)) * px * 0.8f
                    alpha = e
                }
                else -> Unit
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
// Pose (asas, rabo, boca, expressão) em cada quadro
// ------------------------------------------------------------------

private fun poseFor(def: CharacterDef, kind: AnimKind, p: Float, eyeOpen: Float, sway: Float): Face {
    val restFlap = if (def.species == Species.FOX) 0f else 0.08f * (sway + 1f)
    val base = Face(open = eyeOpen, tail = sway * 0.35f, flap = restFlap)
    if (p >= 1f) return base
    return when (kind) {
        AnimKind.TAP -> base.copy(tail = sin(p * PI_F * 8f), flap = 0.6f * sin(p * PI_F), mouth = 0.4f * sin(p * PI_F))
        AnimKind.SURPRISED -> {
            val w = window(p, 0f, 0.12f, 0.8f, 1f)
            base.copy(open = 1f, eyeScale = 1f + 0.45f * w, ears = w, flap = 0.8f * w, mouth = 0.5f * w)
        }
        AnimKind.ANGRY -> {
            val w = 1f - smooth(0.85f, 1f, p)
            base.copy(angry = w, mouth = 0.3f * w, flap = 0.4f * w + 0.3f * w * sin(p * PI_F * 20f), tail = sin(p * PI_F * 18f) * w)
        }
        AnimKind.GROUP -> {
            val w = sin(p * PI_F)
            base.copy(flap = w, tail = sin(p * PI_F * 10f), mouth = 0.4f * w)
        }
        AnimKind.SIGNATURE -> signaturePose(def.signature, base, p)
    }
}

private fun signaturePose(sig: Signature, b: Face, p: Float): Face = when (sig) {
    Signature.FIRE -> {
        val breathe = window(p, 0.12f, 0.16f, 0.42f, 0.48f)
        b.copy(
            eyeScale = 1f + 0.12f * window(p, 0f, 0.05f, 0.1f, 0.14f),
            mouth = breathe,
            open = if (breathe > 0.5f) 0.55f else b.open,
            flap = 0.35f + 0.3f * sin(p * PI_F * 10f) * breathe,
            glow = window(p, 0.12f, 0.2f, 0.45f, 0.55f),
        )
    }
    Signature.POUNCE -> {
        val jump = window(p, 0.1f, 0.14f, 0.36f, 0.42f)
        val sit = window(p, 0.46f, 0.5f, 0.68f, 0.72f)
        b.copy(
            ears = maxOf(window(p, 0f, 0.06f, 0.4f, 0.48f), sit),
            mouth = 0.6f * jump,
            look = window(p, 0f, 0.06f, 0.36f, 0.42f),
            tail = if (sit > 0f) sin(p * PI_F * 18f) * sit else b.tail,
            wink = p in 0.6f..0.68f,
        )
    }
    Signature.PHOENIX -> {
        val fly = window(p, 0.03f, 0.08f, 0.84f, 0.9f)
        b.copy(
            flap = mix(b.flap, 0.5f + 0.5f * sin(p * PI_F * 26f), fly),
            glow = maxOf(window(p, 0.05f, 0.15f, 0.8f, 0.9f) * 0.6f, window(p, 0.86f, 0.9f, 0.95f, 1f)),
            tail = sin(p * PI_F * 10f) * fly,
        )
    }
    Signature.SWOOP -> {
        val flying = window(p, 0f, 0.04f, 0.16f, 0.2f) + window(p, 0.64f, 0.68f, 0.84f, 0.88f)
        val dive = window(p, 0.18f, 0.22f, 0.33f, 0.37f)
        val carry = window(p, 0.36f, 0.4f, 0.6f, 0.64f)
        b.copy(
            flap = (0.5f + 0.5f * sin(p * PI_F * 28f)) * flying + dive + (0.4f + 0.3f * sin(p * PI_F * 20f)) * carry,
            grab = p in 0.36f..0.6f,
            mouth = 0.6f * window(p, 0.34f, 0.36f, 0.4f, 0.44f),
            look = -0.5f * dive,
        )
    }
    Signature.SHARK -> {
        val jump = window(p, 0.45f, 0.5f, 0.58f, 0.62f)
        b.copy(
            mouth = window(p, 0.5f, 0.52f, 0.56f, 0.58f),
            tail = sin(p * PI_F * 22f) * maxOf(jump, window(p, 0.74f, 0.78f, 0.9f, 0.95f)),
            flap = 0.7f * jump,
            eyeScale = 1f + 0.15f * jump,
        )
    }
}

// ------------------------------------------------------------------
// Efeitos em volta do mascote
// ------------------------------------------------------------------

/** Mensagem de grupo: dois clones saem do círculo para os lados e voltam. */
private fun DrawScope.drawClones(def: CharacterDef, face: Face, p: Float) {
    val spread = sin(p * PI_F)
    for (side in listOf(-1f, 1f)) {
        translate(left = side * spread * size.width * 0.95f, top = spread * size.height * 0.04f) {
            withAlpha(0.55f * spread) { drawCharacter(def, face) }
        }
    }
}

private fun DrawScope.avatarEffects(def: CharacterDef, kind: AnimKind, p: Float, custom: Boolean) {
    if (p >= 1f) return
    when (kind) {
        AnimKind.SURPRISED -> {
            val s = easeOutBack(seg(p, 0f, 0.2f)) * (1f - smooth(0.85f, 1f, p))
            if (s > 0f) {
                val x = 1.02f
                val y = -0.02f
                rrect(Dark, x - 0.07f, y - 0.3f * s, 0.14f, 0.3f * s, 0.07f)
                rrect(Color(0xFFFFEB3B), x - 0.045f, y - 0.28f * s, 0.09f, 0.24f * s, 0.045f)
                circle(Color(0xFFFFEB3B), x, y + 0.07f * s, 0.05f * s)
            }
        }
        AnimKind.ANGRY -> {
            val s = (0.9f + 0.15f * sin(p * PI_F * 8f)) * (1f - smooth(0.85f, 1f, p)) * smooth(0f, 0.1f, p)
            val ax = 0.92f
            val ay = 0.04f
            val r = 0.07f * s
            val red = Color(0xFFFF1744)
            arcLine(red, ax - r, ay - r, r * 2f, r * 2f, 0f, 90f, 0.035f)
            arcLine(red, ax + r, ay - r, r * 2f, r * 2f, 90f, 90f, 0.035f)
            arcLine(red, ax + r, ay + r, r * 2f, r * 2f, 180f, 90f, 0.035f)
            arcLine(red, ax - r, ay + r, r * 2f, r * 2f, 270f, 90f, 0.035f)
            for (k in 0 until 2) {
                val t = ((p * 2f + k * 0.5f) % 1f)
                circle(Color(0xFFBDBDBD), 0.38f + k * 0.24f, 0.06f - t * 0.4f, 0.035f + 0.05f * t, alpha = 0.6f * (1f - t))
            }
        }
        AnimKind.SIGNATURE -> if (!custom) when (def.signature) {
            // Dragão: fumacinha saindo do nariz depois do fogo
            Signature.FIRE -> {
                val t = seg(p, 0.46f, 0.66f)
                if (t > 0f && t < 1f) {
                    for (k in listOf(-1f, 1f)) {
                        circle(Color(0xFFBDBDBD), 0.5f + k * 0.05f, 0.4f - t * 0.35f, 0.03f + 0.05f * t, alpha = 0.7f * (1f - t))
                    }
                }
            }
            // Fênix: renasce num brilho ao voltar
            Signature.PHOENIX -> {
                val t = seg(p, 0.86f, 0.99f)
                if (t > 0f && t < 1f) {
                    val c = center
                    val dim = size.minDimension
                    for (k in 0 until 8) {
                        val ang = k * PI_F / 4f
                        star4(
                            if (k % 2 == 0) def.secondary else def.accent,
                            Offset(c.x + cos(ang) * dim * (0.3f + 0.4f * t), c.y + sin(ang) * dim * (0.3f + 0.4f * t)),
                            dim * 0.08f * (1f - t), 0.3f
                        )
                    }
                }
            }
            else -> Unit
        }
        else -> Unit
    }
}
