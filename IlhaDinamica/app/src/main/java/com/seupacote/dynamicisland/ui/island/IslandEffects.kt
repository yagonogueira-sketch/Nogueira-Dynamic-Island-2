package com.seupacote.dynamicisland.ui.island

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

/*
 * Efeitos de fundo e de borda da ilha. Todos recebem o mesmo relógio leve ([time], em segundos),
 * que só anda quando algum efeito está visível e no máximo a 30 quadros por segundo.
 *  - notas musicais (música tocando)
 *  - letras caindo estilo Matrix (download)
 *  - raios caindo (carregando)
 *  - confete (Carnaval) e fantasmas (Halloween)
 *  - borda que se preenche (foco / download)
 *  - imagem de fundo escolhida pelo usuário
 */

/** Notas musicais atravessando o fundo da ilha. */
@Composable
fun MusicNotesBackground(color: Color, time: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val phase = (time() / 5.2f) % 1f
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
    drawOval(color, topLeft = Offset(c.x - headW / 2, c.y - headH / 2), size = Size(headW, headH), alpha = alpha)
    val stemX = c.x + headW * 0.42f
    drawLine(color, Offset(stemX, c.y), Offset(stemX, c.y - s * 1.3f), strokeWidth = s * 0.1f, alpha = alpha)
    if (double) {
        val c2 = Offset(c.x + s * 0.8f, c.y + s * 0.1f)
        drawOval(color, topLeft = Offset(c2.x - headW / 2, c2.y - headH / 2), size = Size(headW, headH), alpha = alpha)
        val stem2 = c2.x + headW * 0.42f
        drawLine(color, Offset(stem2, c2.y), Offset(stem2, c2.y - s * 1.3f), strokeWidth = s * 0.1f, alpha = alpha)
        drawLine(color, Offset(stemX, c.y - s * 1.3f), Offset(stem2, c2.y - s * 1.3f), strokeWidth = s * 0.22f, alpha = alpha)
    } else {
        drawLine(color, Offset(stemX, c.y - s * 1.3f), Offset(stemX + s * 0.4f, c.y - s * 0.9f), strokeWidth = s * 0.12f, cap = StrokeCap.Round, alpha = alpha)
    }
}

private const val MATRIX_GLYPHS = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄ0123456789ABCDEFZ"

/** Letras caindo como no filme Matrix. Os caracteres são medidos uma vez só. */
@Composable
fun MatrixBackground(color: Color, columnWidth: Dp, time: () -> Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = remember { TextStyle(fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
    val glyphs = remember(measurer) { MATRIX_GLYPHS.map { measurer.measure(it.toString(), style) } }

    Canvas(modifier) {
        val t = time()
        val colW = columnWidth.toPx()
        val rowH = glyphs.first().size.height.toFloat().coerceAtLeast(1f)
        val cols = (size.width / colW).toInt() + 1
        val rows = (size.height / rowH).toInt() + 6
        val frame = (t * 8f).toInt()
        for (c in 0 until cols) {
            val speed = 0.6f + ((c * 53) % 7) / 7f
            val head = ((t * 9f * speed + c * 3.7f) % rows)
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

/** Raios caindo no fundo enquanto o celular carrega. */
@Composable
fun LightningBackground(time: () -> Float, modifier: Modifier = Modifier) {
    val bolt = remember {
        // raio em coordenadas 0..1 (largura x altura)
        Path().apply {
            moveTo(0.55f, 0f); lineTo(0.1f, 0.55f); lineTo(0.45f, 0.55f)
            lineTo(0.3f, 1f); lineTo(0.9f, 0.4f); lineTo(0.55f, 0.4f); lineTo(0.75f, 0f); close()
        }
    }
    Canvas(modifier) {
        val t = time()
        val bw = size.height * 0.32f
        val bh = size.height * 0.62f
        val count = 5
        for (i in 0 until count) {
            val period = 1.6f + (i % 3) * 0.35f
            val p = ((t + i * 0.53f) % period) / period
            val x = size.width * (((i * 0.23f) + 0.08f) % 1f)
            val y = -bh + p * (size.height + bh * 1.2f)
            val alpha = 0.5f * sin(p * 3.1416f).coerceAtLeast(0f)
            withTransform({
                translate(x, y)
                scale(bw, bh, Offset.Zero)
            }) {
                drawPath(bolt, Color(0xFFFFE082), alpha = alpha)
            }
        }
        // clarão de vez em quando
        val flash = ((t % 4.3f) / 4.3f)
        if (flash < 0.04f) drawRect(Color(0xFFFFF59D), alpha = 0.12f * (1f - flash / 0.04f))
    }
}

/** Confete caindo (Carnaval). */
@Composable
fun ConfettiBackground(time: () -> Float, modifier: Modifier = Modifier) {
    val colors = remember { listOf(Color(0xFFFF4081), Color(0xFFFFD740), Color(0xFF00E5FF), Color(0xFF76FF03), Color(0xFFB388FF)) }
    Canvas(modifier) {
        val t = time()
        val s = size.height * 0.09f
        for (i in 0 until 14) {
            val period = 3f + (i % 4) * 0.6f
            val p = ((t + i * 0.37f) % period) / period
            val x = size.width * ((i * 0.137f + 0.04f) % 1f) + sin((t + i) * 2f) * s
            val y = -s + p * (size.height + s * 2f)
            rotate((t * 120f + i * 40f) % 360f, Offset(x, y)) {
                drawRect(colors[i % colors.size], topLeft = Offset(x - s / 2, y - s / 4), size = Size(s, s / 2), alpha = 0.55f)
            }
        }
    }
}

/**
 * Fantasma do Halloween: passa a cada 9 s, da direita para a esquerda, em 4,5 s.
 * Devolve a posição do centro (fração da largura) ou null quando não há fantasma na tela.
 * A ilha usa o mesmo cálculo para fechar os olhos quando ele passa na frente.
 */
fun ghostX(t: Float): Float? {
    val p = (t % 9f) / 4.5f
    return if (p > 1f) null else 1.15f - p * 1.3f
}

@Composable
fun GhostsBackground(time: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val t = time()
        val gx = ghostX(t) ?: return@Canvas
        val gs = size.height * 0.62f
        val cx = gx * size.width
        val cy = size.height * 0.5f + sin(t * 4f) * size.height * 0.08f
        drawGhost(Offset(cx, cy), gs, t)
        // um fantasminha menor atrás
        val gx2 = ghostX(t - 0.9f)
        if (gx2 != null) drawGhost(Offset(gx2 * size.width, size.height * 0.35f + sin(t * 5f) * size.height * 0.06f), gs * 0.6f, t + 1f, alpha = 0.6f)
    }
}

private fun DrawScope.drawGhost(c: Offset, s: Float, t: Float, alpha: Float = 0.9f) {
    val w = s * 0.75f
    val body = Path().apply {
        moveTo(c.x - w / 2, c.y + s * 0.45f)
        lineTo(c.x - w / 2, c.y - s * 0.1f)
        arcTo(Rect(c.x - w / 2, c.y - s * 0.5f, c.x + w / 2, c.y + s * 0.3f), 180f, 180f, false)
        lineTo(c.x + w / 2, c.y + s * 0.45f)
        // barra ondulada
        val waves = 3
        for (i in 0 until waves) {
            val x0 = c.x + w / 2 - (w / waves) * i
            val wob = sin(t * 8f + i) * s * 0.04f
            quadraticTo(x0 - w / waves / 2, c.y + s * 0.3f + wob, x0 - w / waves, c.y + s * 0.45f)
        }
        close()
    }
    drawPath(body, Color(0xFFF5F5F5), alpha = alpha)
    drawOval(Color(0xFF212121), topLeft = Offset(c.x - w * 0.28f, c.y - s * 0.15f), size = Size(w * 0.16f, s * 0.2f), alpha = alpha)
    drawOval(Color(0xFF212121), topLeft = Offset(c.x + w * 0.1f, c.y - s * 0.15f), size = Size(w * 0.16f, s * 0.2f), alpha = alpha)
    drawOval(Color(0xFF212121), topLeft = Offset(c.x - w * 0.08f, c.y + s * 0.08f), size = Size(w * 0.16f, s * 0.14f), alpha = alpha)
}

/** Imagem de fundo escolhida pelo usuário (carregada reduzida, fora da thread principal). */
@Composable
fun IslandBackgroundImage(path: String, alpha: Float, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 700) sample *= 2
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    val b = bitmap ?: return
    Image(b, contentDescription = null, contentScale = ContentScale.Crop, alpha = alpha, modifier = modifier)
}

/**
 * Borda da ilha que se preenche de 0 a [fraction] (começando no topo, sentido horário).
 * [corner] é o raio dos cantos atual da ilha.
 */
@Composable
fun ProgressBorder(fraction: Float, corner: Dp, color: Color, width: Dp, modifier: Modifier = Modifier) {
    val pm = remember { PathMeasure() }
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
            pm.setPath(path, false)
            val seg = Path()
            pm.getSegment(0f, pm.length * f, seg, true)
            drawPath(seg, color, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
