package com.seupacote.dynamicisland.characters

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.AvatarMove
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interação do avatar com a notificação mostrada na ilha.
 * Tudo em pixels, relativo ao canto superior esquerdo do corpo da ilha.
 */
data class InteractionGeometry(
    val avatarCenter: Offset,
    val avatarSize: Float,
    val icon: Offset,
    val content: Rect,
)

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
 * [move] = null para personagem importado (sem interação). [dp] = 1dp em px.
 */
fun notificationFx(move: AvatarMove?, kind: AnimKind, p: Float, dp: Float, avatarPx: Float): NotifFx {
    if (move == null || p >= 1f) return NoFx
    if (kind == AnimKind.GROUP) {
        return NotifFx(contentScale = 0.9f + 0.1f * easeOutBack(seg(p, 0.05f, 0.3f)), contentAlpha = smooth(0.02f, 0.2f, p))
    }
    if (kind != AnimKind.SIGNATURE) return NoFx
    // Entrada padrão: a notificação "salta" para dentro
    val pop = NotifFx(contentScale = 0.85f + 0.15f * easeOutBack(seg(p, 0.06f, 0.3f)), contentAlpha = smooth(0.02f, 0.18f, p))
    return when (move) {
        AvatarMove.HEARTS -> {
            val pulse = sin(seg(p, 0.55f, 0.8f) * PI_F)
            pop.copy(iconScaleX = 1f + 0.3f * pulse, iconScaleY = 1f + 0.3f * pulse)
        }
        AvatarMove.THUMBS_UP -> {
            val pulse = sin(seg(p, 0.25f, 0.42f) * PI_F)
            pop.copy(iconScaleX = 1f + 0.25f * pulse, iconScaleY = 1f + 0.25f * pulse, iconRot = 12f * pulse)
        }
        AvatarMove.DANCE -> pop.copy(iconRot = sin(p * PI_F * 6f) * 10f * window(p, 0.1f, 0.2f, 0.8f, 0.9f))
        AvatarMove.JUMP -> pop.copy(iconDy = -abs01(sin(seg(p, 0f, 0.8f) * PI_F * 2f)) * 4f * dp)
        AvatarMove.PHONE -> {
            val pulse = sin(seg(p, 0.4f, 0.55f) * PI_F)
            pop.copy(iconScaleX = 1f + 0.2f * pulse, iconScaleY = 1f + 0.2f * pulse)
        }
        AvatarMove.PEEK -> pop.copy(contentDx = -(1f - easeOutCubic(seg(p, 0.3f, 0.5f))) * 10f * dp * smooth(0f, 0.3f, p))
        else -> pop
    }
}

private fun abs01(v: Float) = if (v < 0f) -v else v

/** Camada por cima da ilha com efeitos que vão até a notificação. */
@Composable
fun InteractionLayer(
    move: AvatarMove?,
    anim: AvatarAnim,
    geometry: () -> InteractionGeometry?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        if (move == null) return@Canvas
        val p = anim.progress.value
        if (anim.kind != AnimKind.SIGNATURE || p >= 1f) return@Canvas
        val g = geometry() ?: return@Canvas
        drawInteraction(move, p, g)
    }
}

private val Confetti = listOf(
    Color(0xFFFF4081), Color(0xFFFFEB3B), Color(0xFF40C4FF), Color(0xFF69F0AE), Color(0xFFB388FF), Color(0xFFFF9100),
)

private fun DrawScope.confetti(r: Rect, s: Float, t: Float) {
    if (t <= 0f || t >= 1f) return
    for (k in 0 until 14) {
        val fx = ((k * 37) % 100) / 100f
        val x = r.left + r.width * fx
        val y = r.top - s * 0.2f + (r.height + s * 0.6f) * t * (0.6f + 0.4f * ((k * 53) % 100) / 100f)
        rotate(t * 540f + k * 40f, Offset(x, y)) {
            drawRect(
                Confetti[k % Confetti.size], topLeft = Offset(x - s * 0.03f, y - s * 0.015f),
                size = androidx.compose.ui.geometry.Size(s * 0.06f, s * 0.03f), alpha = 1f - t
            )
        }
    }
}

private fun DrawScope.burst(c: Offset, s: Float, t: Float, color: Color) {
    if (t <= 0f || t >= 1f) return
    for (k in 0 until 6) {
        val ang = k * PI_F / 3f + 0.4f
        sparkle(color, Offset(c.x + cos(ang) * s * 0.55f * t, c.y + sin(ang) * s * 0.55f * t), s * 0.1f * (1f - t), 1f - t)
    }
}

private fun DrawScope.drawInteraction(move: AvatarMove, p: Float, g: InteractionGeometry) {
    val s = g.avatarSize
    val ac = g.avatarCenter
    when (move) {
        // Corações saem das mãos e voam até a notificação
        AvatarMove.HEARTS -> {
            val from = Offset(ac.x, ac.y + s * 0.1f)
            for (k in 0 until 5) {
                val t = seg(p, 0.28f + k * 0.06f, 0.6f + k * 0.06f)
                if (t > 0f && t < 1f) {
                    val pos = lerp(from, g.icon, easeOutCubic(t)) - Offset(sin(t * PI_F * 2f + k) * s * 0.12f, sin(t * PI_F) * s * 0.45f)
                    heart(Color(0xFFFF4081), pos, s * (0.07f + 0.03f * sin(t * PI_F)), 1f - t * t)
                }
            }
            burst(g.icon, s, seg(p, 0.58f, 0.85f), Color(0xFFFF80AB))
        }
        // Joinha: brilhos no ícone
        AvatarMove.THUMBS_UP -> burst(g.icon, s, seg(p, 0.25f, 0.55f), Color(0xFFFFEB3B))
        // Pulo / dança: chuva de confete na notificação
        AvatarMove.JUMP -> confetti(g.content, s, seg(p, 0.12f, 0.85f))
        AvatarMove.DANCE -> {
            confetti(g.content, s, seg(p, 0.1f, 0.7f))
            // notas musicais (bolinhas) subindo
            for (k in 0 until 3) {
                val t = seg(p, 0.1f + k * 0.15f, 0.55f + k * 0.15f)
                if (t > 0f && t < 1f) {
                    val c = Offset(ac.x + s * (0.45f + 0.1f * k), ac.y - s * 0.2f - t * s * 0.6f)
                    drawCircle(Color.White, radius = s * 0.045f, center = c, alpha = 1f - t)
                    drawLine(Color.White, c + Offset(s * 0.04f, 0f), c + Offset(s * 0.04f, -s * 0.14f), strokeWidth = s * 0.02f, alpha = 1f - t)
                }
            }
        }
        // Celular: um brilho vai do celular até o ícone
        AvatarMove.PHONE -> {
            val t = seg(p, 0.3f, 0.45f)
            if (t > 0f && t < 1f) {
                val phone = Offset(ac.x + s * 0.3f, ac.y - s * 0.15f)
                for (k in 0 until 4) {
                    val tt = (t * 1.3f - k * 0.1f).coerceIn(0f, 1f)
                    drawCircle(Color(0xFF80DEEA), radius = s * 0.04f, center = lerp(phone, g.icon, tt), alpha = (1f - t) * 0.9f)
                }
            }
            burst(g.icon, s * 0.8f, seg(p, 0.42f, 0.6f), Color(0xFF80DEEA))
        }
        // Acenar: "ondinhas" perto da mão
        AvatarMove.WAVE -> {
            val w = window(p, 0.1f, 0.2f, 0.75f, 0.85f)
            if (w > 0f) {
                val h = Offset(ac.x + s * 0.42f, ac.y - s * 0.25f)
                for (k in 0 until 2) {
                    val r = s * (0.12f + 0.07f * k)
                    drawArc(
                        Color.White, startAngle = -60f, sweepAngle = 70f, useCenter = false,
                        topLeft = Offset(h.x - r, h.y - r), size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                        alpha = 0.7f * w * (0.6f + 0.4f * sin(p * PI_F * 7f + k)),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(s * 0.025f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
            }
        }
        AvatarMove.SPIN -> burst(ac, s * 1.2f, seg(p, 0.5f, 0.8f), Color(0xFFFFF59D))
        AvatarMove.PEEK -> Unit
    }
}
