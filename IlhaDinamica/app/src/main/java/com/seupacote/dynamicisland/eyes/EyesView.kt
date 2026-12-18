package com.seupacote.dynamicisland.eyes

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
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
)

// ------------------------------------------------------------------
// Componente
// ------------------------------------------------------------------

/**
 * Os dois olhos da ilha.
 * - piscam sozinhos, seguem a inclinação do celular ([gaze]) e balançam com a música
 * - estilos giratórios giram devagar e aceleram quando chega mensagem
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
) {
    val own = rememberEyeAnim(if (anim == null) reactionTick else 0, kind)
    val a = anim ?: own

    // Giro contínuo da íris (só nos estilos que giram)
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(eyes.style.rotates, eyes.spinRpm) {
        if (!eyes.style.rotates) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { t ->
                if (last != 0L) {
                    val dt = ((t - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    val p = a.progress.value
                    val boost = if (a.kind == AnimKind.MESSAGE || a.kind == AnimKind.GROUP || a.kind == AnimKind.ALERT) {
                        14f * window(p, 0f, 0.08f, 0.45f, 1f)
                    } else 0f
                    val base = eyes.spinRpm.coerceAtLeast(1) * 6f // graus por segundo
                    angle = (angle + base * (1f + boost) * dt) % 360f
                }
                last = t
            }
        }
    }

    val idle = rememberInfiniteTransition(label = "idle")
    val blink by idle.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 4600
                1f at 4150
                0.05f at 4250
                1f at 4380
            }
        ),
        label = "blink"
    )
    val beat by idle.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "beat"
    )
    val smoothGaze by animateOffsetAsState(
        targetValue = if (locked || !eyes.followMotion) Offset.Zero else gaze,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "gaze"
    )

    val customBitmap: ImageBitmap? = remember(eyes.customIrisPath, eyes.style) {
        if (eyes.style == EyeStyle.CUSTOM && eyes.customIrisPath != null) {
            runCatching { BitmapFactory.decodeFile(eyes.customIrisPath)?.asImageBitmap() }.getOrNull()
        } else null
    }

    Canvas(modifier.size(width, height)) {
        val p = a.progress.value
        val k = a.kind
        val base = EyeFrame(
            open = if (eyes.blink) blink else 1f,
            look = smoothGaze,
            bounce = if (musicPlaying && !locked) beat * 0.06f else 0f,
        )
        val left = frameFor(k, p, base, isRight = false)
        val right = frameFor(k, p, base, isRight = true)
        val r = min(size.height * 0.42f, size.width * 0.2f)
        drawEye(Offset(size.width * 0.28f, size.height / 2f), r, eyes, angle, left, isRight = false, customBitmap)
        drawEye(Offset(size.width * 0.72f, size.height / 2f), r, eyes, angle, right, isRight = true, customBitmap)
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
        )
        AnimKind.GROUP -> b.copy(
            pupil = 1f + 0.35f * window(p, 0f, 0.1f, 0.5f, 0.8f),
            bounce = b.bounce + (if (isRight) sin(p * PI_F * 6f) else -sin(p * PI_F * 6f)) * 0.12f * (1f - p),
        )
        AnimKind.ALERT -> b.copy(
            scale = 1f + 0.15f * window(p, 0f, 0.08f, 0.7f, 1f),
            look = b.look + Offset(0.8f * window(p, 0.1f, 0.2f, 0.75f, 0.95f), 0f),
            open = min(b.open, doubleBlink(p, 0.78f, 0.98f)),
        )
        AnimKind.TAP -> b.copy(open = min(b.open, doubleBlink(p, 0f, 1f)))
        AnimKind.SURPRISED -> {
            val w = window(p, 0f, 0.1f, 0.8f, 1f)
            b.copy(scale = 1f + 0.25f * w, pupil = 1f - 0.4f * w, open = 1f)
        }
        AnimKind.ANGRY -> {
            val w = window(p, 0f, 0.1f, 0.85f, 1f)
            b.copy(angry = w, pupil = 1f - 0.25f * w, bounce = sin(p * PI_F * 14f) * 0.05f * w)
        }
        AnimKind.HAPPY -> b.copy(happy = window(p, 0f, 0.15f, 0.8f, 1f))
        AnimKind.WINK_RIGHT -> if (isRight) b.copy(happy = window(p, 0f, 0.2f, 0.65f, 0.95f)) else b
        AnimKind.SLEEPY -> b.copy(open = min(b.open, 1f - 0.65f * window(p, 0f, 0.2f, 0.8f, 1f)))
        AnimKind.DIZZY -> b.copy(dizzy = window(p, 0f, 0.1f, 0.85f, 1f))
        AnimKind.LOOK_AROUND -> {
            val w = window(p, 0f, 0.1f, 0.85f, 1f)
            b.copy(look = b.look + Offset(sin(p * PI_F * 4f) * 0.9f * w, -0.2f * w))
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
    val half = eyeSize(s.shape, r * f.scale)
    val c = Offset(c0.x, c0.y + f.bounce * r)
    val irisBase = Color(s.irisColor)
    val iris = lerp(irisBase, Color(0xFFFF1744), 0.6f * f.angry)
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
        EyeStyle.ROBOT -> Unit // desenhado em drawRobotEye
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
    val glowColor = lerp(Color(s.irisColor), Color(0xFFFF1744), 0.7f * f.angry)
    val core = lerp(Color(s.accentColor), Color(0xFFFFCDD2), 0.6f * f.angry)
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
