package com.seupacote.dynamicisland.eyes

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.EyeSettings
import com.seupacote.dynamicisland.data.EyeShape
import com.seupacote.dynamicisland.data.EyeStyle
import com.seupacote.dynamicisland.data.GlassesFrame
import com.seupacote.dynamicisland.data.GlassesLens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PI_F = PI.toFloat()

// ------------------------------------------------------------------
// Curvas
// ------------------------------------------------------------------

internal fun smooth(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Sobe de 0 a 1 entre a..b, fica em 1 e volta a 0 entre c..d. */
internal fun window(p: Float, a: Float, b: Float, c: Float, d: Float) = smooth(a, b, p) * (1f - smooth(c, d, p))

/** Duas piscadas rápidas entre a..b. */
private fun doubleBlink(p: Float, a: Float, b: Float): Float {
    if (p < a || p > b) return 1f
    val t = (p - a) / (b - a)
    return 1f - kotlin.math.abs(sin(t * PI_F * 2f))
}

// ------------------------------------------------------------------
// Animação
// ------------------------------------------------------------------

@Stable
class EyeAnim {
    val progress = Animatable(1f)
    var kind by mutableStateOf(AnimKind.MESSAGE)
}

fun durationFor(kind: AnimKind) = when (kind) {
    AnimKind.MESSAGE -> 2200
    AnimKind.GROUP -> 2400
    AnimKind.ALERT -> 1800
    AnimKind.TAP -> 650
    AnimKind.SURPRISED -> 1200
    AnimKind.ANGRY -> 1600
    AnimKind.HAPPY -> 1100
    AnimKind.WINK_RIGHT -> 900
    AnimKind.SLEEPY -> 2600
    AnimKind.DIZZY -> 1800
    AnimKind.LOOK_AROUND -> 2600
    AnimKind.SICK -> 3400
}

/**
 * A cada novo [tick] toca a animação [kind].
 * [shouldPlay] permite não repetir uma animação já vista (ex.: quando a ilha reaparece).
 */
@Composable
fun rememberEyeAnim(
    tick: Int,
    kind: AnimKind,
    shouldPlay: (Int) -> Boolean = { true },
    onPlay: (Int) -> Unit = {},
): EyeAnim {
    val anim = remember { EyeAnim() }
    LaunchedEffect(tick) {
        if (tick > 0 && shouldPlay(tick)) {
            onPlay(tick)
            anim.kind = kind
            anim.progress.snapTo(0f)
            anim.progress.animateTo(1f, tween(durationMillis = durationFor(kind), easing = LinearEasing))
        }
    }
    return anim
}

/** Estado de cada olho num quadro. */
private data class EyeFrame(
    val open: Float = 1f,       // 0 fechado .. 1 aberto
    val scale: Float = 1f,      // tamanho do olho
    val pupil: Float = 1f,      // tamanho da pupila
    val angry: Float = 0f,
    val happy: Float = 0f,      // olho fechado sorrindo (^)
    val dizzy: Float = 0f,
    val look: Offset = Offset.Zero,
    val bounce: Float = 0f,     // deslocamento vertical (fração do raio)
    val sick: Float = 0f,       // enjoado: cor esverdeada
    val lid: Float = 0f,        // pálpebra de cima descendo (estilo Expressivo)
    val scan: Float = 0f,       // verde da leitura facial
    val brow: Float = 0f,       // sobrancelha: -1 preocupada .. +1 brava
    val browUp: Float = 0f,     // sobrancelha levantada
)

/** Humor contínuo dos olhos (não é uma animação: dura enquanto a situação durar). */
@Immutable
data class EyeMood(
    val sleepy: Float = 0f,     // à noite
    val stress: Float = 0f,     // muito tempo no celular de madrugada
    val sick: Float = 0f,       // celular se mexendo demais
    val vibing: Boolean = false, // curtindo a música
    val closed: Boolean = false, // fecha os olhos (ex.: fantasma passando no Halloween)
    val scared: Float = 0f,      // assustado (ligação tocando, alarme)
    val fury: Float = 0f,        // bravo (ligação tocando há muito tempo)
    val vibrate: Boolean = false, // tremendo junto com o celular
    val scanning: Boolean = false, // leitura facial: olhando fixo para frente, verdes
)

private val SickGreen = Color(0xFF9CCC65)
private val ScanGreen = Color(0xFF00E676)

/**
 * Ciclo do cochilo (12 s, pelo relógio do sistema para ficar igual ao balão de sonho):
 *  0–2 s  vai fechando os olhos · 2–9 s dormindo e sonhando · 9 s acorda num susto · 9–12 s sonolento
 */
fun napPhase(): Float = (android.os.SystemClock.uptimeMillis() % 12_000L) / 1000f

// ------------------------------------------------------------------
// Relógio leve: só roda quando precisa, no máximo 30 quadros por segundo,
// e para sozinho com a tela apagada (segue o vsync da tela).
// ------------------------------------------------------------------

suspend fun frameLoop(fps: Int = 30, onFrame: (dtSec: Float) -> Unit) {
    val minNs = 1_000_000_000L / fps
    var last = 0L
    while (true) {
        withFrameNanos { t ->
            if (last == 0L) last = t
            else if (t - last >= minNs) {
                onFrame(((t - last) / 1_000_000_000f).coerceAtMost(0.1f))
                last = t
            }
        }
    }
}

/** Segundos desde que o efeito começou; parado quando [active] é falso. */
@Composable
fun rememberClock(active: Boolean, fps: Int = 30): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active, fps) {
        if (!active) return@LaunchedEffect
        frameLoop(fps) { dt -> time.floatValue += dt }
    }
    return time
}

// ------------------------------------------------------------------
// Componente
// ------------------------------------------------------------------

/**
 * Os dois olhos da ilha.
 * - piscam sozinhos, seguem a inclinação do celular ([gaze]) e curtem a música
 * - estilos giratórios giram devagar e aceleram quando chega mensagem
 * - [mood]: sono, estresse, enjoo, música
 * - [locked] = tela bloqueada: olham sempre para frente
 */
@Composable
fun EyesView(
    eyes: EyeSettings,
    width: Dp,
    height: Dp,
    reactionTick: Int,
    kind: AnimKind,
    modifier: Modifier = Modifier,
    anim: EyeAnim? = null,
    gaze: Offset = Offset.Zero,
    locked: Boolean = false,
    musicPlaying: Boolean = false,
    mood: EyeMood = EyeMood(),
) {
    val own = rememberEyeAnim(if (anim == null) reactionTick else 0, kind)
    val a = anim ?: own
    val vibing = (mood.vibing || musicPlaying) && !locked
    val expressive = eyes.style == EyeStyle.EXPRESSIVE

    // Um único relógio para giro, música, enjoo, sono e expressões.
    // Parado quando nada precisa se mexer (economiza bateria).
    val needClock = eyes.style.rotates || expressive || mood.sleepy > 0.3f || mood.vibrate || mood.scanning ||
        (!locked && (vibing || mood.sick > 0.01f || mood.stress > 0.05f))
    var time by remember { mutableFloatStateOf(0f) }
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(needClock, eyes.style.rotates, eyes.spinRpm) {
        if (!needClock) return@LaunchedEffect
        frameLoop(30) { dt ->
            time += dt
            if (eyes.style.rotates) {
                val p = a.progress.value
                val boost = if (a.kind == AnimKind.MESSAGE || a.kind == AnimKind.GROUP || a.kind == AnimKind.ALERT) {
                    14f * window(p, 0f, 0.08f, 0.45f, 1f)
                } else 0f
                val base = eyes.spinRpm.coerceAtLeast(1) * 6f // graus por segundo
                angle = (angle + base * (1f + boost) * dt) % 360f
            }
        }
    }

    // Piscar: uma corrotina que dorme entre as piscadas (nada roda no meio tempo).
    // Com sono pisca bem mais vezes, devagar e pesado.
    val blink = remember { Animatable(1f) }
    val sleepLevel = if (locked) 0 else (mood.sleepy * 10f).toInt().coerceIn(0, 10)
    LaunchedEffect(eyes.blink, sleepLevel, mood.scanning) {
        if (!eyes.blink || mood.scanning) { blink.snapTo(1f); return@LaunchedEffect }
        val s = sleepLevel / 10f
        while (true) {
            val wait = if (s > 0.05f) Random.nextLong(900L, 2_200L) else Random.nextLong(2_800L, 5_600L)
            delay(wait)
            blink.animateTo(0.05f, tween((90 + 260 * s).toInt()))
            if (s > 0.05f) delay((120 * s).toLong())
            blink.animateTo(1f, tween((140 + 420 * s).toInt()))
            val doubles = if (s > 0.3f) 2 else 5
            if (Random.nextInt(doubles) == 0) { // às vezes pisca duas vezes
                delay(120L)
                blink.animateTo(0.05f, tween((80 + 200 * s).toInt()))
                blink.animateTo(1f, tween((120 + 300 * s).toInt()))
            }
        }
    }

    val smoothGaze by animateOffsetAsState(
        targetValue = if (locked || !eyes.followMotion) Offset.Zero else gaze,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "gaze"
    )

    val customBitmap: ImageBitmap? = remember(eyes.customIrisPath, eyes.style) {
        if (eyes.style == EyeStyle.CUSTOM && eyes.customIrisPath != null) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(eyes.customIrisPath, opts)?.asImageBitmap()
            }.getOrNull()
        } else null
    }

    Canvas(modifier.size(width, height)) {
        val p = a.progress.value
        val k = a.kind
        val t = time
        var base = EyeFrame(open = blink.value, look = smoothGaze)
        base = applyMood(base, mood.copy(vibing = vibing), t, locked, expressive)
        val left = frameFor(k, p, idle(base, t, expressive, isRight = false), isRight = false)
        val right = frameFor(k, p, idle(base, t, expressive, isRight = true), isRight = true)
        val r = min(size.height * 0.42f, size.width * 0.2f)
        drawEye(Offset(size.width * 0.28f, size.height / 2f), r, eyes, angle, left, isRight = false, customBitmap)
        drawEye(Offset(size.width * 0.72f, size.height / 2f), r, eyes, angle, right, isRight = true, customBitmap)
        // Óculos: se mexem junto com os olhos
        if (eyes.glassesFrame != GlassesFrame.NONE) {
            drawGlasses(eyes.glassesFrame, eyes.glassesLens, eyes.glassesSize / 100f, eyes.glassesColor, r, left, right, t, mood)
        }
        // Leitura facial: uma linha de "scanner" passando pelos olhos
        if (mood.scanning) {
            val y = size.height * (0.15f + 0.7f * ((sin(t * 4f) + 1f) / 2f))
            drawLine(ScanGreen, Offset(size.width * 0.06f, y), Offset(size.width * 0.94f, y), strokeWidth = size.height * 0.05f, alpha = 0.75f, cap = StrokeCap.Round)
        }
    }
}

/** Aplica o humor (sono, estresse, enjoo, música) à expressão de base. */
private fun applyMood(b: EyeFrame, m: EyeMood, t: Float, locked: Boolean, expressive: Boolean): EyeFrame {
    var f = b
    // Leitura facial: fixos para frente, bem abertos e verdes
    if (m.scanning) return EyeFrame(open = 1f, scan = 1f)
    if (m.closed) return f.copy(open = 0f)

    // Assustado (ligação/alarme) e bravo quando demora para atender; tremendo junto com o celular
    if (m.scared > 0.01f || m.fury > 0.01f || m.vibrate) {
        val shake = if (m.vibrate) sin(t * 75f) * 0.1f else 0f
        f = f.copy(
            scale = f.scale * (1f + 0.2f * m.scared),
            pupil = f.pupil * (1f - 0.45f * m.scared),
            open = 1f,
            lid = 0f,
            browUp = f.browUp + m.scared,
            angry = max(f.angry, m.fury),
            brow = max(f.brow, m.fury),
            look = Offset(shake, f.look.y * 0.3f),
            bounce = f.bounce + (if (m.vibrate) cos(t * 90f) * 0.05f else 0f),
        )
        return f
    }

    // Sono: pálpebras pesadas e cara de cochilo — os olhos vão fechando devagar,
    // a "cabeça" cai, e de repente acorda assustado
    val calm = 1f - m.stress
    val sl = m.sleepy * calm
    if (sl > 0.01f) {
        val ph = napPhase()
        val nap = napAmount(ph, sl)
        val drop = 0.5f * sl
        val wake = startle(ph, sl)
        f = if (expressive) {
            f.copy(
                lid = max(f.lid, (0.6f * sl + nap).coerceAtMost(0.95f)),
                brow = min(f.brow, -0.5f * sl),
                look = f.look + Offset(0f, 0.3f * sl + 0.3f * nap),
                bounce = f.bounce + 0.14f * nap - 0.08f * wake,
                scale = f.scale * (1f + 0.06f * wake),
            )
        } else {
            f.copy(
                open = min(f.open, (1f - drop - nap).coerceAtLeast(0.04f) + 0.4f * wake),
                look = f.look + Offset(0f, 0.3f * sl + 0.3f * nap),
                bounce = f.bounce + 0.14f * nap - 0.08f * wake,
                scale = f.scale * (1f + 0.06f * wake),
            )
        }
    }
    if (locked) return f

    // Estresse: bravo, pupila menor e uma tremidinha de vez em quando
    if (m.stress > 0.01f) {
        val twitch = if ((t % 3.2f) < 0.35f) sin(t * 55f) * 0.04f * m.stress else 0f
        f = f.copy(
            angry = max(f.angry, 0.75f * m.stress),
            brow = max(f.brow, m.stress),
            pupil = f.pupil * (1f - 0.25f * m.stress),
            bounce = f.bounce + twitch,
        )
    }

    // Enjoo: esverdeado, olhos balançando e meio fechados
    if (m.sick > 0.01f) {
        f = f.copy(
            sick = max(f.sick, m.sick),
            look = f.look + Offset(sin(t * 2.3f) * 0.6f * m.sick, cos(t * 1.7f) * 0.35f * m.sick),
            open = min(f.open, 1f - 0.3f * m.sick),
            lid = max(f.lid, 0.35f * m.sick),
            brow = min(f.brow, -0.6f * m.sick),
        )
    }

    // Curtindo a música: balança no ritmo e, de vez em quando, fecha os olhos sorrindo (^ ^)
    if (m.vibing) {
        val phase = t * (118f / 60f) * 2f * PI_F
        val bliss = window((t % 8f) / 8f, 0.70f, 0.75f, 0.9f, 0.95f)
        f = f.copy(
            bounce = f.bounce + abs(sin(phase / 2f)) * -0.12f + 0.06f,
            look = f.look + Offset(sin(phase / 4f) * 0.35f, 0f),
            happy = max(f.happy, bliss),
            browUp = max(f.browUp, 0.4f),
        )
    }
    return f
}

/** Cochilo: fecha devagar (0–2 s), dorme sonhando (2–9 s) e acorda (9 s). 0..1 */
private fun napAmount(ph: Float, sleepy: Float): Float {
    if (sleepy < 0.3f) return 0f
    return window(ph / 12f, 0.02f, 0.17f, 0.74f, 0.755f)
}

/** Logo depois do cochilo, acorda num susto (olhos arregalados por um instante). */
private fun startle(ph: Float, sleepy: Float): Float {
    if (sleepy < 0.3f) return 0f
    return window(ph / 12f, 0.75f, 0.76f, 0.79f, 0.83f)
}

/** Estilo Expressivo: troca de expressão sozinho a cada poucos segundos. */
private fun idle(b: EyeFrame, t: Float, expressive: Boolean, isRight: Boolean): EyeFrame {
    if (!expressive || b.scan > 0f) return b
    val slot = (t / 6f).toInt()
    val p = (t % 6f) / 6f
    val w = window(p, 0.1f, 0.2f, 0.8f, 0.92f)
    return when ((slot * 7 + 3) % 6) {
        // Travesso: pálpebras baixas olhando de lado
        0 -> b.copy(lid = max(b.lid, 0.45f * w), look = b.look + Offset(0.7f * w, 0f), brow = b.brow + 0.4f * w)
        // Desconfiado: um olho apertado e a sobrancelha do outro levantada
        1 -> if (isRight) b.copy(browUp = b.browUp + 0.8f * w) else b.copy(lid = max(b.lid, 0.55f * w), brow = b.brow + 0.5f * w)
        // Convencido: pálpebras pela metade e sobrancelhas para cima
        2 -> b.copy(lid = max(b.lid, 0.4f * w), browUp = b.browUp + 0.5f * w)
        // Curioso: olhos grandes olhando para cima
        3 -> b.copy(scale = 1f + 0.08f * w, browUp = b.browUp + 0.6f * w, look = b.look + Offset(0f, -0.5f * w))
        // Neutro
        else -> b
    }
}

/** Expressão de cada olho para a animação [k] no progresso [p]. */
private fun frameFor(k: AnimKind, p: Float, b: EyeFrame, isRight: Boolean): EyeFrame {
    if (p >= 1f) return b
    return when (k) {
        AnimKind.MESSAGE -> b.copy(
            pupil = 1f + 0.35f * window(p, 0f, 0.1f, 0.4f, 0.7f),
            look = b.look + Offset(0.7f * window(p, 0.05f, 0.15f, 0.5f, 0.7f), 0f),
            scale = 1f + 0.08f * window(p, 0f, 0.08f, 0.3f, 0.5f),
            browUp = b.browUp + 0.6f * window(p, 0f, 0.1f, 0.4f, 0.7f),
        )
        AnimKind.GROUP -> b.copy(
            pupil = 1f + 0.35f * window(p, 0f, 0.1f, 0.5f, 0.8f),
            bounce = b.bounce + (if (isRight) sin(p * PI_F * 6f) else -sin(p * PI_F * 6f)) * 0.12f * (1f - p),
        )
        AnimKind.ALERT -> b.copy(
            scale = 1f + 0.15f * window(p, 0f, 0.08f, 0.7f, 1f),
            look = b.look + Offset(0.8f * window(p, 0.1f, 0.2f, 0.75f, 0.95f), 0f),
            open = min(b.open, doubleBlink(p, 0.78f, 0.98f)),
            browUp = b.browUp + 0.8f * window(p, 0f, 0.1f, 0.7f, 1f),
        )
        AnimKind.TAP -> b.copy(open = min(b.open, doubleBlink(p, 0f, 1f)))
        AnimKind.SURPRISED -> {
            val w = window(p, 0f, 0.1f, 0.8f, 1f)
            b.copy(scale = 1f + 0.25f * w, pupil = 1f - 0.4f * w, open = 1f, lid = b.lid * (1f - w), browUp = b.browUp + w)
        }
        AnimKind.ANGRY -> {
            val w = window(p, 0f, 0.1f, 0.85f, 1f)
            b.copy(angry = max(b.angry, w), brow = max(b.brow, w), pupil = 1f - 0.25f * w, bounce = b.bounce + sin(p * PI_F * 14f) * 0.05f * w)
        }
        AnimKind.HAPPY -> b.copy(happy = max(b.happy, window(p, 0f, 0.15f, 0.8f, 1f)), browUp = b.browUp + 0.4f)
        AnimKind.WINK_RIGHT -> if (isRight) b.copy(happy = window(p, 0f, 0.2f, 0.65f, 0.95f)) else b.copy(browUp = b.browUp + 0.5f * window(p, 0f, 0.2f, 0.65f, 0.95f))
        AnimKind.SLEEPY -> {
            val w = window(p, 0f, 0.2f, 0.8f, 1f)
            b.copy(open = min(b.open, 1f - 0.65f * w), lid = max(b.lid, 0.7f * w))
        }
        AnimKind.DIZZY -> b.copy(dizzy = window(p, 0f, 0.1f, 0.85f, 1f))
        AnimKind.LOOK_AROUND -> {
            val w = window(p, 0f, 0.1f, 0.85f, 1f)
            b.copy(look = b.look + Offset(sin(p * PI_F * 4f) * 0.9f * w, -0.2f * w))
        }
        AnimKind.SICK -> {
            val w = window(p, 0f, 0.1f, 0.85f, 1f)
            b.copy(
                sick = max(b.sick, w),
                dizzy = 0.6f * window(p, 0.05f, 0.15f, 0.45f, 0.6f),
                look = b.look + Offset(sin(p * PI_F * 5f) * 0.7f * w, 0.3f * w),
                open = min(b.open, 1f - 0.35f * w),
                lid = max(b.lid, 0.4f * w),
                brow = min(b.brow, -0.8f * w),
            )
        }
    }
}

// ------------------------------------------------------------------
// Desenho
// ------------------------------------------------------------------

private fun eyeSize(shape: EyeShape, r: Float): Size = when (shape) {
    EyeShape.ROUND -> Size(r, r)
    EyeShape.ALMOND -> Size(r * 1.18f, r * 0.82f)
    EyeShape.WIDE -> Size(r * 1.3f, r * 0.72f)
}

private fun DrawScope.drawEye(
    c0: Offset,
    r: Float,
    s: EyeSettings,
    angle: Float,
    f: EyeFrame,
    isRight: Boolean,
    custom: ImageBitmap?,
) {
    if (s.style == EyeStyle.ROBOT) {
        drawRobotEye(c0, r, s, f, isRight)
        return
    }
    if (s.style == EyeStyle.EXPRESSIVE) {
        drawExpressiveEye(c0, r, s, f, isRight)
        return
    }
    val half = eyeSize(s.shape, r * f.scale)
    val c = Offset(c0.x, c0.y + f.bounce * r)
    val irisBase = Color(s.irisColor)
    val iris = lerp(lerp(lerp(irisBase, SickGreen, 0.7f * f.sick), Color(0xFFFF1744), 0.6f * f.angry), ScanGreen, f.scan)
    val accent = Color(s.accentColor)
    val sclera = if (s.darkSclera) Color(0xFF0C0F16) else Color.White
    val strokeW = r * 0.2f

    // Olho fechado sorrindo (^)
    if (f.happy > 0.02f) {
        drawArc(
            iris, startAngle = 200f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(c.x - half.width * 0.85f, c.y - half.height * 0.35f),
            size = Size(half.width * 1.7f, half.height * 1.3f),
            alpha = f.happy, style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
        if (f.happy > 0.6f) return
    }

    val open = (f.open * (1f - f.happy)).coerceIn(0f, 1f)
    if (open < 0.12f) {
        // fechado: um tracinho
        drawLine(iris, Offset(c.x - half.width * 0.8f, c.y), Offset(c.x + half.width * 0.8f, c.y), strokeWidth = strokeW * 0.7f, cap = StrokeCap.Round)
        return
    }

    // Brilho em volta (fundo escuro)
    if (s.glow && s.darkSclera) {
        drawOval(
            Brush.radialGradient(listOf(iris.copy(alpha = 0.35f), Color.Transparent), center = c, radius = r * 1.5f),
            topLeft = Offset(c.x - r * 1.5f, c.y - r * 1.5f), size = Size(r * 3f, r * 3f)
        )
    }

    val eyePath = Path().apply {
        addOval(Rect(c.x - half.width, c.y - half.height * open, c.x + half.width, c.y + half.height * open))
    }
    // Pálpebra de bravo: corta o canto de dentro do olho em diagonal
    val lidPath = Path().apply {
        val side = if (isRight) 1f else -1f
        val inner = c.x - side * half.width * 1.3f
        val outer = c.x + side * half.width * 1.3f
        val drop = f.angry
        moveTo(outer, c.y - half.height * (1.2f - 0.15f * drop))
        lineTo(inner, c.y - half.height * (1.2f - 1.15f * drop))
        lineTo(inner, c.y + half.height * 1.5f)
        lineTo(outer, c.y + half.height * 1.5f)
        close()
    }

    clipPath(eyePath) {
        clipPath(lidPath) {
            drawRect(sclera, topLeft = Offset(c.x - half.width, c.y - half.height), size = Size(half.width * 2f, half.height * 2f))

            val maxLook = Offset(half.width * 0.32f, half.height * 0.28f)
            val ic = Offset(
                c.x + f.look.x.coerceIn(-1f, 1f) * maxLook.x,
                c.y + f.look.y.coerceIn(-1f, 1f) * maxLook.y
            )
            val ri = min(half.width, half.height) * 0.78f
            drawIris(ic, ri, s, iris, accent, angle, f, custom)

            // Brilhos fixos (não giram)
            drawCircle(Color.White, radius = ri * 0.2f, center = ic + Offset(-ri * 0.38f, -ri * 0.4f), alpha = 0.9f)
            drawCircle(Color.White, radius = ri * 0.09f, center = ic + Offset(ri * 0.35f, ri * 0.32f), alpha = 0.8f)
        }
    }

    // Contorno do olho
    val outline = if (s.darkSclera) iris.copy(alpha = 0.55f) else Color(0xFF1B1B24)
    drawOval(
        outline,
        topLeft = Offset(c.x - half.width, c.y - half.height * open),
        size = Size(half.width * 2f, half.height * 2f * open),
        style = Stroke(width = r * 0.07f)
    )
    if (f.angry > 0.05f) {
        val side = if (isRight) 1f else -1f
        drawLine(
            iris,
            Offset(c.x + side * half.width * 1.1f, c.y - half.height * (1.15f - 0.15f * f.angry)),
            Offset(c.x - side * half.width * 1.1f, c.y - half.height * (1.15f - 1.1f * f.angry)),
            strokeWidth = strokeW * 0.8f, cap = StrokeCap.Round, alpha = f.angry
        )
    }
}

private fun DrawScope.drawIris(
    c: Offset,
    ri: Float,
    s: EyeSettings,
    iris: Color,
    accent: Color,
    angle: Float,
    f: EyeFrame,
    custom: ImageBitmap?,
) {
    val pupilR = ri * 0.36f * f.pupil
    when (s.style) {
        EyeStyle.ROBOT, EyeStyle.EXPRESSIVE -> Unit // desenhados à parte
        EyeStyle.CLASSIC -> {
            drawCircle(
                Brush.radialGradient(listOf(lerp(iris, Color.White, 0.35f), iris, lerp(iris, Color.Black, 0.35f)), center = c, radius = ri),
                radius = ri, center = c
            )
            drawCircle(Color.Black, radius = pupilR, center = c)
        }
        EyeStyle.CAT -> {
            drawCircle(
                Brush.radialGradient(listOf(lerp(iris, Color.White, 0.3f), iris, lerp(accent, Color.Black, 0.2f)), center = c, radius = ri),
                radius = ri, center = c
            )
            val w = ri * 0.22f * f.pupil * f.pupil
            drawOval(Color.Black, topLeft = Offset(c.x - w, c.y - ri * 0.85f), size = Size(w * 2f, ri * 1.7f))
        }
        EyeStyle.SPIRAL -> {
            drawCircle(iris, radius = ri, center = c)
            rotate(angle, c) {
                for (arm in 0 until 3) {
                    val path = Path()
                    val steps = 24
                    for (i in 0..steps) {
                        val t = i / steps.toFloat()
                        val rr = pupilR + (ri - pupilR) * t
                        val th = (arm * 120f + t * 300f) * PI_F / 180f
                        val x = c.x + cos(th) * rr
                        val y = c.y + sin(th) * rr
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, accent, style = Stroke(width = ri * 0.16f, cap = StrokeCap.Round))
                }
            }
            drawCircle(Color.Black, radius = pupilR, center = c)
        }
        EyeStyle.PETALS -> {
            drawCircle(lerp(iris, Color.Black, 0.25f), radius = ri, center = c)
            rotate(angle, c) {
                for (k in 0 until 6) {
                    rotate(k * 60f, c) {
                        drawOval(
                            iris, topLeft = Offset(c.x - ri * 0.2f, c.y - ri * 0.98f),
                            size = Size(ri * 0.4f, ri * 0.66f)
                        )
                        drawOval(
                            accent, topLeft = Offset(c.x - ri * 0.08f, c.y - ri * 0.86f),
                            size = Size(ri * 0.16f, ri * 0.38f)
                        )
                    }
                }
            }
            drawCircle(accent, radius = pupilR * 1.35f, center = c, alpha = 0.8f)
            drawCircle(Color.Black, radius = pupilR, center = c)
        }
        EyeStyle.GALAXY -> {
            drawCircle(
                Brush.radialGradient(listOf(lerp(accent, Color.White, 0.2f), accent, lerp(iris, Color.Black, 0.5f)), center = c, radius = ri),
                radius = ri, center = c
            )
            rotate(angle, c) {
                for (arm in 0 until 2) {
                    for (i in 0 until 9) {
                        val t = i / 9f
                        val rr = pupilR + (ri - pupilR) * t
                        val th = (arm * 180f + t * 260f) * PI_F / 180f
                        drawCircle(
                            if (i % 3 == 0) Color.White else iris,
                            radius = ri * (0.07f - 0.04f * t),
                            center = Offset(c.x + cos(th) * rr, c.y + sin(th) * rr),
                            alpha = 0.9f - 0.4f * t
                        )
                    }
                }
            }
            drawCircle(Color.Black, radius = pupilR, center = c)
        }
        EyeStyle.CRYSTAL -> {
            rotate(angle, c) {
                for (k in 0 until 6) {
                    val a1 = (k * 60f) * PI_F / 180f
                    val a2 = ((k + 1) * 60f) * PI_F / 180f
                    val path = Path().apply {
                        moveTo(c.x, c.y)
                        lineTo(c.x + cos(a1) * ri, c.y + sin(a1) * ri)
                        lineTo(c.x + cos(a2) * ri, c.y + sin(a2) * ri)
                        close()
                    }
                    drawPath(path, if (k % 2 == 0) iris else lerp(iris, accent, 0.55f))
                }
                val hex = Path()
                for (k in 0..6) {
                    val a = (k * 60f) * PI_F / 180f
                    val x = c.x + cos(a) * pupilR * 1.1f
                    val y = c.y + sin(a) * pupilR * 1.1f
                    if (k == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
                }
                hex.close()
                drawPath(hex, Color.Black)
            }
        }
        EyeStyle.CUSTOM -> {
            if (custom != null) {
                val clip = Path().apply { addOval(Rect(c.x - ri, c.y - ri, c.x + ri, c.y + ri)) }
                clipPath(clip) {
                    rotate(angle, c) {
                        drawImage(
                            custom,
                            dstOffset = IntOffset((c.x - ri).roundToInt(), (c.y - ri).roundToInt()),
                            dstSize = IntSize((ri * 2f).roundToInt(), (ri * 2f).roundToInt())
                        )
                    }
                }
            } else {
                drawCircle(iris, radius = ri, center = c)
                drawCircle(Color.Black, radius = pupilR, center = c)
            }
        }
    }

    // Tonto: espiral girando por cima da íris
    if (f.dizzy > 0.02f) {
        val path = Path()
        for (i in 0..40) {
            val t = i / 40f
            val rr = ri * 0.95f * t
            val th = t * 4f * PI_F + angle * PI_F / 30f
            val x = c.x + cos(th) * rr
            val y = c.y + sin(th) * rr
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawCircle(Color.White, radius = ri, center = c, alpha = 0.9f * f.dizzy)
        drawPath(path, Color.Black, alpha = f.dizzy, style = Stroke(width = ri * 0.12f, cap = StrokeCap.Round))
    }
}

// ------------------------------------------------------------------
// Estilo Robô: retângulos verticais arredondados, brilhantes, centro claro
// ------------------------------------------------------------------

private fun DrawScope.drawRobotEye(c0: Offset, r: Float, s: EyeSettings, f: EyeFrame, isRight: Boolean) {
    val glowColor = lerp(lerp(lerp(Color(s.irisColor), SickGreen, 0.75f * f.sick), Color(0xFFFF1744), 0.7f * f.angry), ScanGreen, f.scan)
    val core = lerp(lerp(lerp(Color(s.accentColor), Color(0xFFE6EE9C), 0.6f * f.sick), Color(0xFFFFCDD2), 0.6f * f.angry), Color(0xFFB9F6CA), f.scan)
    val w = r * 1.0f * f.scale
    val h = r * 1.75f * f.scale
    // O olho inteiro anda para onde olha
    val c = Offset(
        c0.x + f.look.x.coerceIn(-1f, 1f) * r * 0.32f,
        c0.y + f.look.y.coerceIn(-1f, 1f) * r * 0.22f + f.bounce * r
    )
    val strokeW = r * 0.22f

    // Fechado sorrindo (^)
    if (f.happy > 0.02f) {
        drawArc(
            glowColor, startAngle = 205f, sweepAngle = 130f, useCenter = false,
            topLeft = Offset(c.x - w * 0.75f, c.y - h * 0.18f),
            size = Size(w * 1.5f, h * 0.7f),
            alpha = f.happy, style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
        if (f.happy > 0.6f) return
    }

    val open = (f.open * (1f - f.happy)).coerceIn(0f, 1f)
    val hh = (h * open).coerceAtLeast(r * 0.16f)
    val top = c.y - hh / 2f
    val corner = androidx.compose.ui.geometry.CornerRadius(w * 0.42f, w * 0.42f)
    val glowBoost = (f.pupil - 1f).coerceAtLeast(0f) * 2f   // brilha mais quando chega mensagem

    // Brilho em volta (camadas que vão sumindo)
    if (s.glow) {
        for (i in 4 downTo 1) {
            val g = r * 0.14f * i * (1f + glowBoost * 0.5f)
            drawRoundRect(
                glowColor, topLeft = Offset(c.x - w / 2f - g, top - g), size = Size(w + g * 2f, hh + g * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.42f + g, w * 0.42f + g),
                alpha = (0.07f + 0.04f * glowBoost) * (5 - i)
            )
        }
    }

    // Pálpebra de bravo: corte em diagonal no canto de dentro
    val lid = Path().apply {
        val side = if (isRight) 1f else -1f
        val inner = c.x - side * w
        val outer = c.x + side * w
        moveTo(outer, top - h * 0.1f + h * 0.05f * f.angry)
        lineTo(inner, top - h * 0.1f + h * 0.55f * f.angry)
        lineTo(inner, top + hh + h)
        lineTo(outer, top + hh + h)
        close()
    }
    clipPath(lid) {
        // Contorno brilhante + miolo claro
        drawRoundRect(glowColor, topLeft = Offset(c.x - w / 2f, top), size = Size(w, hh), cornerRadius = corner)
        val inset = w * 0.16f
        if (hh > inset * 2.5f) {
            drawRoundRect(
                Brush.verticalGradient(listOf(core, lerp(core, glowColor, 0.25f)), startY = top, endY = top + hh),
                topLeft = Offset(c.x - w / 2f + inset, top + inset),
                size = Size(w - inset * 2f, hh - inset * 2f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.3f, w * 0.3f)
            )
        }
        // Tonto: espiral escura girando por dentro
        if (f.dizzy > 0.02f) {
            val path = Path()
            for (i in 0..36) {
                val t = i / 36f
                val rr = w * 0.42f * t
                val th = t * 4f * PI_F + f.dizzy * 6f
                val x = c.x + cos(th) * rr
                val y = c.y + sin(th) * rr
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, Color(0xFF0B3D2E), alpha = f.dizzy, style = Stroke(width = w * 0.1f, cap = StrokeCap.Round))
        }
    }
}

// ------------------------------------------------------------------
// Estilo Expressivo: olhos de desenho com pálpebras e sobrancelhas
// ------------------------------------------------------------------

private fun DrawScope.drawExpressiveEye(c0: Offset, r: Float, s: EyeSettings, f: EyeFrame, isRight: Boolean) {
    val iris = lerp(lerp(lerp(Color(s.irisColor), SickGreen, 0.7f * f.sick), Color(0xFFFF1744), 0.5f * f.angry), ScanGreen, f.scan)
    val ink = lerp(iris, Color.White, 0.55f)
    val sclera = if (s.darkSclera) Color(0xFF14161E) else Color(0xFFF7F7F2)
    val hw = r * 1.05f * f.scale
    val hh = r * 0.62f * f.scale
    val c = Offset(c0.x, c0.y + r * 0.12f + f.bounce * r)
    val side = if (isRight) 1f else -1f          // +1 = lado de fora à direita
    val stroke = r * 0.16f

    // Sobrancelha: brava (canto de dentro desce), preocupada (canto de dentro sobe), levantada
    val browY = c.y - hh - r * 0.32f - f.browUp.coerceIn(0f, 1.2f) * r * 0.22f
    val innerX = c.x - side * hw * 0.85f
    val outerX = c.x + side * hw * 0.85f
    val brow = f.brow.coerceIn(-1f, 1f)
    val innerY = browY + brow * r * 0.3f
    val outerY = browY - brow * r * 0.1f
    drawLine(ink, Offset(innerX, innerY), Offset(outerX, outerY), strokeWidth = stroke, cap = StrokeCap.Round)

    // Fechado sorrindo (^)
    if (f.happy > 0.02f) {
        drawArc(
            ink, startAngle = 200f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(c.x - hw * 0.85f, c.y - hh * 0.5f), size = Size(hw * 1.7f, hh * 1.5f),
            alpha = f.happy, style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        if (f.happy > 0.6f) return
    }
    val open = (f.open * (1f - f.happy)).coerceIn(0f, 1f)
    if (open < 0.12f) {
        drawLine(ink, Offset(c.x - hw * 0.85f, c.y), Offset(c.x + hw * 0.85f, c.y), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
        return
    }

    val top = c.y - hh * open
    val bottom = c.y + hh * open
    val eye = Path().apply { addOval(Rect(c.x - hw, top, c.x + hw, bottom)) }
    // Pálpebra de cima: desce reta (sono, desconfiança) e inclina quando bravo
    val lid = f.lid.coerceIn(0f, 0.9f)
    val lidInner = top + (bottom - top) * (lid + 0.35f * f.angry.coerceIn(0f, 1f))
    val lidOuter = top + (bottom - top) * lid
    val visible = Path().apply {
        moveTo(c.x - side * hw * 1.2f, lidInner)
        lineTo(c.x + side * hw * 1.2f, lidOuter)
        lineTo(c.x + side * hw * 1.2f, bottom + hh)
        lineTo(c.x - side * hw * 1.2f, bottom + hh)
        close()
    }
    clipPath(eye) {
        clipPath(visible) {
            drawRect(sclera, topLeft = Offset(c.x - hw, top), size = Size(hw * 2f, bottom - top))
            val ic = Offset(
                c.x + f.look.x.coerceIn(-1f, 1f) * hw * 0.45f,
                c.y + f.look.y.coerceIn(-1f, 1f) * hh * 0.35f
            )
            val ri = hh * 0.95f
            drawCircle(
                Brush.radialGradient(listOf(lerp(iris, Color.White, 0.3f), iris, lerp(iris, Color.Black, 0.45f)), center = ic, radius = ri),
                radius = ri, center = ic
            )
            drawCircle(Color.Black, radius = ri * 0.45f * f.pupil, center = ic)
            drawCircle(Color.White, radius = ri * 0.18f, center = ic + Offset(-ri * 0.3f, -ri * 0.32f), alpha = 0.9f)
            if (f.dizzy > 0.02f) {
                val path = Path()
                for (i in 0..30) {
                    val tt = i / 30f
                    val rr = ri * 0.9f * tt
                    val th = tt * 4f * PI_F + f.dizzy * 6f
                    if (i == 0) path.moveTo(ic.x, ic.y) else path.lineTo(ic.x + cos(th) * rr, ic.y + sin(th) * rr)
                }
                drawPath(path, Color.White, alpha = f.dizzy, style = Stroke(width = ri * 0.14f, cap = StrokeCap.Round))
            }
        }
    }
    // Contorno do olho e linha da pálpebra
    drawOval(ink, topLeft = Offset(c.x - hw, top), size = Size(hw * 2f, bottom - top), style = Stroke(width = stroke * 0.55f))
    if (lid > 0.04f || f.angry > 0.04f) {
        drawLine(
            ink, Offset(c.x - side * hw * 0.98f, lidInner), Offset(c.x + side * hw * 0.98f, lidOuter),
            strokeWidth = stroke * 0.9f, cap = StrokeCap.Round
        )
    }
}


// ------------------------------------------------------------------
// Óculos: desenhados por cima dos olhos e reagindo junto com eles
// ------------------------------------------------------------------

/**
 * Os óculos acompanham os olhos:
 *  - balançam junto com a música e tremem na ligação
 *  - escorregam pelo "nariz" com sono e quando cochila
 *  - pulam para cima no susto e quando sorri
 *  - ficam tortos com enjoo e tontura
 *  - os de sol sobem para a testa na leitura facial
 *  - um brilho passa pelas lentes de vez em quando
 */
private fun DrawScope.drawGlasses(
    frameStyle: GlassesFrame,
    lensStyle: GlassesLens,
    sizeFactor: Float,
    colorOverride: Long,
    r: Float,
    l: EyeFrame,
    rt: EyeFrame,
    t: Float,
    mood: EyeMood,
) {
    val w = size.width
    val h = size.height
    val k = sizeFactor.coerceIn(0.7f, 1.4f)
    val bounce = (l.bounce + rt.bounce) / 2f
    val scale = (l.scale + rt.scale) / 2f
    val happy = max(l.happy, rt.happy)
    val surprise = ((max(l.browUp, rt.browUp) - 0.4f).coerceIn(0f, 1f)) * (if (scale > 1.05f) 1f else 0.5f)
    val sleepy = (mood.sleepy * (1f - mood.stress)).coerceIn(0f, 1f)
    val closedness = 1f - ((l.open + rt.open) / 2f).coerceIn(0f, 1f)
    var dy = bounce * r +
        r * 0.18f * sleepy + r * 0.15f * closedness * sleepy -  // escorrega com sono
        r * 0.28f * surprise -                                   // pula no susto
        r * 0.1f * happy                                         // bochechas empurram ao sorrir
    if (mood.scanning && lensStyle.dark) dy -= r * 1.15f * k     // óculos escuros sobem para a testa
    val tilt = max(l.sick, rt.sick) * 10f * sin(t * 2.3f) +
        max(l.dizzy, rt.dizzy) * 14f * sin(t * 6f) +
        (if (mood.vibrate) sin(t * 80f) * 3f else 0f)
    val dx = ((l.look.x + rt.look.x) / 2f).coerceIn(-1f, 1f) * r * 0.08f  // acompanha um pouquinho o olhar

    // Óculos maiores afastam as lentes do centro (para não se sobreporem); menores aproximam
    val spread = (k - 1f) * r * 0.95f
    val c1 = Offset(w * 0.28f + dx - spread, h / 2f + dy)
    val c2 = Offset(w * 0.72f + dx + spread, h / 2f + dy)
    val center = Offset(w / 2f + dx, h / 2f + dy)

    val frame = if (colorOverride != 0L) Color(colorOverride) else when (frameStyle) {
        GlassesFrame.ROUND_THIN, GlassesFrame.RECT_THIN -> Color(0xFFB0BEC5)
        GlassesFrame.AVIATOR -> Color(0xFFD4AF37)
        else -> Color(0xFF111214)
    }
    val lens = Color(lensStyle.tint)
    val thick = r * (if (frameStyle.thin) 0.08f else 0.2f) * k.coerceAtMost(1.2f)
    val gs = scale.coerceIn(0.9f, 1.25f) * k

    fun lensPath(c: Offset, isRight: Boolean): Path = Path().apply {
        val side = if (isRight) 1f else -1f
        when (frameStyle) {
            GlassesFrame.ROUND, GlassesFrame.ROUND_THIN, GlassesFrame.BIG_ROUND -> {
                val rr = r * (if (frameStyle == GlassesFrame.BIG_ROUND) 1.07f else 1.0f) * gs
                addOval(Rect(c.x - rr, c.y - rr, c.x + rr, c.y + rr))
            }
            GlassesFrame.RECT_THIN -> {
                val hw = r * 1.06f * gs
                val hh = r * 0.7f * gs
                addRoundRect(RoundRect(c.x - hw, c.y - hh, c.x + hw, c.y + hh, CornerRadius(r * 0.3f * gs)))
            }
            GlassesFrame.SQUARE -> {
                val hw = r * 1.04f * gs
                val hh = r * 0.88f * gs
                addRoundRect(RoundRect(c.x - hw, c.y - hh, c.x + hw, c.y + hh, CornerRadius(r * 0.18f * gs)))
            }
            GlassesFrame.CLASSIC -> {
                // mais larga em cima, cantos de fora levantados
                val hw = r * 1.06f * gs
                val hh = r * 0.85f * gs
                moveTo(c.x - side * hw * 0.95f, c.y - hh * 0.8f)
                lineTo(c.x + side * hw, c.y - hh)
                quadraticTo(c.x + side * hw * 1.05f, c.y + hh * 0.3f, c.x + side * hw * 0.6f, c.y + hh * 0.85f)
                quadraticTo(c.x, c.y + hh * 1.05f, c.x - side * hw * 0.8f, c.y + hh * 0.6f)
                quadraticTo(c.x - side * hw * 1.02f, c.y, c.x - side * hw * 0.95f, c.y - hh * 0.8f)
                close()
            }
            GlassesFrame.CAT_EYE -> {
                // gatinho: ponta bem levantada para fora
                val hw = r * 1.06f * gs
                val hh = r * 0.75f * gs
                moveTo(c.x - side * hw * 0.9f, c.y - hh * 0.55f)
                quadraticTo(c.x, c.y - hh * 0.95f, c.x + side * hw * 1.18f, c.y - hh * 1.25f)
                quadraticTo(c.x + side * hw * 1.0f, c.y + hh * 0.5f, c.x + side * hw * 0.35f, c.y + hh * 0.95f)
                quadraticTo(c.x - side * hw * 0.6f, c.y + hh * 1.05f, c.x - side * hw * 0.95f, c.y + hh * 0.2f)
                quadraticTo(c.x - side * hw * 1.0f, c.y - hh * 0.3f, c.x - side * hw * 0.9f, c.y - hh * 0.55f)
                close()
            }
            GlassesFrame.AVIATOR -> {
                // gota: reta em cima, mais funda do lado de dentro
                val hw = r * 1.06f * gs
                val hh = r * 0.95f * gs
                moveTo(c.x - side * hw, c.y - hh * 0.75f)
                lineTo(c.x + side * hw, c.y - hh * 0.8f)
                quadraticTo(c.x + side * hw * 1.1f, c.y + hh * 0.2f, c.x + side * hw * 0.3f, c.y + hh * 0.95f)
                quadraticTo(c.x - side * hw * 0.6f, c.y + hh * 1.1f, c.x - side * hw * 0.95f, c.y + hh * 0.2f)
                quadraticTo(c.x - side * hw * 1.05f, c.y - hh * 0.4f, c.x - side * hw, c.y - hh * 0.75f)
                close()
            }
            GlassesFrame.NONE -> Unit
        }
    }

    rotate(tilt, center) {
        val p1 = lensPath(c1, isRight = false)
        val p2 = lensPath(c2, isRight = true)
        // hastes (de lado, só um pedacinho aparece)
        val armY = c1.y - r * 0.45f * gs
        drawLine(frame, Offset(c1.x - r * 1.02f * gs, armY), Offset(c1.x - r * 1.42f * gs, armY - r * 0.05f), strokeWidth = thick * 0.8f, cap = StrokeCap.Round)
        drawLine(frame, Offset(c2.x + r * 1.02f * gs, armY), Offset(c2.x + r * 1.42f * gs, armY - r * 0.05f), strokeWidth = thick * 0.8f, cap = StrokeCap.Round)
        // ponte
        val bridge = Path().apply {
            moveTo(c1.x + r * 0.95f * gs, c1.y - r * 0.25f * gs)
            quadraticTo(center.x, c1.y - r * 0.55f * gs, c2.x - r * 0.95f * gs, c2.y - r * 0.25f * gs)
        }
        drawPath(bridge, frame, style = Stroke(width = thick * 0.9f, cap = StrokeCap.Round))
        if (frameStyle == GlassesFrame.AVIATOR) {
            // barra dupla do aviador
            drawLine(frame, Offset(c1.x + r * 0.7f * gs, c1.y - r * 0.78f * gs), Offset(c2.x - r * 0.7f * gs, c2.y - r * 0.78f * gs), strokeWidth = thick, cap = StrokeCap.Round)
        }

        for (p in listOf(p1, p2)) {
            clipPath(p) {
                // lente: cor + degradê (mais escura em cima nas escuras)
                drawRect(lens, topLeft = Offset(-w, -h), size = Size(w * 3f, h * 3f))
                if (lensStyle.dark) {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent), startY = c1.y - r * gs, endY = c1.y + r * gs),
                        topLeft = Offset(-w, -h), size = Size(w * 3f, h * 3f)
                    )
                }
                // espelhada: faixas de reflexo na diagonal
                if (lensStyle == GlassesLens.MIRROR) {
                    for (i in 0..2) {
                        for (c in listOf(c1, c2)) {
                            val x0 = c.x - r * 1.6f * gs + i * r * 0.55f * gs
                            rotate(-35f, Offset(x0, c.y)) {
                                drawRect(Color.White.copy(alpha = 0.55f - i * 0.12f), topLeft = Offset(x0, c.y - r * 3f), size = Size(r * 0.18f * gs, r * 6f))
                            }
                        }
                    }
                }
                // brilho que passa pela lente de vez em quando
                val gp = (t % 6f) / 6f
                if (gp < 0.25f && t > 0f) {
                    val gx = c1.x - r * 2f + (c2.x - c1.x + r * 4f) * (gp / 0.25f)
                    rotate(-30f, Offset(gx, c1.y)) {
                        drawRect(Color.White.copy(alpha = 0.35f), topLeft = Offset(gx, c1.y - r * 3f), size = Size(r * 0.3f, r * 6f))
                    }
                } else {
                    // reflexo parado no canto
                    for (c in listOf(c1, c2)) {
                        drawLine(
                            Color.White.copy(alpha = if (lensStyle.dark) 0.35f else 0.5f),
                            Offset(c.x - r * 0.6f * gs, c.y - r * 0.35f * gs), Offset(c.x - r * 0.25f * gs, c.y - r * 0.7f * gs),
                            strokeWidth = r * 0.1f, cap = StrokeCap.Round
                        )
                    }
                }
            }
            // armação
            drawPath(p, frame, style = Stroke(width = thick, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}
