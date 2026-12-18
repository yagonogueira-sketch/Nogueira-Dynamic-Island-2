package com.seupacote.dynamicisland.ui.island

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

/*
 * Efeitos de fundo e de borda da ilha:
 *  - notas musicais passando (música tocando)
 *  - "chuva" de letras estilo Matrix (download)
 *  - borda que vai se preenchendo (foco contando o tempo / porcentagem do download)
 */

/** Notas musicais atravessando o fundo da ilha. */
@Composable
fun MusicNotesBackground(color: Color, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "notes")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        val count = 7
        for (i in 0 until count) {
            val p = (phase + i / count.toFloat()) % 1f
            val x = size.width * (1.1f - p * 1.25f)
            val baseY = size.height * (0.2f + 0.6f * ((i * 37) % 10) / 10f)
            val y = baseY + sin((p * 6f + i) * 3.14f) * size.height * 0.08f
            val s = size.height * (if (i % 3 == 0) 0.2f else 0.14f)
            val alpha = 0.22f * sin(p * 3.1416f).coerceAtLeast(0f)
            drawNote(Offset(x, y), s, color, alpha, double = i % 2 == 0)
        }
    }
}

/** Uma nota musical (♪ ou ♫) desenhada com formas. */
private fun DrawScope.drawNote(c: Offset, s: Float, color: Color, alpha: Float, double: Boolean) {
    val headW = s * 0.55f
    val headH = s * 0.4f
    drawOval(color, topLeft = Offset(c.x - headW / 2, c.y - headH / 2), size = androidx.compose.ui.geometry.Size(headW, headH), alpha = alpha)
    val stemX = c.x + headW * 0.42f
    drawLine(color, Offset(stemX, c.y), Offset(stemX, c.y - s * 1.3f), strokeWidth = s * 0.1f, alpha = alpha)
    if (double) {
        val c2 = Offset(c.x + s * 0.8f, c.y + s * 0.1f)
        drawOval(color, topLeft = Offset(c2.x - headW / 2, c2.y - headH / 2), size = androidx.compose.ui.geometry.Size(headW, headH), alpha = alpha)
        val stem2 = c2.x + headW * 0.42f
        drawLine(color, Offset(stem2, c2.y), Offset(stem2, c2.y - s * 1.3f), strokeWidth = s * 0.1f, alpha = alpha)
        drawLine(color, Offset(stemX, c.y - s * 1.3f), Offset(stem2, c2.y - s * 1.3f), strokeWidth = s * 0.22f, alpha = alpha)
    } else {
        drawLine(color, Offset(stemX, c.y - s * 1.3f), Offset(stemX + s * 0.4f, c.y - s * 0.9f), strokeWidth = s * 0.12f, cap = StrokeCap.Round, alpha = alpha)
    }
}

private const val MATRIX_GLYPHS = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄ0123456789ABCDEFZ"

/** Letras caindo como no filme Matrix. */
@Composable
fun MatrixBackground(color: Color, columnWidth: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = remember { TextStyle(fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
    val glyphs = remember(measurer) { MATRIX_GLYPHS.map { measurer.measure(it.toString(), style) } }
    val t = rememberInfiniteTransition(label = "matrix")
    val time by t.animateFloat(0f, 1000f, infiniteRepeatable(tween(400_000, easing = LinearEasing)), label = "time")

    Canvas(modifier) {
        val colW = columnWidth.toPx()
        val rowH = glyphs.first().size.height.toFloat().coerceAtLeast(1f)
        val cols = (size.width / colW).toInt() + 1
        val rows = (size.height / rowH).toInt() + 6
        val frame = (time * 8f).toInt()
        for (c in 0 until cols) {
            val speed = 0.6f + ((c * 53) % 7) / 7f
            val head = ((time * 9f * speed + c * 3.7f) % rows)
            for (k in 0 until 6) {
                val row = head - k
                if (row < 0) continue
                val y = row * rowH - rowH * 2
                if (y > size.height) continue
                val g = glyphs[(c * 7 + row.toInt() * 3 + frame) % glyphs.size]
                val alpha = if (k == 0) 0.75f else 0.45f * (1f - k / 6f)
                drawText(g, color = if (k == 0) Color.White else color, topLeft = Offset(c * colW, y), alpha = alpha)
            }
        }
    }
}

/**
 * Borda da ilha que se preenche de 0 a [fraction] (começando no topo, sentido horário).
 * [corner] é o raio dos cantos atual da ilha.
 */
@Composable
fun ProgressBorder(fraction: Float, corner: Dp, color: Color, width: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = width.toPx()
        val inset = stroke / 2f
        val r = corner.toPx().coerceAtMost(size.minDimension / 2f) - inset
        val w = size.width
        val h = size.height
        val path = Path().apply {
            // começa no meio do topo e vai no sentido horário
            moveTo(w / 2f, inset)
            lineTo(w - inset - r, inset)
            arcTo(Rect(w - inset - 2 * r, inset, w - inset, inset + 2 * r), -90f, 90f, false)
            lineTo(w - inset, h - inset - r)
            arcTo(Rect(w - inset - 2 * r, h - inset - 2 * r, w - inset, h - inset), 0f, 90f, false)
            lineTo(inset + r, h - inset)
            arcTo(Rect(inset, h - inset - 2 * r, inset + 2 * r, h - inset), 90f, 90f, false)
            lineTo(inset, inset + r)
            arcTo(Rect(inset, inset, inset + 2 * r, inset + 2 * r), 180f, 90f, false)
            lineTo(w / 2f, inset)
        }
        drawPath(path, color, alpha = 0.18f, style = Stroke(stroke))
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            val pm = PathMeasure()
            pm.setPath(path, false)
            val seg = Path()
            pm.getSegment(0f, pm.length * f, seg, true)
            drawPath(seg, color, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
