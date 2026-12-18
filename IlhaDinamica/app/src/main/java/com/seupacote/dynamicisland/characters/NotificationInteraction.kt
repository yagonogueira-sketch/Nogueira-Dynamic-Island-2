package com.seupacote.dynamicisland.characters

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.seupacote.dynamicisland.data.AnimKind
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interação dos personagens com a notificação mostrada na ilha.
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
    /** 0..1: quanto do conteúdo está visível, abrindo do centro (pergaminho). */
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
        Signature.SMOKE -> {
            val t = seg(p, 0.36f, 0.56f)
            if (t <= 0f || t >= 1f) NoFx
            else NotifFx(iconDx = sin(t * PI_F * 6f) * (1f - t) * 4f * dp, iconRot = sin(t * PI_F * 5f) * (1f - t) * 15f)
        }
        Signature.FLY -> {
            val bob = if (p in 0.42f..0.72f) sin(seg(p, 0.42f, 0.72f) * PI_F * 4f) * avatarPx * 0.04f else 0f
            NotifFx(
                contentAlpha = smooth(0.25f, 0.4f, p),
                iconDy = -6f * dp * window(p, 0.38f, 0.44f, 0.7f, 0.78f) + bob
            )
        }
        Signature.SHIELD -> NotifFx(
            contentAlpha = smooth(0.22f, 0.32f, p),
            iconDy = -5f * dp * window(p, 0.3f, 0.36f, 0.78f, 0.86f)
        )
        Signature.SPELL -> NotifFx(
            contentAlpha = smooth(0.3f, 0.45f, p),
            contentScale = 0.3f + 0.7f * easeOutBack(seg(p, 0.3f, 0.5f))
        )
        Signature.SLASH -> {
            val hit = seg(p, 0.64f, 0.78f)
            NotifFx(
                reveal = if (p < 0.2f) 0f else easeOutCubic(seg(p, 0.2f, 0.38f)),
                contentDx = if (hit > 0f && hit < 1f) sin(hit * PI_F * 6f) * (1f - hit) * 3f * dp else 0f
            )
        }
        Signature.SHADOW -> NotifFx(contentAlpha = (1f - smooth(0.3f, 0.42f, p)) + smooth(0.66f, 0.82f, p))
        Signature.POWER -> {
            val bend = when {
                p < 0.42f -> 0f
                p < 0.47f -> easeOutBack(seg(p, 0.42f, 0.47f))
                p < 0.8f -> 1f
                else -> {
                    val t = seg(p, 0.8f, 1f)
                    (1f - easeOutCubic(t)) + sin(t * PI_F * 5f) * (1f - t) * 0.25f
                }
            }
            NotifFx(iconRot = -28f * bend, iconScaleX = 1f - 0.35f * bend, iconScaleY = 1f + 0.15f * bend, iconDx = 4f * dp * bend)
        }
        Signature.CARTWHEEL -> NotifFx(contentDx = sin(p * PI_F * 60f) * 1.5f * dp * window(p, 0.15f, 0.18f, 0.62f, 0.7f))
        Signature.SHADES -> NoFx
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

/** Nuvem de fumaça (px). */
private fun DrawScope.smoke(c: Offset, radius: Float, t: Float, color: Color) {
    if (t <= 0f || t >= 1f) return
    val a = 1f - t
    val r = radius * (0.5f + 0.6f * easeOutCubic(t))
    for (k in 0 until 7) {
        val ang = k * PI_F * 2f / 7f + t * 1.5f
        drawCircle(color, radius = r * 0.55f, center = Offset(c.x + cos(ang) * r * 0.6f, c.y + sin(ang) * r * 0.45f), alpha = 0.8f * a)
    }
    drawCircle(color, radius = r * 0.7f, center = c, alpha = 0.85f * a)
}

/** Explosão de impacto (px). */
private fun DrawScope.impact(c: Offset, s: Float, t: Float, color: Color) {
    if (t <= 0f || t >= 1f) return
    val a = 1f - t
    for (k in 0 until 8) {
        val ang = k * PI_F / 4f + 0.3f
        val r1 = s * (0.2f + 0.3f * t)
        val r2 = s * (0.4f + 0.5f * t)
        drawLine(
            color, Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1), Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2),
            strokeWidth = s * 0.06f * a, cap = StrokeCap.Round, alpha = a
        )
    }
    star4(color, c, s * 0.35f * sin(t * PI_F), 0.35f, a)
}

/** Desenha um personagem numa caixa quadrada de lado [box] centrada em [c]. */
private fun DrawScope.characterAt(def: CharacterDef, face: Face, c: Offset, box: Float, alpha: Float) {
    inset(
        left = c.x - box / 2f, top = c.y - box / 2f,
        right = size.width - (c.x + box / 2f), bottom = size.height - (c.y + box / 2f)
    ) {
        withAlpha(alpha) { drawCharacter(def, face) }
    }
}

private val HoleX = floatArrayOf(0.2f, 0.75f, 0.45f, 0.9f, 0.3f, 0.6f)
private val HoleY = floatArrayOf(0.35f, 0.6f, 0.25f, 0.42f, 0.7f, 0.5f)

private fun DrawScope.drawInteraction(def: CharacterDef, p: Float, g: InteractionGeometry) {
    val s = g.avatarSize
    val ac = g.avatarCenter
    val r = g.content
    when (def.signature) {
        // Ninja: shuriken voando até o ícone, fica cravada e o ícone treme
        Signature.SMOKE -> {
            val hand = Offset(ac.x + s * 0.3f, ac.y - s * 0.05f)
            val t = seg(p, 0.16f, 0.36f)
            if (t > 0f && t < 1f) {
                for (trail in 0 until 3) {
                    val tt = (t - trail * 0.06f).coerceAtLeast(0f)
                    val pos = lerp(hand, g.icon, tt) - Offset(0f, sin(tt * PI_F) * s * 0.3f)
                    rotate(tt * 900f, pos) { star4(Color(0xFF90A4AE), pos, s * 0.14f, 0.35f, 1f - trail * 0.35f) }
                }
            }
            val stuck = window(p, 0.36f, 0.37f, 0.75f, 0.85f)
            if (stuck > 0f) {
                val pos = g.icon + Offset(-s * 0.18f, -s * 0.18f)
                rotate(20f, pos) { star4(Color(0xFF78909C), pos, s * 0.13f, 0.35f, stuck) }
            }
            impact(g.icon, s, seg(p, 0.36f, 0.48f), White)
        }
        // Herói voador: rastro de velocidade ao decolar e brilho ao pegar a notificação
        Signature.FLY -> {
            val t = seg(p, 0.08f, 0.3f)
            if (t > 0f && t < 1f) {
                for (k in -1..1) {
                    val x = ac.x + k * s * 0.18f
                    drawLine(
                        White, Offset(x, ac.y - t * s * 1.5f), Offset(x, ac.y + s * 0.5f - t * s),
                        strokeWidth = s * 0.04f, cap = StrokeCap.Round, alpha = 0.7f * (1f - t)
                    )
                }
            }
            impact(g.icon, s * 0.8f, seg(p, 0.4f, 0.52f), Color(0xFFFFEB3B))
        }
        // Heroína cósmica: raio de energia e um clone que segura a notificação
        Signature.SHIELD -> {
            val hand = Offset(ac.x + s * 0.25f, ac.y - s * 0.25f)
            val clonePos = g.icon + Offset(0f, s * 0.55f)
            val beam = seg(p, 0.1f, 0.26f)
            if (beam > 0f && beam < 1f) {
                for (k in 0 until 6) {
                    val tt = ((beam * 1.4f) - k * 0.08f).coerceIn(0f, 1f)
                    drawCircle(def.secondary, radius = s * 0.05f, center = lerp(hand, clonePos, tt), alpha = (1f - beam) * 0.9f)
                }
            }
            val appear = window(p, 0.22f, 0.32f, 0.8f, 0.9f)
            if (appear > 0f) {
                drawCircle(def.secondary, radius = s * 0.6f * appear, center = clonePos, alpha = 0.22f * appear)
                scale(0.4f + 0.6f * appear, clonePos) {
                    characterAt(def, Face(armL = 165f, armR = 165f, look = -0.4f), clonePos, s, 0.8f * appear)
                }
            }
            if (p in 0.8f..0.95f) {
                val tt = seg(p, 0.8f, 0.95f)
                for (k in 0 until 6) {
                    val ang = k * PI_F / 3f
                    star4(def.secondary, clonePos + Offset(cos(ang) * s * 0.5f * tt, sin(ang) * s * 0.5f * tt), s * 0.08f, 0.3f, 1f - tt)
                }
            }
        }
        // Mago: faíscas da varinha e um portal que mostra a notificação
        Signature.SPELL -> {
            val wand = Offset(ac.x + s * 0.35f, ac.y - s * 0.3f)
            val center = r.center
            val trail = seg(p, 0.08f, 0.22f)
            if (trail > 0f && trail < 1f) {
                for (k in 0 until 5) {
                    val tt = (trail - k * 0.07f).coerceIn(0f, 1f)
                    val pos = lerp(wand, center, tt) - Offset(0f, sin(tt * PI_F) * s * 0.4f)
                    star4(if (k % 2 == 0) def.secondary else White, pos, s * 0.08f, 0.3f, 1f - k * 0.15f)
                }
            }
            val open = easeOutBack(seg(p, 0.18f, 0.35f)) * (1f - easeIn(seg(p, 0.8f, 0.95f)))
            if (open > 0.01f) {
                val rx = r.width * 0.55f * open
                val ry = r.height * 0.62f * open
                val tl = Offset(center.x - rx, center.y - ry)
                val sz = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
                drawOval(Color(0xFF7C4DFF), topLeft = tl, size = sz, alpha = 0.18f)
                drawOval(Color(0xFF7C4DFF), topLeft = tl, size = sz, alpha = 0.7f, style = Stroke(width = s * 0.12f))
                drawOval(def.secondary, topLeft = tl, size = sz, style = Stroke(width = s * 0.04f))
                for (k in 0 until 6) {
                    val ang = p * 900f + k * 60f
                    drawArc(
                        White, startAngle = ang, sweepAngle = 28f, useCenter = false,
                        topLeft = Offset(center.x - rx * 0.86f, center.y - ry * 0.86f),
                        size = androidx.compose.ui.geometry.Size(rx * 1.72f, ry * 1.72f),
                        alpha = 0.6f * open, style = Stroke(width = s * 0.03f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        // Espadachim: pergaminho voando, abrindo e sendo cortado
        Signature.SLASH -> {
            val paper = Color(0xFFF3E5AB)
            val wood = Color(0xFF6D4C41)
            val fly = seg(p, 0.04f, 0.2f)
            if (fly > 0f && fly < 1f) {
                val pos = lerp(Offset(ac.x + s * 0.3f, ac.y), r.center, fly) - Offset(0f, sin(fly * PI_F) * s * 0.4f)
                rotate(fly * 720f, pos) {
                    drawRoundRect(paper, topLeft = pos - Offset(s * 0.08f, s * 0.22f), size = androidx.compose.ui.geometry.Size(s * 0.16f, s * 0.44f))
                    drawRoundRect(wood, topLeft = pos - Offset(s * 0.1f, s * 0.26f), size = androidx.compose.ui.geometry.Size(s * 0.2f, s * 0.06f))
                    drawRoundRect(wood, topLeft = pos + Offset(-s * 0.1f, s * 0.2f), size = androidx.compose.ui.geometry.Size(s * 0.2f, s * 0.06f))
                }
            }
            if (p >= 0.2f && p < 0.86f) {
                val unroll = easeOutCubic(seg(p, 0.2f, 0.38f))
                val fall = easeIn(seg(p, 0.66f, 0.84f))
                val half = r.width / 2f * unroll + s * 0.05f
                val top = r.top + r.height * 0.06f
                val bottom = r.bottom - r.height * 0.06f
                val alpha = 1f - fall
                for (side in listOf(-1f, 1f)) {
                    val x = r.center.x + side * half + side * fall * s * 0.4f
                    val dy = fall * r.height * 1.2f
                    // borda do papel
                    drawLine(
                        paper, Offset(r.center.x + side * fall * s * 0.3f, top + dy), Offset(x, top + dy),
                        strokeWidth = s * 0.05f, alpha = alpha
                    )
                    drawLine(
                        paper, Offset(r.center.x + side * fall * s * 0.3f, bottom + dy), Offset(x, bottom + dy),
                        strokeWidth = s * 0.05f, alpha = alpha
                    )
                    // rolo de madeira
                    drawRoundRect(
                        wood, topLeft = Offset(x - s * 0.05f, top - s * 0.06f + dy),
                        size = androidx.compose.ui.geometry.Size(s * 0.1f, bottom - top + s * 0.12f), alpha = alpha
                    )
                    drawCircle(Color(0xFFFFC107), radius = s * 0.05f, center = Offset(x, top - s * 0.06f + dy), alpha = alpha)
                    drawCircle(Color(0xFFFFC107), radius = s * 0.05f, center = Offset(x, bottom + s * 0.06f + dy), alpha = alpha)
                }
            }
            val cut = seg(p, 0.62f, 0.74f)
            if (cut > 0f && cut < 1f) {
                val a = Offset(r.left - s * 0.1f, r.bottom + s * 0.1f)
                val b = Offset(r.right + s * 0.1f, r.top - s * 0.1f)
                val head = lerp(a, b, easeOutCubic(cut * 1.6f).coerceAtMost(1f))
                drawLine(White, a, head, strokeWidth = s * 0.12f * (1f - cut), cap = StrokeCap.Round, alpha = 1f - cut)
                drawLine(def.secondary, a, head, strokeWidth = s * 0.04f * (1f - cut), cap = StrokeCap.Round)
            }
        }
        // Caçador das sombras: bomba de fumaça que some com a notificação
        Signature.SHADOW -> {
            val fly = seg(p, 0.08f, 0.25f)
            if (fly > 0f && fly < 1f) {
                val pos = lerp(Offset(ac.x + s * 0.3f, ac.y - s * 0.1f), r.center, fly) - Offset(0f, sin(fly * PI_F) * s * 0.8f)
                drawCircle(Color(0xFF263238), radius = s * 0.12f, center = pos)
                drawCircle(Color(0xFFFFC107), radius = s * 0.04f * (1f + 0.5f * sin(p * PI_F * 40f)), center = pos + Offset(s * 0.1f, -s * 0.12f))
            }
            val cloud = Color(0xFF8E8AA8)
            smoke(r.center, r.height * 1.1f, seg(p, 0.25f, 0.55f), cloud)
            smoke(ac, s * 0.9f, seg(p, 0.28f, 0.52f), cloud)
            val wisp = Color(0xFF2A1B4A)
            smoke(r.center, r.height * 0.7f, seg(p, 0.62f, 0.78f), wisp)
            smoke(ac, s * 0.6f, seg(p, 0.62f, 0.76f), wisp)
        }
        // Lutador: soco com explosão no ícone
        Signature.POWER -> {
            impact(g.icon, s * 1.1f, seg(p, 0.42f, 0.55f), Color(0xFFFFEB3B))
            impact(g.icon, s * 0.7f, seg(p, 0.44f, 0.56f), White)
        }
        // Mercenário: vários tiros com marcas de bala na notificação
        Signature.CARTWHEEL -> {
            val tips = listOf(Offset(ac.x + s * 0.45f, ac.y + s * 0.06f), Offset(ac.x + s * 0.32f, ac.y + s * 0.12f))
            for (k in 0 until 6) {
                val tk = 0.14f + k * 0.085f
                val tip = tips[k % 2]
                val hit = Offset(r.left + r.width * HoleX[k], r.top + r.height * HoleY[k])
                if (p in tk..(tk + 0.025f)) star4(Color(0xFFFFEB3B), tip, s * 0.16f, 0.35f)
                if (p in tk..(tk + 0.035f)) {
                    drawLine(Color(0xFFFFF59D), tip, hit, strokeWidth = s * 0.03f, cap = StrokeCap.Round, alpha = 0.8f)
                }
                val hole = window(p, tk + 0.03f, tk + 0.035f, 0.82f, 0.92f)
                if (hole > 0f) {
                    drawCircle(Color(0xFFBDBDBD), radius = s * 0.085f, center = hit, alpha = 0.7f * hole)
                    drawCircle(Color(0xFF111111), radius = s * 0.06f, center = hit, alpha = hole)
                    for (c in 0 until 3) {
                        val ang = c * 2.1f + k
                        drawLine(
                            Color(0xFFBDBDBD), hit + Offset(cos(ang) * s * 0.08f, sin(ang) * s * 0.08f),
                            hit + Offset(cos(ang) * s * 0.16f, sin(ang) * s * 0.16f),
                            strokeWidth = s * 0.015f, alpha = 0.7f * hole
                        )
                    }
                }
            }
            val puff = seg(p, 0.7f, 0.86f)
            if (puff > 0f && puff < 1f) {
                for (tip in tips) {
                    drawCircle(Color(0xFFE0E0E0), radius = s * (0.05f + 0.08f * puff), center = tip - Offset(0f, puff * s * 0.4f), alpha = 0.6f * (1f - puff))
                }
            }
        }
        // Vigilante: só observa (os "..." ficam no próprio personagem)
        Signature.SHADES -> Unit
    }
}
