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
import kotlin.math.floor
import kotlin.math.sin

// ------------------------------------------------------------------
// Estado da animação (compartilhado entre personagem, efeitos e notificação)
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

/** Onde está a notificação em relação ao centro do personagem (em px). */
data class InteractionTargets(val icon: Offset, val content: Offset)

/**
 * Personagem de corpo inteiro:
 *  - respira e pisca o tempo todo
 *  - toca a animação de [anim] (ou uma própria, a partir de [reactionTick] e [kind])
 *  - [targets] diz onde está a notificação, para ir até ela (voar, socar, cortar)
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
        // Efeitos atrás (aura, poça de sombra)
        Canvas(Modifier.fillMaxSize()) {
            avatarEffects(def, a.kind, a.progress.value, behind = true, custom = isCustom)
        }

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
                    val face = poseFor(def, a.kind, p, eyeOpen)
                    if (a.kind == AnimKind.GROUP && p < 1f) drawClones(def, face, p)
                    drawCharacter(def, face)
                }
            }
        }

        // Efeitos na frente ("!" de surpresa, marca de bravo, "..." do vigilante)
        Canvas(Modifier.fillMaxSize()) {
            avatarEffects(def, a.kind, a.progress.value, behind = false, custom = isCustom)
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
/** Fração dentro de cada tiro (0..1), para o tranco das armas. */
internal fun shotPhase(p: Float) = ((p - 0.14f) / 0.085f).let { it - floor(it) }
private fun GraphicsLayerScope.sc(v: Float) { scaleX = v; scaleY = v }

// ------------------------------------------------------------------
// Movimento do personagem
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
    val icon = t?.icon ?: Offset.Zero
    val content = t?.content ?: Offset.Zero
    when (sig) {
        // Ninja: inclina para trás e lança a shuriken
        Signature.SMOKE -> {
            rotationZ = when {
                p < 0.12f -> -8f * seg(p, 0f, 0.12f)
                p < 0.2f -> mix(-8f, 10f, seg(p, 0.12f, 0.2f))
                else -> 10f * (1f - seg(p, 0.2f, 0.4f))
            }
        }
        // Herói voador: sai da ilha, voa até a notificação, segura e volta
        Signature.FLY -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val holdX = icon.x
            val holdY = icon.y + px * 0.55f
            when {
                p < 0.08f -> {
                    val k = sin(seg(p, 0f, 0.08f) * PI_F)
                    scaleY = 1f - 0.15f * k; scaleX = 1f + 0.1f * k
                }
                p < 0.25f -> { translationY = -easeIn(seg(p, 0.08f, 0.25f)) * px * 2.4f }
                p < 0.42f -> {
                    val e = easeOutCubic(seg(p, 0.25f, 0.42f))
                    translationX = holdX
                    translationY = mix(holdY - px * 1.8f, holdY, e)
                }
                p < 0.72f -> {
                    translationX = holdX
                    translationY = holdY + sin(seg(p, 0.42f, 0.72f) * PI_F * 4f) * px * 0.04f
                }
                p < 0.88f -> {
                    val e = easeOutCubic(seg(p, 0.72f, 0.88f))
                    translationX = mix(holdX, 0f, e)
                    translationY = mix(holdY, 0f, e) - sin(e * PI_F) * px * 0.8f
                }
                else -> {
                    val k = sin(seg(p, 0.88f, 1f) * PI_F) * 0.15f
                    scaleX = 1f + k; scaleY = 1f - k
                }
            }
        }
        Signature.SHIELD -> sc(1f + 0.08f * sin(seg(p, 0.05f, 0.35f) * PI_F))
        Signature.SPELL -> { translationY = -sin(p * PI_F) * px * 0.12f }
        // Espadachim: avança para cortar o pergaminho e volta
        Signature.SLASH -> {
            val reachX = content.x * 0.55f
            translationX = when {
                p < 0.5f -> 0f
                p < 0.6f -> reachX * easeOutCubic(seg(p, 0.5f, 0.6f))
                p < 0.68f -> reachX
                else -> reachX * (1f - easeOutCubic(seg(p, 0.68f, 0.84f)))
            }
        }
        // Caçador: some na fumaça e ressurge das sombras
        Signature.SHADOW -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            when {
                p < 0.3f -> Unit
                p < 0.42f -> { alpha = 1f - seg(p, 0.3f, 0.42f) }
                p < 0.66f -> { alpha = 0f }
                p < 0.85f -> {
                    val e = easeOutCubic(seg(p, 0.66f, 0.85f))
                    alpha = e; translationY = (1f - e) * px * 0.5f; scaleY = 0.6f + 0.4f * e
                }
                else -> Unit
            }
        }
        // Lutador: concentra energia, avança e soca o ícone
        Signature.POWER -> {
            val hitX = icon.x - px * 0.78f
            val hitY = icon.y * 0.9f
            when {
                p < 0.25f -> { translationX = sin(p * PI_F * 30f) * px * 0.03f }
                p < 0.36f -> {
                    val e = easeIn(seg(p, 0.25f, 0.36f))
                    translationX = hitX * e; translationY = hitY * e
                }
                p < 0.48f -> { translationX = hitX; translationY = hitY }
                p < 0.68f -> {
                    val e = easeOutCubic(seg(p, 0.48f, 0.68f))
                    translationX = hitX * (1f - e); translationY = hitY * (1f - e)
                }
                else -> Unit
            }
        }
        // Mercenário: tranco de cada tiro
        Signature.CARTWHEEL -> {
            if (p in 0.14f..0.66f) translationX = -(1f - shotPhase(p)).coerceIn(0f, 1f) * px * 0.04f
        }
        // Vigilante: inclina a cabeça observando
        Signature.SHADES -> { rotationZ = 6f * window(p, 0.1f, 0.2f, 0.85f, 0.95f) }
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
// Pose (braços, objetos, expressão) em cada quadro
// ------------------------------------------------------------------

private fun poseFor(def: CharacterDef, kind: AnimKind, p: Float, eyeOpen: Float): Face {
    val base = Face(open = eyeOpen)
    if (p >= 1f) return base
    return when (kind) {
        AnimKind.TAP -> base.copy(armR = 18f + 130f * sin(p * PI_F))
        AnimKind.SURPRISED -> {
            val w = window(p, 0f, 0.12f, 0.8f, 1f)
            base.copy(open = 1f, eyeScale = 1f + 0.5f * w, armL = 18f + 130f * w, armR = 18f + 130f * w)
        }
        AnimKind.ANGRY -> {
            val w = 1f - smooth(0.85f, 1f, p)
            val shake = sin(p * PI_F * 16f) * 15f * w
            base.copy(angry = w, armL = 18f + (40f + shake) * w, armR = 18f + (40f - shake) * w)
        }
        AnimKind.GROUP -> {
            val w = sin(p * PI_F)
            base.copy(armL = 18f + 140f * w, armR = 18f + 140f * w)
        }
        AnimKind.SIGNATURE -> signaturePose(def.signature, base, p)
    }
}

private fun signaturePose(sig: Signature, b: Face, p: Float): Face = when (sig) {
    Signature.SMOKE -> {
        val arm = when {
            p < 0.12f -> mix(18f, 165f, seg(p, 0f, 0.12f))
            p < 0.2f -> mix(165f, 75f, seg(p, 0.12f, 0.2f))
            else -> mix(75f, 18f, seg(p, 0.2f, 0.4f))
        }
        b.copy(armR = arm, prop = if (p < 0.16f) Prop.SHURIKEN else Prop.NONE, angry = 0.3f * window(p, 0f, 0.05f, 0.3f, 0.4f))
    }
    Signature.FLY -> {
        val w = window(p, 0.04f, 0.1f, 0.86f, 0.92f)
        b.copy(armL = 18f + 147f * w, armR = 18f + 147f * w, look = 0.5f * w)
    }
    Signature.SHIELD -> {
        val w = window(p, 0.04f, 0.14f, 0.85f, 0.95f)
        b.copy(armR = 18f + 132f * w, eyeScale = 1f + 0.1f * w)
    }
    Signature.SPELL -> {
        val w = window(p, 0.04f, 0.12f, 0.6f, 0.75f)
        b.copy(armR = 18f + (120f + 25f * sin(p * PI_F * 8f)) * w, look = 0.6f * w, prop = Prop.WAND)
    }
    Signature.SLASH -> {
        val throwArm = 102f * window(p, 0f, 0.06f, 0.12f, 0.25f)
        val sword = when {
            p < 0.46f -> 0f
            p < 0.56f -> 152f * seg(p, 0.46f, 0.56f)
            p < 0.64f -> mix(152f, 55f, seg(p, 0.56f, 0.64f))
            else -> 55f * (1f - seg(p, 0.72f, 0.88f))
        }
        val prop = when {
            p < 0.08f -> Prop.SCROLL
            p in 0.46f..0.86f -> Prop.SWORD
            else -> Prop.NONE
        }
        b.copy(armR = 18f + throwArm + sword, prop = prop, angry = 0.5f * window(p, 0.46f, 0.52f, 0.7f, 0.8f))
    }
    Signature.SHADOW -> {
        val throwArm = 112f * window(p, 0f, 0.06f, 0.12f, 0.25f)
        b.copy(armR = 18f + throwArm, prop = if (p < 0.08f) Prop.BOMB else Prop.NONE, glow = window(p, 0.66f, 0.75f, 0.85f, 1f))
    }
    Signature.POWER -> {
        val charge = window(p, 0f, 0.06f, 0.3f, 0.36f)
        val punch = window(p, 0.34f, 0.38f, 0.48f, 0.56f)
        b.copy(
            armL = 18f + 42f * charge + 40f * punch,
            armR = 18f + 42f * charge + 72f * punch,
            reach = 1f + 0.75f * punch,
            angry = 0.7f * window(p, 0f, 0.05f, 0.55f, 0.65f)
        )
    }
    Signature.CARTWHEEL -> {
        val w = window(p, 0.04f, 0.1f, 0.72f, 0.8f)
        val recoil = if (p in 0.14f..0.66f) (1f - shotPhase(p)).coerceIn(0f, 1f) * 14f else 0f
        b.copy(
            armL = mix(18f, -78f + recoil, w),
            armR = mix(18f, 82f - recoil, w),
            prop = if (w > 0.3f) Prop.GUNS else Prop.NONE,
            wink = p in 0.86f..0.98f
        )
    }
    Signature.SHADES -> {
        val w = window(p, 0.08f, 0.2f, 0.85f, 0.95f)
        b.copy(crossed = p in 0.04f..0.96f, look = w, shadesY = 0.1f * w, browUp = w > 0.5f)
    }
}

// ------------------------------------------------------------------
// Efeitos em volta do personagem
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

private fun DrawScope.avatarEffects(def: CharacterDef, kind: AnimKind, p: Float, behind: Boolean, custom: Boolean) {
    if (p >= 1f) return
    val dim = size.minDimension
    val c = center
    if (!behind) {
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
            AnimKind.SIGNATURE -> if (!custom && def.signature == Signature.SHADES) {
                // "..." do vigilante observando
                val w = window(p, 0.3f, 0.38f, 0.8f, 0.88f)
                for (k in 0 until 3) {
                    val on = smooth(0.3f + k * 0.08f, 0.36f + k * 0.08f, p)
                    circle(White, 0.82f + k * 0.12f, -0.02f, 0.03f, alpha = w * on)
                }
            }
            else -> Unit
        }
        return
    }
    if (custom || kind != AnimKind.SIGNATURE) return
    when (def.signature) {
        Signature.POWER -> {
            val k = window(p, 0f, 0.08f, 0.3f, 0.4f)
            val aura = Color(0xFFB3E5FC)
            drawCircle(aura, radius = dim * (0.55f + 0.05f * sin(p * PI_F * 20f)), center = c, alpha = 0.3f * k)
            for (i in 0 until 10) {
                val ang = i * PI_F / 5f + p * PI_F * 4f
                val rr = dim * (0.42f + 0.08f * sin(p * PI_F * 12f + i))
                drawCircle(
                    aura, radius = dim * (0.12f + 0.05f * sin(p * PI_F * 16f + i * 2f)),
                    center = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr), alpha = 0.5f * k
                )
            }
        }
        Signature.SHADOW -> {
            val s = window(p, 0.35f, 0.45f, 0.75f, 0.88f)
            oval(Color(0xFF120A2A), 0.5f, 0.96f, 1.0f * s, 0.2f * s, alpha = 0.9f)
            oval(def.secondary, 0.5f, 0.96f, 1.04f * s, 0.22f * s, alpha = 0.35f * s)
        }
        else -> Unit
    }
}
