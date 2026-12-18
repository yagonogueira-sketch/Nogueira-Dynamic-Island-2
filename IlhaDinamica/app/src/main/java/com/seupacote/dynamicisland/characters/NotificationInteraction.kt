package com.seupacote.dynamicisland.characters

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.seupacote.dynamicisland.data.AnimKind
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.lerp as lerpColor

/**
 * Interação dos mascotes com a notificação mostrada na ilha.
 * Tudo em pixels, relativo ao canto superior esquerdo do corpo da ilha.
 */
data class InteractionGeometry(
    val avatarCenter: Offset,
    val avatarSize: Float,
    val icon: Offset,
    val content: Rect,
) {
    /** Alvos relativos ao centro do mascote. */
    fun targets() = InteractionTargets(icon - avatarCenter, content.center - avatarCenter, content.width, content.height)
}

/** Como a notificação (nome + ícone) deve aparecer em cada quadro. */
data class NotifFx(
    val contentAlpha: Float = 1f,
    val contentScale: Float = 1f,
    /** 0..1: quanto do conteúdo está visível, abrindo do centro. */
    val reveal: Float = 1f,
    val contentDx: Float = 0f,
    val contentDy: Float = 0f,
    val iconRot: Float = 0f,
    val iconScaleX: Float = 1f,
    val iconScaleY: Float = 1f,
    val iconDx: Float = 0f,
    val iconDy: Float = 0f,
)

private val NoFx = NotifFx()

/**
 * Efeito na notificação para a animação atual.
 * [sig] = null para personagem personalizado (sem interação). [dp] = 1dp em px.
 */
fun notificationFx(sig: Signature?, kind: AnimKind, p: Float, dp: Float, avatarPx: Float): NotifFx {
    if (sig == null || kind != AnimKind.SIGNATURE || p >= 1f) return NoFx
    return when (sig) {
        // Aparece no meio das chamas, com o ícone pulsando de calor
        Signature.FIRE -> {
            val pulse = 1f + 0.15f * window(p, 0.35f, 0.4f, 0.45f, 0.55f)
            NotifFx(
                contentAlpha = smooth(0.2f, 0.4f, p),
                contentDx = sin(p * PI_F * 50f) * dp * window(p, 0.2f, 0.25f, 0.4f, 0.5f),
                iconScaleX = pulse, iconScaleY = pulse
            )
        }
        // O ícone é amassado quando a raposa senta em cima
        Signature.POUNCE -> {
            val w = window(p, 0.4f, 0.43f, 0.68f, 0.74f)
            NotifFx(iconScaleY = 1f - 0.3f * w, iconScaleX = 1f + 0.15f * w, iconDy = 3f * dp * w)
        }
        // Aparece depois que o rastro de fogo passa
        Signature.PHOENIX -> NotifFx(contentAlpha = smooth(0.3f, 0.5f, p))
        // A águia levanta o ícone e depois solta (ele quica)
        Signature.SWOOP -> {
            val lift = eagleLift(avatarPx)
            when {
                p < 0.36f -> NoFx
                p < 0.6f -> {
                    val l = smooth(0.36f, 0.48f, p)
                    NotifFx(iconDy = -lift * l, iconRot = sin(p * PI_F * 10f) * 6f * l)
                }
                p < 0.74f -> NotifFx(iconDy = -lift * (1f - easeOutBounce(seg(p, 0.6f, 0.74f))))
                else -> NoFx
            }
        }
        // O tubarão salta e dá um empurrãozinho no ícone
        Signature.SHARK -> {
            val bump = window(p, 0.5f, 0.53f, 0.56f, 0.64f)
            NotifFx(iconDy = -10f * dp * bump, iconRot = sin(p * PI_F * 30f) * 8f * bump)
        }
    }
}

/** Camada desenhada por cima da ilha com os efeitos que vão até a notificação. */
@Composable
fun InteractionLayer(
    def: CharacterDef?,
    anim: AvatarAnim,
    geometry: () -> InteractionGeometry?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        if (def == null) return@Canvas
        val p = anim.progress.value
        if (anim.kind != AnimKind.SIGNATURE || p >= 1f) return@Canvas
        val g = geometry() ?: return@Canvas
        drawInteraction(def, p, g)
    }
}

// ------------------------------------------------------------------

/** Poeirinha / respingo (px). */
private fun DrawScope.puff(c: Offset, radius: Float, t: Float, color: Color) {
    if (t <= 0f || t >= 1f) return
    val a = 1f - t
    for (k in 0 until 6) {
        val ang = PI_F + k * PI_F / 5f
        val r = radius * (0.3f + 0.7f * easeOutCubic(t))
        drawCircle(color, radius = radius * 0.28f * a + 1f, center = Offset(c.x + cos(ang) * r, c.y + sin(ang) * r * 0.6f), alpha = 0.8f * a)
    }
}

/** Gotinhas de água saltando (px). */
private fun DrawScope.splash(c: Offset, s: Float, t: Float) {
    if (t <= 0f || t >= 1f) return
    for (k in 0 until 7) {
        val dir = -0.9f + k * 0.3f
        val x = c.x + dir * s * 0.6f * t
        val y = c.y - sin(t * PI_F) * s * (0.5f + 0.25f * (1f - abs(dir)))
        drawCircle(Color(0xFF81D4FA), radius = s * 0.05f * (1f - t * 0.5f), center = Offset(x, y), alpha = 1f - t)
    }
}

private fun abs(v: Float) = if (v < 0f) -v else v

/** Peninha caindo (px). */
private fun DrawScope.feather(c: Offset, s: Float, color: Color, angle: Float, alpha: Float) {
    rotate(angle, c) {
        drawOval(color, topLeft = c - Offset(s * 0.05f, s * 0.14f), size = Size(s * 0.1f, s * 0.28f), alpha = alpha)
        drawLine(lerpColor(color, Color.Black, 0.3f), c + Offset(0f, -s * 0.14f), c + Offset(0f, s * 0.18f), strokeWidth = s * 0.012f, alpha = alpha)
    }
}

private fun DrawScope.drawInteraction(def: CharacterDef, p: Float, g: InteractionGeometry) {
    val s = g.avatarSize
    val ac = g.avatarCenter
    val r = g.content
    val t = g.targets()
    when (def.signature) {
        // Dragão: jato de fogo até a notificação e o ícone brilhando de calor
        Signature.FIRE -> {
            val on = window(p, 0.12f, 0.16f, 0.42f, 0.48f)
            if (on > 0f) {
                val mouth = Offset(ac.x + s * 0.05f, ac.y)
                val target = Offset(r.left + r.width * 0.35f, r.center.y)
                for (k in 0 until 18) {
                    val tt = (p * 5f + k / 18f) % 1f
                    val wob = sin(k * 1.7f + p * 40f) * s * 0.12f * tt
                    val pos = lerp(mouth, target, tt) + Offset(0f, wob)
                    val color = if (tt < 0.5f) lerpColor(Color(0xFFFFF176), Color(0xFFFF9800), tt * 2f)
                    else lerpColor(Color(0xFFFF9800), Color(0xFFE53935), (tt - 0.5f) * 2f)
                    drawCircle(color, radius = s * (0.05f + 0.13f * tt), center = pos, alpha = on * (1f - tt * 0.6f))
                }
            }
            val heat = window(p, 0.3f, 0.38f, 0.65f, 0.8f)
            if (heat > 0f) {
                drawCircle(Color(0xFFFF9800), radius = s * 0.45f, center = g.icon, alpha = 0.28f * heat)
                for (k in 0 until 5) {
                    val tt = (p * 3f + k * 0.2f) % 1f
                    drawCircle(
                        Color(0xFFFFB74D), radius = s * 0.03f,
                        center = g.icon + Offset((k - 2) * s * 0.12f, -tt * s * 0.6f), alpha = heat * (1f - tt)
                    )
                }
            }
        }
        // Raposa: poeirinha no pulo e na aterrissagem, corações quando senta no ícone
        Signature.POUNCE -> {
            val dust = Color(0xFFE0E0E0)
            puff(ac + Offset(0f, s * 0.42f), s * 0.35f, seg(p, 0.12f, 0.26f), dust)
            puff(g.icon, s * 0.35f, seg(p, 0.4f, 0.54f), dust)
            val perch = ac + foxPerch(t, s)
            for (k in 0 until 3) {
                val tt = seg(p, 0.5f + k * 0.05f, 0.66f + k * 0.05f)
                if (tt > 0f && tt < 1f) {
                    heart(
                        Color(0xFFFF4081), perch + Offset((k - 1) * s * 0.28f, -s * 0.55f - tt * s * 0.5f),
                        s * 0.09f, 1f - tt
                    )
                }
            }
        }
        // Fênix: rastro de fogo seguindo o voo em volta da notificação
        Signature.PHOENIX -> {
            for (k in 1..12) {
                val q = p - k * 0.012f
                if (q < 0.06f || q > 0.86f) continue
                val pos = ac + phoenixPos(q, t, s)
                val f = k / 13f
                drawCircle(
                    lerpColor(def.secondary, def.accent, f), radius = s * 0.16f * (1f - f),
                    center = pos, alpha = 0.75f * (1f - f)
                )
            }
            val embers = window(p, 0.3f, 0.4f, 0.75f, 0.85f)
            if (embers > 0f) {
                for (k in 0 until 6) {
                    val tt = (p * 2.5f + k / 6f) % 1f
                    val x = r.left + r.width * (0.1f + 0.16f * k)
                    star4(def.secondary, Offset(x, r.top + tt * r.height * 1.1f), s * 0.05f, 0.3f, embers * (1f - tt))
                }
            }
        }
        // Águia: rastro do mergulho, vento ao pegar o ícone e uma peninha caindo
        Signature.SWOOP -> {
            val grab = ac + eagleGrab(t, s)
            val dive = seg(p, 0.18f, 0.36f)
            if (dive > 0f && dive < 1f) {
                val e = easeIn(dive)
                val start = grab + Offset(s * 1.4f, -s * 2.2f)
                val pos = lerp(start, grab, e)
                for (k in -1..1) {
                    val off = Offset(k * s * 0.12f, k * s * 0.08f)
                    drawLine(
                        Color.White, pos + off + Offset(s * 0.2f, -s * 0.3f), pos + off + Offset(s * 0.7f, -s * 1.1f),
                        strokeWidth = s * 0.035f, cap = StrokeCap.Round, alpha = 0.6f * (1f - dive)
                    )
                }
            }
            puff(g.icon, s * 0.4f, seg(p, 0.36f, 0.48f), Color(0xFFECEFF1))
            val fall = seg(p, 0.4f, 1f)
            if (fall > 0f && fall < 1f) {
                val pos = g.icon + Offset(sin(fall * PI_F * 4f) * s * 0.3f, -s * 0.3f + fall * s * 1.0f)
                feather(pos, s, def.primary, sin(fall * PI_F * 4f) * 35f, 1f - fall * fall)
            }
        }
        // Tubarão: barbatana nadando na "água" sob a notificação e respingos no salto
        Signature.SHARK -> {
            val water = window(p, 0.1f, 0.16f, 0.74f, 0.82f)
            val waterY = r.bottom + s * 0.04f
            if (water > 0f) {
                val path = Path().apply {
                    moveTo(r.left - s * 0.3f, waterY)
                    var x = r.left - s * 0.3f
                    var up = true
                    while (x < r.right + s * 0.3f) {
                        val nx = x + s * 0.25f
                        quadraticTo(x + s * 0.125f, waterY + (if (up) -1f else 1f) * s * 0.06f, nx, waterY)
                        up = !up
                        x = nx
                    }
                }
                drawPath(path, Color(0xFF4FC3F7), alpha = 0.8f * water, style = Stroke(width = s * 0.04f, cap = StrokeCap.Round))
            }
            val swim = seg(p, 0.15f, 0.45f)
            if (swim > 0f && swim < 1f) {
                val x = mix(r.left - s * 0.2f, g.icon.x, smooth(0f, 1f, swim)) + sin(p * PI_F * 20f) * s * 0.02f
                val fin = Path().apply {
                    moveTo(x - s * 0.15f, waterY)
                    lineTo(x + s * 0.02f, waterY - s * 0.32f)
                    lineTo(x + s * 0.14f, waterY)
                    close()
                }
                drawPath(fin, def.primary)
                for (k in 1..3) {
                    drawArc(
                        Color.White, 200f, 140f, false,
                        topLeft = Offset(x - s * (0.2f + k * 0.18f), waterY - s * 0.05f),
                        size = Size(s * 0.18f, s * 0.08f), alpha = 0.7f * (1f - k / 4f),
                        style = Stroke(width = s * 0.025f, cap = StrokeCap.Round)
                    )
                }
            }
            splash(Offset(g.icon.x, waterY), s, seg(p, 0.45f, 0.58f))
            splash(Offset(g.icon.x, waterY), s * 0.8f, seg(p, 0.62f, 0.74f))
        }
    }
}
