package com.seupacote.dynamicisland.ui.island

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seupacote.dynamicisland.data.Sky
import com.seupacote.dynamicisland.data.WeatherState
import com.seupacote.dynamicisland.eyes.napPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.tan

// ------------------------------------------------------------------
// Balão de sonho: com sono, a ilha cochila e sonha com letras caindo (estilo Matrix)
// ------------------------------------------------------------------

private const val DREAM_GLYPHS = "ｱｲｳｴｵｶｷｸｹｺ0123456789Z"

/**
 * Desenhado no espaço à direita dos olhos. Segue o mesmo ciclo do cochilo dos olhos (12 s):
 * "zzz" enquanto vai pegando no sono, depois um balão de pensamento com letras caindo.
 * [time] só serve para redesenhar (o ciclo vem do relógio do sistema).
 */
@Composable
fun DreamBubble(color: Color, time: () -> Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = remember { TextStyle(fontSize = 6.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
    val glyphs = remember(measurer) { DREAM_GLYPHS.map { measurer.measure(it.toString(), style) } }
    Canvas(modifier) {
        time() // redesenha a cada quadro do relógio leve
        val ph = napPhase()
        val w = size.width
        val h = size.height
        when {
            // Sonhando (2–9 s)
            ph in 2f..9f -> {
                val grow = ((ph - 2f) / 0.8f).coerceIn(0f, 1f)
                val fade = ((9f - ph) / 0.5f).coerceIn(0f, 1f)
                val a = grow * fade
                // bolinhas subindo dos olhos até o balão
                drawCircle(color, radius = h * 0.06f, center = Offset(w * 0.08f, h * 0.82f), alpha = a)
                drawCircle(color, radius = h * 0.09f, center = Offset(w * 0.2f, h * 0.66f), alpha = a)
                // nuvem do balão
                val cloud = Path().apply {
                    val cx = w * 0.62f
                    val cy = h * 0.42f
                    val rx = w * 0.36f * (0.6f + 0.4f * grow)
                    val ry = h * 0.34f * (0.6f + 0.4f * grow)
                    addOval(androidx.compose.ui.geometry.Rect(cx - rx, cy - ry, cx + rx, cy + ry))
                    addOval(androidx.compose.ui.geometry.Rect(cx - rx * 1.05f, cy - ry * 0.4f, cx - rx * 0.2f, cy + ry * 0.9f))
                    addOval(androidx.compose.ui.geometry.Rect(cx + rx * 0.2f, cy - ry * 0.4f, cx + rx * 1.05f, cy + ry * 0.9f))
                    addOval(androidx.compose.ui.geometry.Rect(cx - rx * 0.6f, cy - ry * 1.15f, cx + rx * 0.4f, cy))
                }
                drawPath(cloud, Color(0xFF0B1A10), alpha = 0.9f * a)
                // letras caindo dentro do balão
                clipPath(cloud) {
                    val colW = w * 0.11f
                    val rowH = glyphs.first().size.height.toFloat().coerceAtLeast(1f)
                    val rows = (h / rowH).toInt() + 4
                    for (c in 0 until 9) {
                        val head = ((ph * 7f * (0.7f + (c % 3) * 0.2f) + c * 2.3f) % rows)
                        for (k in 0 until 4) {
                            val row = head - k
                            if (row < 0) continue
                            val g = glyphs[(c * 5 + row.toInt() * 3) % glyphs.size]
                            drawText(
                                g, color = if (k == 0) Color.White else Color(0xFF00FF66),
                                topLeft = Offset(w * 0.24f + c * colW, row * rowH - rowH),
                                alpha = a * (if (k == 0) 0.9f else 0.7f * (1f - k / 4f))
                            )
                        }
                    }
                }
                drawPath(cloud, color, alpha = 0.7f * a, style = Stroke(width = h * 0.04f))
            }
            // Pegando no sono / acabou de acordar: "zzz" subindo
            else -> {
                val p0 = (ph / 3f) % 1f
                for (i in 0 until 3) {
                    val p = (p0 + i / 3f) % 1f
                    val s = h * (0.14f + 0.12f * p)
                    val x = w * (0.15f + 0.5f * p) + sin((ph + i) * 2f) * h * 0.04f
                    val y = h * (0.75f - 0.7f * p)
                    val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                    val stroke = s * 0.22f
                    drawLine(color, Offset(x, y), Offset(x + s, y), strokeWidth = stroke, cap = StrokeCap.Round, alpha = alpha)
                    drawLine(color, Offset(x + s, y), Offset(x, y + s), strokeWidth = stroke, cap = StrokeCap.Round, alpha = alpha)
                    drawLine(color, Offset(x, y + s), Offset(x + s, y + s), strokeWidth = stroke, cap = StrokeCap.Round, alpha = alpha)
                }
            }
        }
    }
}

// ------------------------------------------------------------------
// Vômito de código: muito enjoado, a ilha "vomita" símbolos de programação
// ------------------------------------------------------------------

private val CODE_TOKENS = listOf("{", "}", ";", "</>", "()", "if", "0", "1", "=>", "#", "[]", "fun", "&&", "//", "null", "<?>")

@Composable
fun CodeVomit(time: () -> Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val styles = remember(measurer) {
        val st = TextStyle(fontSize = 8.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        CODE_TOKENS.map { measurer.measure(it, st) }
    }
    val colors = remember { listOf(Color(0xFF9CCC65), Color(0xFFC6FF00), Color(0xFF00E676), Color(0xFFFFEE58)) }
    Canvas(modifier) {
        val t = time()
        val w = size.width
        val h = size.height
        val period = 1.3f
        // jato saindo da esquerda (perto da "boca") em arco e caindo
        for (i in 0 until 18) {
            val age = ((t - i * (period / 18f)) % period + period) % period
            val vx = w * (0.75f + 0.25f * ((i * 37) % 10) / 10f)
            val vy = h * (1.1f + 0.5f * ((i * 53) % 10) / 10f)
            val x = vx * age
            val y = h * 0.55f - vy * age + h * 2.6f * age * age
            if (x > w || y > h + 8f) continue
            val g = styles[i % styles.size]
            drawText(
                g, color = colors[i % colors.size],
                topLeft = Offset(x, y - g.size.height / 2f),
                alpha = (1f - age / period).coerceIn(0.3f, 1f)
            )
        }
        // "respingo" na base
        drawRect(Color(0xFF9CCC65).copy(alpha = 0.25f), topLeft = Offset(w * 0.35f, h * 0.88f), size = Size(w * 0.6f, h * 0.12f))
    }
}

// ------------------------------------------------------------------
// Alerta vermelho: brilho vermelho pulsando dentro da ilha
// ------------------------------------------------------------------

@Composable
fun RedAlertGlow(
    corner: androidx.compose.ui.unit.Dp,
    time: () -> Float,
    modifier: Modifier = Modifier,
    red: Color = Color(0xFFFF1744),
    speed: Float = 5f,
) {
    Canvas(modifier) {
        val pulse = (sin(time() * speed) + 1f) / 2f
        drawRect(
            androidx.compose.ui.graphics.Brush.radialGradient(
                listOf(red.copy(alpha = 0.1f + 0.2f * pulse), Color.Transparent),
                center = Offset(size.width / 2f, size.height / 2f), radius = size.maxDimension * 0.7f
            )
        )
        val stroke = 2.5.dp.toPx()
        val r = corner.toPx().coerceAtMost(size.minDimension / 2f)
        drawRoundRect(
            red, topLeft = Offset(stroke / 2f, stroke / 2f), size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r), alpha = 0.45f + 0.55f * pulse,
            style = Stroke(width = stroke)
        )
    }
}

// ------------------------------------------------------------------
// Ícones do tempo (desenhados): sol, sol com nuvem, nuvem com raio; lua, lua com nuvem, lua com nuvem e raio
// ------------------------------------------------------------------

@Composable
fun WeatherIcon(sky: Sky, isDay: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawWeather(sky, isDay) }
}

private fun DrawScope.drawWeather(sky: Sky, isDay: Boolean) {
    val s = size.minDimension
    val sunC = Offset(s * 0.42f, s * 0.4f)
    // astro: sol ou lua
    if (isDay) {
        val r = s * if (sky == Sky.CLEAR) 0.22f else 0.17f
        val c = if (sky == Sky.CLEAR) Offset(s / 2f, s / 2f) else sunC
        for (i in 0 until 8) {
            val a = i * (PI.toFloat() / 4f)
            drawLine(
                Color(0xFFFFC107), c + Offset(cos(a) * r * 1.35f, sin(a) * r * 1.35f), c + Offset(cos(a) * r * 1.8f, sin(a) * r * 1.8f),
                strokeWidth = s * 0.06f, cap = StrokeCap.Round
            )
        }
        drawCircle(Color(0xFFFFC107), radius = r, center = c)
    } else {
        val r = s * if (sky == Sky.CLEAR) 0.26f else 0.2f
        val c = if (sky == Sky.CLEAR) Offset(s / 2f, s / 2f) else sunC
        val moon = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r))
        }
        val bite = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(c.x - r * 0.35f, c.y - r * 1.2f, c.x + r * 1.65f, c.y + r * 0.8f))
        }
        val crescent = Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
        drawPath(crescent, Color(0xFFFFF59D))
    }
    if (sky == Sky.CLEAR) return
    // nuvem
    val cloudColor = if (sky == Sky.RAIN) Color(0xFF90A4AE) else Color(0xFFECEFF1)
    val base = s * 0.72f
    drawCircle(cloudColor, radius = s * 0.17f, center = Offset(s * 0.42f, base - s * 0.08f))
    drawCircle(cloudColor, radius = s * 0.21f, center = Offset(s * 0.6f, base - s * 0.14f))
    drawRoundRect(
        cloudColor, topLeft = Offset(s * 0.22f, base - s * 0.1f), size = Size(s * 0.62f, s * 0.2f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.1f)
    )
    if (sky == Sky.RAIN) {
        // raio
        val bolt = Path().apply {
            moveTo(s * 0.55f, base + s * 0.02f)
            lineTo(s * 0.43f, base + s * 0.17f)
            lineTo(s * 0.52f, base + s * 0.17f)
            lineTo(s * 0.45f, s * 0.99f)
            lineTo(s * 0.64f, base + s * 0.1f)
            lineTo(s * 0.55f, base + s * 0.1f)
            lineTo(s * 0.62f, base + s * 0.02f)
            close()
        }
        drawPath(bolt, Color(0xFFFFEB3B))
    }
}

// ------------------------------------------------------------------
// Mini mapa (OpenStreetMap) da posição atual durante a navegação
// ------------------------------------------------------------------

private object TileCache {
    val cache = LruCache<String, ImageBitmap>(30)

    suspend fun load(z: Int, x: Int, y: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "$z/$x/$y"
        cache.get(key)?.let { return@withContext it }
        runCatching {
            val conn = URL("https://tile.openstreetmap.org/$key.png").openConnection() as HttpURLConnection
            conn.connectTimeout = 6_000
            conn.readTimeout = 6_000
            conn.setRequestProperty("User-Agent", "IlhaDinamica/2.5 (Android; github.com/yagonogueira-sketch/Nogueira-Dynamic-Island-2)")
            val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
            conn.disconnect()
            bmp?.also { cache.put(key, it) }
        }.getOrNull()
    }
}

/** Mapa pequeno centrado na sua posição (atualiza a cada poucos segundos enquanto está aberto). */
@Composable
fun MiniMap(accent: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var pos by remember { mutableStateOf(WeatherState.lastLocation(context)?.let { it.latitude to it.longitude }) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(4_000L)
            WeatherState.lastLocation(context)?.let { pos = it.latitude to it.longitude }
        }
    }
    val tiles = remember { mutableStateMapOf<String, ImageBitmap>() }
    val zoom = 16
    val p = pos
    // Tiles necessários ao redor da posição (3 x 2)
    val needed = remember(p) {
        if (p == null) emptyList() else {
            val (tx, ty) = tileXY(p.first, p.second, zoom)
            val cx = floor(tx).toInt()
            val cy = floor(ty).toInt()
            buildList { for (dx in -1..1) for (dy in -1..1) add(Triple(zoom, cx + dx, cy + dy)) }
        }
    }
    LaunchedEffect(needed) {
        needed.forEach { (z, x, y) ->
            val key = "$z/$x/$y"
            if (tiles[key] == null) launch { TileCache.load(z, x, y)?.let { tiles[key] = it } }
        }
    }
    Canvas(modifier) {
        drawRect(Color(0xFF1E2228))
        if (p == null) return@Canvas
        val (tx, ty) = tileXY(p.first, p.second, zoom)
        val tile = 110.dp.toPx()
        val ox = size.width / 2f - (tx - floor(tx)).toFloat() * tile
        val oy = size.height / 2f - (ty - floor(ty)).toFloat() * tile
        val cx = floor(tx).toInt()
        val cy = floor(ty).toInt()
        for (dx in -1..1) for (dy in -1..1) {
            val img = tiles["$zoom/${cx + dx}/${cy + dy}"] ?: continue
            val left = (ox + dx * tile).toInt()
            val top = (oy + dy * tile).toInt()
            drawImage(img, dstOffset = IntOffset(left, top), dstSize = IntSize(tile.toInt() + 1, tile.toInt() + 1))
        }
        // você está aqui
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(accent.copy(alpha = 0.25f), radius = 18.dp.toPx(), center = c)
        drawCircle(Color.White, radius = 8.dp.toPx(), center = c)
        drawCircle(Color(0xFF1E88E5), radius = 6.dp.toPx(), center = c)
    }
}

/** Posição em "tiles" do mapa (fração) para latitude/longitude e zoom. */
private fun tileXY(lat: Double, lon: Double, z: Int): Pair<Double, Double> {
    val n = (1 shl z).toDouble()
    val x = (lon + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat)
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}
