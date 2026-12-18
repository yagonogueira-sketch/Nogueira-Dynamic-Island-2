package com.seupacote.dynamicisland.ui.island

import android.app.KeyguardManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import com.seupacote.dynamicisland.data.IslandBackground
import com.seupacote.dynamicisland.data.IslandHost
import kotlin.math.roundToInt
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.AppState
import com.seupacote.dynamicisland.data.AvatarEvent
import com.seupacote.dynamicisland.data.CalEvent
import com.seupacote.dynamicisland.data.AlarmState
import com.seupacote.dynamicisland.data.BatteryState
import com.seupacote.dynamicisland.data.CallState
import com.seupacote.dynamicisland.data.CalendarState
import com.seupacote.dynamicisland.data.DeviceHealth
import com.seupacote.dynamicisland.data.DeviceType
import com.seupacote.dynamicisland.data.HealthAlert
import com.seupacote.dynamicisland.data.HealthIssue
import com.seupacote.dynamicisland.data.FaceScanState
import com.seupacote.dynamicisland.data.NavInfo
import com.seupacote.dynamicisland.data.NavState
import com.seupacote.dynamicisland.data.RingInfo
import com.seupacote.dynamicisland.data.WeatherInfo
import com.seupacote.dynamicisland.data.WeatherState
import com.seupacote.dynamicisland.data.ClockState
import com.seupacote.dynamicisland.data.GreetingState
import com.seupacote.dynamicisland.data.DownloadInfo
import com.seupacote.dynamicisland.data.DownloadState
import com.seupacote.dynamicisland.data.FocusMode
import com.seupacote.dynamicisland.data.FocusState
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandMode
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandPosition
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.MediaInfo
import com.seupacote.dynamicisland.data.MediaState
import com.seupacote.dynamicisland.data.MotionState
import com.seupacote.dynamicisland.data.NotifKind
import com.seupacote.dynamicisland.data.TaskItem
import com.seupacote.dynamicisland.data.Costume
import com.seupacote.dynamicisland.data.Holidays
import com.seupacote.dynamicisland.data.MoodState
import com.seupacote.dynamicisland.eyes.EyeMood
import com.seupacote.dynamicisland.eyes.EyesView
import com.seupacote.dynamicisland.eyes.rememberClock
import com.seupacote.dynamicisland.eyes.rememberEyeAnim
import com.seupacote.dynamicisland.service.IslandNotificationListener
import com.seupacote.dynamicisland.service.NotificationActions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * Margem transparente em volta da ilha (para o brilho dos olhos).
 * O IslandWindowController compensa essa margem na posição da janela.
 */
object IslandLayout {
    const val OVERFLOW_DP = 8
    /** Em cima sobra mais espaço para os chapéus e as orelhas das fantasias. */
    const val OVERFLOW_TOP_DP = 16
    const val OVERFLOW_BOTTOM_DP = 8
}

/** Lembra a última animação tocada, para não repetir quando a ilha reaparece. */
private object IslandAnimMemory {
    var lastTick = 0
}

private val FocusRed = Color(0xFFFF1744)
private val MatrixGreen = Color(0xFF00FF66)

private data class IslandColors(val bg: Color, val accent: Color, val text: Color, val subtle: Color)

/** O que está "ao vivo" na ilha. */
private enum class Live { NONE, CALL, ALERT, DOWNLOAD, NAV, HOUR, WEATHER, FOCUS, VIDEO, MUSIC, CHARGED }

private val ChargedGreen = Color(0xFF00E676)

/** Tudo que muda o "clima" da ilha: humor, fantasia, carregador, ligação, GPS, hora, tempo. */
private data class Ambience(
    val mood: EyeMood,
    val costume: Costume,
    val charging: Boolean,
    /** A ilha inteira treme (ligação ou alarme tocando). */
    val shake: Boolean = false,
    /** Cochilando: balão de sonho ao lado dos olhos. */
    val dream: Boolean = false,
    /** Muito enjoado: vomitando códigos. */
    val vomit: Boolean = false,
    /** Aparelho quente, sem memória, travando ou bateria abaixo de 10%: alerta vermelho. */
    val health: HealthAlert? = null,
    /** Carregando acima de 85%: a ilha fica verde. */
    val chargedGreen: Boolean = false,
    val batteryLevel: Int = -1,
    val call: RingInfo? = null,
    val nav: NavInfo? = null,
    val weather: WeatherInfo? = null,
    val hourText: String? = null,
    val events: List<CalEvent> = emptyList(),
)

/** Escala da ilha: sempre se adapta à tela; celular ou tablet conforme a escolha. */
fun islandScale(settings: IslandSettings, sw: Int): Float {
    val phoneScale = (sw / 393f).coerceIn(0.85f, 1.15f)
    val tabletScale = (sw / 600f * 1.25f).coerceIn(1.15f, 1.5f)
    return when (settings.deviceType) {
        DeviceType.AUTO -> if (sw >= 600) tabletScale else phoneScale
        DeviceType.PHONE -> phoneScale
        DeviceType.TABLET -> tabletScale
    }
}

/** Medidas da ilha já ajustadas ao tamanho da tela. */
private class Dims(s: IslandSettings, val scale: Float, screenWidth: Dp) {
    val pill = s.collapsedSizeDp.dp * scale
    val peekW = (s.peekWidthDp.dp * scale).coerceAtMost(screenWidth - 24.dp)
    val expW = (s.expandedWidthDp.dp * scale).coerceAtMost(screenWidth - 24.dp)
    val eyeW = 56.dp * scale
    val eyeH = 30.dp * scale
    fun sp(v: Float): TextUnit = (v * scale).sp
}

@Composable
fun DynamicIslandUI() {
    val settings by Graph.settings.state.collectAsStateWithLifecycle()
    val rawMode by IslandStateManager.mode.collectAsStateWithLifecycle()
    val current by IslandStateManager.current.collectAsStateWithLifecycle()
    val active by IslandStateManager.active.collectAsStateWithLifecycle()
    val index by IslandStateManager.index.collectAsStateWithLifecycle()
    val locked by IslandStateManager.isScreenLocked.collectAsStateWithLifecycle()
    val reaction by IslandStateManager.reaction.collectAsStateWithLifecycle()
    val tasks by Graph.tasks.tasks.collectAsStateWithLifecycle()
    val media by MediaState.info.collectAsStateWithLifecycle()
    val focus by FocusTimer.state.collectAsStateWithLifecycle()
    val events by CalendarState.upcoming.collectAsStateWithLifecycle()
    val download by DownloadState.info.collectAsStateWithLifecycle()
    val sleepy by MoodState.sleepy.collectAsStateWithLifecycle()
    val stress by MoodState.stress.collectAsStateWithLifecycle()
    val sick by MoodState.sick.collectAsStateWithLifecycle()
    val audio by MoodState.audio.collectAsStateWithLifecycle()
    val charging by MoodState.charging.collectAsStateWithLifecycle()
    val lowBattery by BatteryState.low.collectAsStateWithLifecycle()
    val call by CallState.ringing.collectAsStateWithLifecycle()
    val alarm by AlarmState.ringing.collectAsStateWithLifecycle()
    val nav by NavState.info.collectAsStateWithLifecycle()
    val weather by WeatherState.info.collectAsStateWithLifecycle()
    val weatherFlash by WeatherState.flash.collectAsStateWithLifecycle()
    val faceScan by FaceScanState.scanning.collectAsStateWithLifecycle()
    val vomiting by MoodState.vomiting.collectAsStateWithLifecycle()
    val deviceHealth by DeviceHealth.alert.collectAsStateWithLifecycle()
    val batteryLevel by BatteryState.level.collectAsStateWithLifecycle()
    val batteryCharging by BatteryState.charging.collectAsStateWithLifecycle()
    // Abaixo de 10%: alerta (carregando, volta ao normal quando passa de 10%)
    val batteryAlert = settings.deviceAlerts && batteryLevel in 0..9
    val health = if (batteryAlert) HealthAlert(HealthIssue.BATTERY, "$batteryLevel%") else deviceHealth?.takeIf { settings.deviceAlerts }
    // Carregando acima de 85%: a ilha fica verde
    val chargedGreen = batteryCharging && batteryLevel > 85 && !batteryAlert
    LaunchedEffect(batteryAlert) { if (batteryAlert) IslandStateManager.react(AnimKind.ALERT) }

    // Relógio de minuto em minuto (horário e feriados)
    val minute by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = System.currentTimeMillis()
        }
    }
    val night = remember(minute, settings) { Holidays.isNight(settings) }
    val costume = remember(minute, settings, night) { Holidays.costume(settings, night) }

    // Hora cheia (08h, 09h, 10h...): a hora aparece ao lado dos olhos e eles olham para ela
    var hourText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(minute) {
        val c = Calendar.getInstance()
        if (settings.hourChime && c.get(Calendar.MINUTE) == 0) {
            hourText = "%02dh".format(c.get(Calendar.HOUR_OF_DAY))
            delay(7_000L)
            hourText = null
        }
    }

    // Ligação tocando: há quanto tempo (depois de 12 s sem atender fica bravo)
    val callAge by produceState(0L, call) {
        val c = call ?: return@produceState
        while (true) {
            value = System.currentTimeMillis() - c.since
            delay(1_000L)
        }
    }

    // Sempre se adapta ao aparelho; dá para escolher o tamanho de celular ou de tablet
    val config = LocalConfiguration.current
    val scale = islandScale(settings, config.smallestScreenWidthDp)
    val dims = Dims(settings, scale, config.screenWidthDp.dp)

    // Na tela bloqueada fica só a pílula com os olhos (nada de notificação)
    val mode = if (locked) IslandMode.COLLAPSED else rawMode
    val m = media
    val appNow by AppState.current.collectAsStateWithLifecycle()
    // YouTube etc. só conta como "assistindo" com o app aberto na tela;
    // tocando em segundo plano (música no YouTube) a ilha curte como música
    val videoPlaying = m != null && m.playing && m.isVideo && (appNow == null || appNow == m.packageName)
    // Qualquer música tocando (Spotify, YouTube, WhatsApp, player do celular...): a ilha curte junto
    val musicPlaying = settings.musicEnabled && !videoPlaying && ((m != null && m.playing) || audio)
    val ringing = call?.takeIf { settings.callReactions }
    val live = when {
        ringing != null -> Live.CALL
        locked -> Live.NONE
        health != null -> Live.ALERT
        download != null && settings.downloadProgress -> Live.DOWNLOAD
        nav != null && settings.navigationEnabled -> Live.NAV
        hourText != null -> Live.HOUR
        weatherFlash && weather != null && settings.weatherEnabled -> Live.WEATHER
        focus.running -> Live.FOCUS
        videoPlaying && settings.watchVideos -> Live.VIDEO
        musicPlaying -> Live.MUSIC
        chargedGreen -> Live.CHARGED
        else -> Live.NONE
    }
    // Sono: à noite e com a bateria fraca
    val sleepyNow = maxOf(sleepy, if (lowBattery && settings.lowBatterySleepy) 0.75f else 0f)
    val effSleepy = if (live == Live.MUSIC) sleepyNow * 0.4f else sleepyNow
    val alarmRinging = alarm != null
    val scanning = faceScan && locked
    val ambience = Ambience(
        mood = EyeMood(
            sleepy = if (ringing != null || alarmRinging) 0f else effSleepy,
            stress = stress,
            sick = if (vomiting) 1f else sick,
            vibing = live == Live.MUSIC,
            scared = when {
                alarmRinging -> 1f
                live == Live.ALERT -> 0.5f
                ringing != null -> if (callAge < 12_000L) 1f else 0.3f
                else -> 0f
            },
            fury = if (ringing != null && callAge >= 12_000L) 1f else 0f,
            vibrate = ringing != null || alarmRinging,
            scanning = scanning,
        ),
        costume = costume,
        charging = charging && settings.chargingEffect,
        shake = ringing != null || alarmRinging,
        vomit = vomiting && !locked && ringing == null,
        health = health,
        chargedGreen = chargedGreen,
        batteryLevel = batteryLevel,
        dream = !vomiting && effSleepy > 0.3f && live == Live.NONE && !scanning && ringing == null && !alarmRinging,
        call = ringing,
        nav = nav,
        weather = weather,
        hourText = hourText,
        events = events,
    )

    val visible = settings.enabled && when {
        locked -> settings.lockScreenEyes
        settings.hideWhenIdle -> mode != IslandMode.COLLAPSED || live != Live.NONE || ambience.shake || ambience.vomit
        else -> true
    }

    val view = LocalView.current
    LaunchedEffect(reaction.tick) {
        if (reaction.tick > 0 && settings.haptics && !locked) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    val greeting by GreetingState.text.collectAsStateWithLifecycle()
    val align = when (settings.position) {
        IslandPosition.LEFT -> Alignment.Start
        IslandPosition.RIGHT -> Alignment.End
        IslandPosition.CENTER -> Alignment.CenterHorizontally
    }
    Column(horizontalAlignment = align) {
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn(),
            exit = scaleOut(targetScale = 0.4f) + fadeOut(),
        ) {
            IslandSurface(settings, dims, mode, current, active.size, index, locked, reaction, tasks, media, focus, events, download, live, ambience)
        }
        // "BOM DIA", "BOA TARDE", "BOA NOITE" embaixo da ilha ao abrir o celular
        AnimatedVisibility(
            visible = greeting != null && !locked,
            enter = fadeIn(tween(400)) + scaleIn(tween(400), initialScale = 0.7f),
            exit = fadeOut(tween(500)),
        ) {
            Text(
                greeting.orEmpty(),
                color = Color(settings.accentColor),
                fontSize = dims.sp(15f),
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 6f)),
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                modifier = Modifier
                    .padding(horizontal = IslandLayout.OVERFLOW_DP.dp)
                    .clip(RoundedCornerShape(50))
                    .islandSurface(settings.islandBackground, Color(settings.islandColor).copy(alpha = 0.92f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * Raiz da janela da ilha. Normalmente a janela tem o tamanho da ilha; com o card aberto
 * ela ocupa a tela toda (o card anima sem a janela ser redimensionada a cada quadro)
 * e um toque fora do card fecha.
 */
@Composable
fun IslandRoot() {
    val anchor by IslandHost.anchor.collectAsStateWithLifecycle()
    var origin by remember { mutableStateOf(IntOffset.Zero) }
    val a = anchor
    val modifier = if (a != null) {
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { c ->
                val p = c.positionOnScreen()
                val o = IntOffset(p.x.roundToInt(), p.y.roundToInt())
                if (o != origin) origin = o
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val up = waitForUpOrCancellation()
                    // Ninguém da ilha tratou o toque: foi fora do card
                    if (up != null && !up.isConsumed) IslandStateManager.collapse()
                }
            }
    } else Modifier
    Layout(content = { DynamicIslandUI() }, modifier = modifier) { measurables, constraints ->
        val p = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        if (a == null) {
            layout(p.width, p.height) { p.place(0, 0) }
        } else {
            layout(constraints.maxWidth, constraints.maxHeight) {
                val left = when (a.align) {
                    -1 -> a.left
                    1 -> a.right - p.width
                    else -> (a.left + a.right) / 2 - p.width / 2
                } - origin.x
                val maxX = (constraints.maxWidth - p.width).coerceAtLeast(0)
                p.place(left.coerceIn(0, maxX), a.top - origin.y)
            }
        }
    }
}

/**
 * Fundo da ilha: cor sólida ou vidro (transparente e fosco, só os olhos ficam coloridos).
 * [frost] (0..1) deixa o vidro mais fosco, junto com a porcentagem de desfoque escolhida.
 */
private fun Modifier.islandSurface(bg: IslandBackground, solid: Color, frost: Float = 0.6f): Modifier {
    val f = frost.coerceIn(0f, 1f)
    return when (bg) {
        IslandBackground.SOLID -> background(solid)
        IslandBackground.GLASS -> background(
            Brush.verticalGradient(
                listOf(Color(0xFF2A2E38).copy(alpha = 0.3f + 0.35f * f), Color(0xFF0E1016).copy(alpha = 0.38f + 0.4f * f))
            )
        ).background(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.1f + 0.1f * f), 0.45f to Color.Transparent)
        )
        IslandBackground.GLASS_LIGHT -> background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.4f + 0.35f * f), Color(0xFFE8ECF2).copy(alpha = 0.3f + 0.35f * f))
            )
        ).background(
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.25f + 0.15f * f), 0.5f to Color.Transparent)
        )
    }
}

/** Tamanho e posição dos olhos em cada modo (eles "viajam" suavemente entre os modos). */
private data class EyesSlot(val w: Dp, val h: Dp, val x: Dp, val y: Dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IslandSurface(
    settings: IslandSettings,
    d: Dims,
    mode: IslandMode,
    current: IslandNotification?,
    count: Int,
    index: Int,
    locked: Boolean,
    reaction: AvatarEvent,
    tasks: List<TaskItem>,
    media: MediaInfo?,
    focus: FocusState,
    events: List<CalEvent>,
    download: DownloadInfo?,
    live: Live,
    ambience: Ambience,
) {
    val context = LocalContext.current
    val lightGlass = settings.islandBackground == IslandBackground.GLASS_LIGHT
    val glass = settings.islandBackground != IslandBackground.SOLID
    val textColor = if (lightGlass) Color(0xFF15171C) else Color(settings.textColor)
    val colors = IslandColors(
        // no vidro, "bg" é só a cor de contraste dos botões em destaque
        bg = if (glass) Color(0xFF15171C) else Color(settings.islandColor),
        accent = Color(settings.accentColor),
        text = textColor,
        subtle = textColor.copy(alpha = 0.65f),
    )
    val tick = reaction.tick
    val motionGaze by MotionState.gaze.collectAsStateWithLifecycle()
    val anim = rememberEyeAnim(
        tick = tick,
        kind = reaction.kind,
        shouldPlay = { it > IslandAnimMemory.lastTick },
        onPlay = { IslandAnimMemory.lastTick = it },
    )

    // Relógio para cronômetro, barra da música e card
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(focus.running, media?.playing, mode) {
        while (focus.running || (media?.playing == true && mode == IslandMode.EXPANDED) || mode == IslandMode.EXPANDED) {
            now = System.currentTimeMillis()
            delay(if (mode == IslandMode.EXPANDED) 500L else 1_000L)
        }
        now = System.currentTimeMillis()
    }

    // Vídeo: a pílula diminui e os olhos ficam "assistindo" (olhando para baixo)
    val watching = live == Live.VIDEO && mode == IslandMode.COLLAPSED
    val pillH by animateDpAsState(if (watching) d.pill * 0.78f else d.pill, label = "pillH")

    // Foco: olhos vermelhos
    val focusing = focus.running && focus.mode == FocusMode.FOCUS && settings.focusRedEyes
    // Alerta vermelho (quente, memória, travando) também deixa os olhos vermelhos
    val redAlert = live == Live.ALERT
    val greenCharge = ambience.chargedGreen && !redAlert && !focusing
    val eyes = when {
        focusing || redAlert -> settings.eyes.copy(irisColor = 0xFFFF1744, accentColor = 0xFFFFCDD2)
        greenCharge -> settings.eyes.copy(irisColor = 0xFF00E676, accentColor = 0xFFB9F6CA)
        else -> settings.eyes
    }

    val gaze = when {
        locked -> Offset.Zero
        mode == IslandMode.NOTIFICATION_PEEK -> Offset(0f, 0.9f)   // olhando para o aviso embaixo
        watching -> Offset(0f, 1f)
        // Hora cheia e clima: olham para o lado onde aparece a informação
        live == Live.HOUR || live == Live.WEATHER -> Offset(1f, 0f)
        live == Live.NAV -> Offset(0.6f, 0.2f)
        else -> motionGaze
    }

    // Mola suave (sem "quicar" demais) para o card abrir e fechar de forma fluida
    val bouncy = spring<Dp>(dampingRatio = 0.82f, stiffness = 380f)
    val corner by animateDpAsState(
        targetValue = when (mode) {
            IslandMode.COLLAPSED -> pillH / 2
            IslandMode.NOTIFICATION_PEEK -> 28.dp * d.scale
            IslandMode.EXPANDED -> 28.dp * d.scale
        },
        animationSpec = bouncy, label = "corner"
    )
    val shape = RoundedCornerShape(corner)

    val slot = when (mode) {
        IslandMode.COLLAPSED -> EyesSlot(pillH * 2f, pillH, 0.dp, 0.dp)
        IslandMode.NOTIFICATION_PEEK -> EyesSlot(d.eyeW, d.eyeH, (d.peekW - d.eyeW) / 2, 10.dp * d.scale)
        IslandMode.EXPANDED -> EyesSlot(d.eyeW, d.eyeH, 14.dp * d.scale, 12.dp * d.scale)
    }
    val eyesW by animateDpAsState(slot.w, bouncy, label = "eyesW")
    val eyesH by animateDpAsState(slot.h, bouncy, label = "eyesH")
    val eyesX by animateDpAsState(slot.x, bouncy, label = "eyesX")
    val eyesY by animateDpAsState(slot.y, bouncy, label = "eyesY")

    val glow = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            glow.snapTo(1f)
            glow.animateTo(0.2f, tween(1400))
        }
    }
    val hasProgressBorder = live == Live.DOWNLOAD || live == Live.FOCUS
    val borderAlpha = if (settings.outlineGlow && mode != IslandMode.COLLAPSED && !hasProgressBorder) glow.value.coerceAtLeast(0.2f) else 0f

    val taps = remember { ArrayDeque<Long>() }

    // Um relógio só para todos os efeitos de fundo; parado quando nenhum está visível
    val costume = ambience.costume
    val showNotes = live == Live.MUSIC && settings.musicNotes
    val showMatrix = live == Live.DOWNLOAD && settings.matrixEffect
    // Carregando: letras caindo estilo Matrix no fundo
    val showChargeMatrix = ambience.charging && !locked && !showMatrix
    val showGhosts = costume == Costume.HALLOWEEN && !locked
    val showConfetti = costume == Costume.CARNIVAL && !locked && !showMatrix
    val clock = rememberClock(showNotes || showMatrix || showChargeMatrix || showGhosts || showConfetti || ambience.shake || ambience.dream || ambience.vomit || live == Live.ALERT || greenCharge)
    val time = { clock.value }

    // Halloween: os olhos se fecham quando o fantasma passa na frente deles
    var islandWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val eyesLeftPx = with(density) { eyesX.toPx() }
    val eyesWidthPx = with(density) { eyesW.toPx() }
    val ghostOverEyes by remember(showGhosts) {
        derivedStateOf {
            if (!showGhosts || islandWidthPx == 0) false
            else {
                val gx = ghostX(clock.value)
                gx != null && (gx * islandWidthPx) in (eyesLeftPx - eyesWidthPx * 0.15f)..(eyesLeftPx + eyesWidthPx * 1.15f)
            }
        }
    }
    val mood = ambience.mood.copy(closed = ghostOverEyes)
    val cornerSize = d.pill * 0.9f

    val keyguard = remember { context.getSystemService(android.content.Context.KEYGUARD_SERVICE) as KeyguardManager }
    val view = LocalView.current
    // Aba que o card abre: se tocou num aviso, abre nas notificações; senão nas tarefas do dia
    var openTab by remember { mutableStateOf(CardTab.TASKS) }

    fun onTap() {
        // Se o estado de "bloqueado" ficou preso, confere com o sistema antes de ignorar o toque
        if (locked) {
            if (keyguard.isKeyguardLocked) return
            IslandStateManager.setScreenLocked(false)
        }
        if (settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        val t = System.currentTimeMillis()
        taps.addLast(t)
        while (taps.isNotEmpty() && t - taps.first() > 1500L) taps.removeFirst()
        if (taps.size >= 5 && settings.ambientReactions) {
            taps.clear()
            IslandStateManager.react(AnimKind.ANGRY)
            return
        }
        when (mode) {
            IslandMode.EXPANDED -> IslandStateManager.collapse()
            IslandMode.NOTIFICATION_PEEK -> {
                openTab = if (current != null && current.kind != NotifKind.SEARCH) CardTab.NOTIFS else CardTab.TASKS
                IslandStateManager.expand()
            }
            IslandMode.COLLAPSED -> {
                // Abre no que está aparecendo: GPS → mini mapa, clima → previsão; senão o dia de hoje
                openTab = when (live) {
                    Live.NAV -> CardTab.NAV
                    Live.WEATHER -> CardTab.WEATHER
                    else -> CardTab.TASKS
                }
                IslandStateManager.expand()
            }
        }
    }

    // O toque vale na ilha inteira (inclusive na margem em volta), e os botões de dentro têm prioridade
    Box(
        Modifier
            .pointerInput(locked, mode, current) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var dy = 0f
                    var dx = 0f
                    var upChange: PointerInputChange? = null
                    var dragging = false
                    val beforeLong = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (c.changedToUpIgnoreConsumed()) { upChange = c; break }
                            dy += c.positionChange().y
                            dx += c.positionChange().x
                            if (abs(dy) > slop || abs(dx) > slop) { dragging = true; break }
                        }
                        true
                    }
                    when {
                        // Toque longo: falar com a IA
                        beforeLong == null -> {
                            if (!locked) NotificationActions.openAssistant(context, voice = true)
                            do {
                                val ev = awaitPointerEvent()
                                ev.changes.forEach { it.consume() }
                            } while (ev.changes.any { it.pressed })
                        }
                        // Toque simples (se nenhum botão de dentro já tratou)
                        upChange != null -> if (!upChange!!.isConsumed) {
                            upChange!!.consume()
                            onTap()
                        }
                        // Arrastar para baixo abre, para cima fecha
                        dragging -> {
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                dy += c.positionChange().y
                                c.consume()
                                if (c.changedToUpIgnoreConsumed()) break
                            }
                            if (!locked && abs(dy) > abs(dx)) {
                                if (dy < -40f) IslandStateManager.collapse()
                                else if (dy > 40f) { openTab = CardTab.TASKS; IslandStateManager.expand() }
                            }
                        }
                    }
                }
            }
            .padding(
                start = IslandLayout.OVERFLOW_DP.dp,
                end = IslandLayout.OVERFLOW_DP.dp,
                top = IslandLayout.OVERFLOW_TOP_DP.dp,
                bottom = IslandLayout.OVERFLOW_BOTTOM_DP.dp
            )
    ) {
        // Borda: a do card aberto é personalizável (cor e espessura)
        val cardBorderOn = mode == IslandMode.EXPANDED && settings.cardBorder
        val borderColor by animateColorAsState(
            when {
                cardBorderOn -> Color(settings.cardBorderColor)
                borderAlpha > 0f -> colors.accent.copy(alpha = borderAlpha)
                glass -> Color.White.copy(alpha = if (lightGlass) 0.55f else 0.28f)
                else -> Color.Transparent
            },
            tween(350), label = "borderColor"
        )
        val borderWidth by animateDpAsState(if (cardBorderOn) settings.cardBorderWidthDp.coerceIn(1, 5).dp else 1.dp, tween(350), label = "borderW")
        Box(
            modifier = Modifier
                // Ligação ou alarme tocando: a ilha inteira vibra
                .graphicsLayer {
                    if (ambience.shake) translationX = sin(clock.value * 70f) * 2.5f.dp.toPx() else translationX = 0f
                }
                .border(borderWidth, borderColor, shape)
                .onSizeChanged { islandWidthPx = it.width }
                .clip(shape)
                .islandSurface(settings.islandBackground, Color(settings.islandColor), settings.glassBlurPercent / 100f),
            contentAlignment = Alignment.Center
        ) {
            // Fundos: imagem escolhida e efeitos animados
            val bg = settings.islandBgPath
            if (bg != null) IslandBackgroundImage(bg, settings.islandBgAlpha, Modifier.matchParentSize())
            if (showChargeMatrix) MatrixBackground(MatrixGreen, 9.dp * d.scale, time, Modifier.matchParentSize())
            if (showConfetti) ConfettiBackground(time, Modifier.matchParentSize())
            if (showGhosts) GhostsBackground(time, Modifier.matchParentSize())
            if (showNotes) MusicNotesBackground(colors.accent, time, Modifier.matchParentSize())
            if (showMatrix) MatrixBackground(MatrixGreen, 9.dp * d.scale, time, Modifier.matchParentSize())
            if (live == Live.ALERT) RedAlertGlow(corner, time, Modifier.matchParentSize())
            if (greenCharge) RedAlertGlow(corner, time, Modifier.matchParentSize(), red = ChargedGreen, speed = 2f)

            // Enfeite de canto (abóbora, máscara): na pílula fica no espaço da direita, nos cards no canto de cima
            if (costume.corner && !locked) {
                CornerDecoration(
                    costume,
                    if (mode == IslandMode.COLLAPSED) Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).size(cornerSize)
                    else Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp).size(22.dp * d.scale)
                )
            }

            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    // O conteúdo novo aparece enquanto a ilha cresce (a partir de cima, como a ilha do iPhone)
                    val top = TransformOrigin(0.5f, 0f)
                    (fadeIn(tween(260, delayMillis = 70, easing = LinearOutSlowInEasing)) +
                        scaleIn(tween(340, delayMillis = 40, easing = FastOutSlowInEasing), initialScale = 0.9f, transformOrigin = top))
                        .togetherWith(
                            fadeOut(tween(110, easing = FastOutLinearInEasing)) +
                                scaleOut(tween(180), targetScale = 0.94f, transformOrigin = top)
                        )
                        .using(SizeTransform(clip = true) { _, _ -> spring(dampingRatio = 0.82f, stiffness = 380f) })
                },
                label = "island"
            ) { m ->
                when (m) {
                    IslandMode.COLLAPSED -> Collapsed(d, pillH, live, focus, media, download, now, colors, count, locked, if (costume.corner && !locked) cornerSize else 0.dp, ambience, time)
                    IslandMode.NOTIFICATION_PEEK -> Peek(d, current, events, now, colors)
                    IslandMode.EXPANDED -> Expanded(d, settings, current, count, index, tasks, media, live == Live.MUSIC, openTab, now, colors, ambience)
                }
            }
        }

        // Borda contando o tempo do foco / a porcentagem do download
        when {
            live == Live.DOWNLOAD && download != null && download.fraction >= 0f ->
                ProgressBorder(download.fraction, corner, MatrixGreen, 3.dp * d.scale, Modifier.matchParentSize())
            live == Live.FOCUS -> {
                val fraction = if (focus.mode == FocusMode.STOPWATCH) (focus.elapsedMs(now) % 60_000L) / 60_000f else 1f - focus.fraction(now)
                ProgressBorder(fraction, corner, if (focus.mode == FocusMode.BREAK) colors.accent else FocusRed, 3.dp * d.scale, Modifier.matchParentSize())
            }
        }

        // Os olhos ficam por cima e "viajam" entre a pílula, o aviso e o card
        EyesView(
            eyes = eyes,
            width = eyesW,
            height = eyesH,
            reactionTick = tick,
            kind = reaction.kind,
            anim = anim,
            gaze = gaze,
            locked = locked,
            mood = mood,
            modifier = Modifier.offset(x = eyesX, y = eyesY),
        )
        // Chapéu, orelhas ou barba da fantasia, por cima dos olhos
        CostumeOverlay(costume, Modifier.offset(x = eyesX, y = eyesY).size(eyesW, eyesH))
    }
}

// ------------------------------------------------------------------
// Pílula minimizada
// ------------------------------------------------------------------

@Composable
private fun Collapsed(
    d: Dims,
    h: Dp,
    live: Live,
    focus: FocusState,
    media: MediaInfo?,
    download: DownloadInfo?,
    now: Long,
    colors: IslandColors,
    count: Int,
    locked: Boolean,
    cornerSlot: Dp,
    ex: Ambience,
    time: () -> Float,
) {
    Row(Modifier.height(h), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(h * 2f).fillMaxHeight()) {
            if (count > 0 && !locked) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }
        }
        when (live) {
            Live.DOWNLOAD -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Download, null, tint = MatrixGreen, modifier = Modifier.size(14.dp * d.scale))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (download == null || download.fraction < 0f) "…" else "${(download.fraction * 100).toInt()}%",
                    color = MatrixGreen, fontSize = d.sp(13f), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace
                )
            }
            Live.FOCUS -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    focus.label(now), color = if (focus.mode == FocusMode.BREAK) colors.accent else FocusRed,
                    fontSize = d.sp(13f), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace
                )
            }
            Live.MUSIC -> Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Equalizer(colors.accent, playing = true)
                Spacer(Modifier.width(6.dp))
                val art = media?.takeIf { it.playing }?.art
                if (art != null) {
                    Image(art, null, Modifier.size(h - 12.dp).clip(RoundedCornerShape(6.dp)))
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                }
            }
            // Ligação: ícone do telefone na lateral (verde tocando, vermelho quando demora)
            Live.CALL -> Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val angry = ex.mood.fury > 0f
                Box(
                    Modifier
                        .size(h - 10.dp)
                        .clip(CircleShape)
                        .background(if (angry) Color(0xFFFF3B30) else Color(0xFF34C759)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Call, null, tint = Color.White, modifier = Modifier.size((h - 10.dp) * 0.6f))
                }
                val name = ex.call?.name
                if (!name.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        name, color = colors.text, fontSize = d.sp(12f), fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 96.dp * d.scale)
                    )
                }
            }
            // Alerta vermelho: ícone + o que está errado (temperatura, memória, travando)
            Live.ALERT -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val a = ex.health
                Icon(
                    when (a?.issue) {
                        HealthIssue.HOT -> Icons.Rounded.Thermostat
                        HealthIssue.MEMORY -> Icons.Rounded.Memory
                        HealthIssue.BATTERY -> Icons.Rounded.BatteryAlert
                        else -> Icons.Rounded.Speed
                    },
                    null, tint = Color(0xFFFF1744), modifier = Modifier.size(h - 14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(a?.detail.orEmpty(), color = Color(0xFFFF5252), fontSize = d.sp(12f), fontWeight = FontWeight.Bold, maxLines = 1)
            }
            // GPS em rota: seta, distância e instrução
            Live.NAV -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val n = ex.nav
                val arrow = n?.arrow
                if (arrow != null) Image(arrow, null, Modifier.size(h - 10.dp))
                else Icon(Icons.Rounded.Navigation, null, tint = colors.accent, modifier = Modifier.size(h - 14.dp))
                Spacer(Modifier.width(6.dp))
                Column(Modifier.widthIn(max = 150.dp * d.scale)) {
                    if (!n?.distance.isNullOrBlank()) {
                        Text(n!!.distance, color = colors.text, fontSize = d.sp(13f), fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    if (!n?.instruction.isNullOrBlank()) {
                        Text(n!!.instruction, color = colors.subtle, fontSize = d.sp(10f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // Hora cheia ao lado dos olhos
            Live.HOUR -> Text(
                ex.hourText.orEmpty(), color = colors.accent, fontSize = d.sp(16f), fontWeight = FontWeight.Black,
                modifier = Modifier.padding(end = 14.dp)
            )
            // Clima ao desbloquear: ícone + temperatura
            Live.WEATHER -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val w = ex.weather
                if (w != null) {
                    WeatherIcon(w.sky, w.isDay, Modifier.size(h - 8.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${w.temp}°", color = colors.text, fontSize = d.sp(15f), fontWeight = FontWeight.Bold)
                }
            }
            // Carregando acima de 85%: bateria verde com a porcentagem
            Live.CHARGED -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.BatteryChargingFull, null, tint = ChargedGreen, modifier = Modifier.size(h - 14.dp))
                Spacer(Modifier.width(3.dp))
                Text("${ex.batteryLevel}%", color = ChargedGreen, fontSize = d.sp(13f), fontWeight = FontWeight.Bold)
            }
            Live.VIDEO, Live.NONE -> Unit
        }
        // Muito enjoado: códigos saindo da boca e caindo
        if (ex.vomit) {
            CodeVomit(time, Modifier.size(width = h * 1.8f, height = h))
        }
        // Cochilando: balão de sonho / "zzz" ao lado dos olhos
        if (ex.dream && live == Live.NONE) {
            DreamBubble(colors.accent, time, Modifier.size(width = h * 1.4f, height = h))
        }
        if (cornerSlot > 0.dp) Spacer(Modifier.width(cornerSlot + 6.dp))
    }
}

@Composable
private fun Equalizer(color: Color, playing: Boolean) {
    val t = rememberInfiniteTransition(label = "eq")
    val b1 by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b2")
    val b3 by t.animateFloat(0.5f, 0.9f, infiniteRepeatable(tween(510), RepeatMode.Reverse), label = "b3")
    Row(Modifier.height(14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(b1, b2, b3).forEach { v ->
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(if (playing) v else 0.3f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

// ------------------------------------------------------------------
// Aviso: olhos em cima olhando para baixo, ícone e nome embaixo
// ------------------------------------------------------------------

private fun kindIcon(kind: NotifKind): ImageVector? = when (kind) {
    NotifKind.CALENDAR -> Icons.Rounded.CalendarMonth
    NotifKind.TASK -> Icons.Rounded.TaskAlt
    NotifKind.WELLBEING -> Icons.Rounded.LocalDrink
    NotifKind.FOCUS -> Icons.Rounded.Timer
    NotifKind.MUSIC -> Icons.Rounded.MusicNote
    NotifKind.SEARCH -> Icons.Rounded.Search
    NotifKind.DOWNLOAD -> Icons.Rounded.DownloadDone
    NotifKind.CLOCK -> Icons.Rounded.Alarm
    NotifKind.MESSAGE -> null
}

/** Linha de baixo do aviso. Mensagens não mostram o conteúdo. */
private fun subtitleFor(n: IslandNotification): String = when (n.kind) {
    NotifKind.MESSAGE -> if (n.isGroup) "Mensagem no grupo • ${n.appName}" else n.appName
    NotifKind.MUSIC -> listOf(n.text, n.appName).filter { it.isNotBlank() }.joinToString(" • ")
    else -> n.text
}

@Composable
private fun Peek(d: Dims, n: IslandNotification?, events: List<CalEvent>, now: Long, colors: IslandColors) {
    val context = LocalContext.current
    Column(
        Modifier
            .width(d.peekW)
            .padding(start = 14.dp, end = 14.dp, top = 10.dp * d.scale + d.eyeH + 8.dp * d.scale, bottom = 12.dp * d.scale),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (n == null) {
            Text("Tudo em dia ✨", color = colors.text, fontSize = d.sp(13f))
            return@Column
        }
        when (n.kind) {
            // Pergunta de pesquisa do texto selecionado
            NotifKind.SEARCH -> {
                Text(
                    "“${n.title}”", color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = d.sp(14f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                )
                Text("Pesquisar com a IA?", color = colors.subtle, fontSize = d.sp(11f))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IslandChip(Icons.Rounded.Search, "Pesquisar", colors, d, primary = true) {
                        NotificationActions.searchWithAi(context, n.title)
                    }
                    IslandChip(Icons.Rounded.Close, "Não", colors, d) { IslandStateManager.dismissCurrent() }
                }
            }
            // Evento: título, horário e um resumo do resto do dia
            NotifKind.CALENDAR -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NotifIcon(n, colors, 20.dp * d.scale)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        n.displayName, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = d.sp(14f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Text(n.text, color = colors.accent, fontSize = d.sp(12f), fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center)
                val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                val later = events.filter { !it.allDay && it.begin > now && it.id != n.eventId }.take(2)
                if (later.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    later.forEach { e ->
                        Text(
                            "${fmt.format(Date(e.begin))} • ${e.title}", color = colors.subtle, fontSize = d.sp(11f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val meeting = n.meetingUrl
                if (meeting != null) {
                    Spacer(Modifier.height(6.dp))
                    IslandChip(Icons.Rounded.Videocam, "Entrar", colors, d, primary = true) {
                        NotificationActions.joinMeeting(context, meeting)
                    }
                }
            }
            // Mensagens e demais avisos: ícone do app + nome do contato
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NotifIcon(n, colors, 22.dp * d.scale)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        n.displayName, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = d.sp(14f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = d.peekW - 70.dp)
                    )
                }
                val sub = subtitleFor(n)
                if (sub.isNotBlank()) {
                    Text(sub, color = colors.subtle, fontSize = d.sp(11f), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun NotifIcon(n: IslandNotification?, colors: IslandColors, size: Dp) {
    if (n == null) return
    val img = n.appIcon
    val icon = kindIcon(n.kind)
    if (img != null) {
        Image(img, n.appName, Modifier.size(size).clip(RoundedCornerShape(size / 3)))
    } else if (icon != null) {
        Box(
            Modifier.size(size).clip(CircleShape).background(colors.accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = colors.accent, modifier = Modifier.size(size * 0.62f)) }
    }
}

// ------------------------------------------------------------------
// Toque: um retângulo compacto com as informações
// ------------------------------------------------------------------

/** O que o card mostra: tarefas do dia (padrão), notificações ou a música. */
private enum class CardTab { TASKS, NOTIFS, MUSIC, WEATHER, NAV }

@Composable
private fun Expanded(
    d: Dims,
    settings: IslandSettings,
    n: IslandNotification?,
    count: Int,
    index: Int,
    tasks: List<TaskItem>,
    media: MediaInfo?,
    musicOn: Boolean,
    initialTab: CardTab,
    now: Long,
    colors: IslandColors,
    ex: Ambience,
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(initialTab) }
    // Se a rota terminou com o mapa aberto, volta para o dia de hoje
    if (tab == CardTab.NAV && ex.nav == null) tab = CardTab.TASKS
    val nextAlarm by ClockState.nextAlarm.collectAsStateWithLifecycle()
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM", Locale("pt", "BR")) }

    fun select(t: CardTab) {
        tab = if (tab == t) CardTab.TASKS else t
        IslandStateManager.touch()
    }

    Column(
        Modifier
            .width(d.expW)
            .padding(horizontal = 14.dp * d.scale, vertical = 12.dp * d.scale),
        verticalArrangement = Arrangement.spacedBy(8.dp * d.scale)
    ) {
        // Cabeçalho: olhos (desenhados por cima) + título, hora e próximo alarme
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(width = d.eyeW, height = d.eyeH))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when (tab) {
                        CardTab.TASKS -> "Hoje"
                        CardTab.NOTIFS -> "Notificações"
                        CardTab.MUSIC -> "Tocando agora"
                        CardTab.WEATHER -> "Previsão do tempo"
                        CardTab.NAV -> ex.nav?.appName ?: "Navegação"
                    },
                    color = colors.text, fontWeight = FontWeight.Bold, fontSize = d.sp(15f)
                )
                val alarm = nextAlarm?.takeIf { it > now && it - now < 24 * 3_600_000L }
                Text(
                    "${timeFmt.format(Date(now))} • ${dateFmt.format(Date(now))}" + (if (alarm != null) "  ⏰ ${timeFmt.format(Date(alarm))}" else ""),
                    color = colors.subtle, fontSize = d.sp(11f), maxLines = 1
                )
            }
        }

        when (tab) {
            CardTab.TASKS -> {
                TodayEvents(d, ex.events, now, colors)
                TodayTasks(d, tasks, colors)
            }
            CardTab.NOTIFS -> NotificationPane(d, settings, n, count, index, colors)
            CardTab.MUSIC -> MusicPane(d, media, musicOn, now, colors)
            CardTab.WEATHER -> WeatherPane(d, ex.weather, colors)
            CardTab.NAV -> NavPane(d, ex.nav, colors)
        }

        // Embaixo: (GPS), notificações, música, clima e IA
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (ex.nav != null) {
                RoundAction(Icons.Rounded.Navigation, colors, d, primary = tab == CardTab.NAV) { select(CardTab.NAV) }
            }
            Box {
                RoundAction(Icons.Rounded.Notifications, colors, d, primary = tab == CardTab.NOTIFS) { select(CardTab.NOTIFS) }
                if (count > 0) Badge(count, colors, Modifier.align(Alignment.TopEnd))
            }
            Box {
                RoundAction(Icons.Rounded.MusicNote, colors, d, primary = tab == CardTab.MUSIC) { select(CardTab.MUSIC) }
                if (musicOn) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                }
            }
            if (settings.weatherEnabled) {
                Box(
                    Modifier
                        .size(38.dp * d.scale)
                        .clip(CircleShape)
                        .background(if (tab == CardTab.WEATHER) colors.accent else colors.text.copy(alpha = 0.1f))
                        .clickable { select(CardTab.WEATHER) },
                    contentAlignment = Alignment.Center
                ) {
                    val w = ex.weather
                    if (w != null) WeatherIcon(w.sky, w.isDay, Modifier.size(24.dp * d.scale))
                    else Icon(Icons.Rounded.WbSunny, null, tint = colors.text, modifier = Modifier.size(19.dp * d.scale))
                }
            }
            RoundAction(Icons.Rounded.AutoAwesome, colors, d, primary = false) { NotificationActions.openAssistant(context, voice = false) }
        }
    }
}

/** Eventos do calendário de hoje (que ainda não terminaram). */
@Composable
private fun TodayEvents(d: Dims, events: List<CalEvent>, now: Long, colors: IslandColors) {
    val context = LocalContext.current
    val endOfDay = remember(now / 3_600_000L) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
        }.timeInMillis
    }
    val today = events.filter { it.begin <= endOfDay && it.end > now }.take(4)
    if (today.isEmpty()) return
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        today.forEach { e ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.text.copy(alpha = 0.07f))
                    .clickable { com.seupacote.dynamicisland.data.CalendarRepository.openEvent(context, e.id, e.begin) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(width = 4.dp, height = 18.dp * d.scale)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (e.color != 0) Color(e.color) else colors.accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        e.allDay -> "Dia todo"
                        e.begin <= now -> "Agora"
                        else -> fmt.format(Date(e.begin))
                    },
                    color = colors.accent, fontSize = d.sp(11f), fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.width(8.dp))
                Text(e.title, color = colors.text, fontSize = d.sp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                val meeting = e.meetingUrl
                if (meeting != null) SmallIcon(Icons.Rounded.Videocam, colors, d) { NotificationActions.joinMeeting(context, meeting) }
            }
        }
    }
}

/** Previsão do tempo detalhada: agora, próximas horas e próximos dias. */
@Composable
private fun WeatherPane(d: Dims, w: WeatherInfo?, colors: IslandColors) {
    val context = LocalContext.current
    if (w == null) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Clima indisponível. Permita a localização ou escolha uma cidade nas configurações.",
                color = colors.subtle, fontSize = d.sp(12f), textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            IslandChip(null, "Configurar", colors, d, primary = true) { NotificationActions.openMain(context, "olhos") }
        }
        return
    }
    val hourFmt = remember { SimpleDateFormat("HH'h'", Locale.getDefault()) }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale("pt", "BR")) }
    // Agora
    Row(verticalAlignment = Alignment.CenterVertically) {
        WeatherIcon(w.sky, w.isDay, Modifier.size(52.dp * d.scale))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${w.temp}°", color = colors.text, fontSize = d.sp(30f), fontWeight = FontWeight.Bold)
            Text(
                w.description + if (w.place.isNotBlank()) " • ${w.place}" else "",
                color = colors.subtle, fontSize = d.sp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("Sensação ${w.feels}°", color = colors.subtle, fontSize = d.sp(10f))
            Text("Umidade ${w.humidity}%", color = colors.subtle, fontSize = d.sp(10f))
            Text("Vento ${w.wind} km/h", color = colors.subtle, fontSize = d.sp(10f))
        }
    }
    // Próximas horas
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.text.copy(alpha = 0.07f))
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        w.hourly.take(6).forEach { h ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hourFmt.format(Date(h.time)), color = colors.subtle, fontSize = d.sp(10f))
                WeatherIcon(h.sky, h.isDay, Modifier.size(22.dp * d.scale))
                Text("${h.temp}°", color = colors.text, fontSize = d.sp(11f), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    // Próximos dias
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        w.daily.take(5).forEachIndexed { i, day ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (i == 0) "Hoje" else dayFmt.format(Date(day.date)).replaceFirstChar { it.uppercase() },
                    color = colors.text, fontSize = d.sp(12f), modifier = Modifier.width(44.dp * d.scale)
                )
                WeatherIcon(day.sky, true, Modifier.size(20.dp * d.scale))
                Spacer(Modifier.width(6.dp))
                Text(if (day.rainProb > 0) "💧${day.rainProb}%" else "", color = colors.subtle, fontSize = d.sp(10f), modifier = Modifier.weight(1f))
                Text("${day.min}°", color = colors.subtle, fontSize = d.sp(12f))
                Spacer(Modifier.width(8.dp))
                Text("${day.max}°", color = colors.text, fontSize = d.sp(12f), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** GPS em rota: mini mapa da sua posição + a próxima manobra. */
@Composable
private fun NavPane(d: Dims, nav: NavInfo?, colors: IslandColors) {
    if (nav == null) return
    MiniMap(
        colors.accent,
        Modifier
            .fillMaxWidth()
            .height(150.dp * d.scale)
            .clip(RoundedCornerShape(16.dp))
    )
    Text("© OpenStreetMap", color = colors.subtle, fontSize = 8.sp, modifier = Modifier.padding(start = 4.dp))
    InfoRow(colors, onClick = { runCatching { nav.contentIntent?.send() } }) {
        val arrow = nav.arrow
        if (arrow != null) Image(arrow, null, Modifier.size(34.dp * d.scale))
        else Icon(Icons.Rounded.Navigation, null, tint = colors.accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            if (nav.distance.isNotBlank()) Text(nav.distance, color = colors.text, fontSize = d.sp(16f), fontWeight = FontWeight.Bold)
            if (nav.instruction.isNotBlank()) Text(nav.instruction, color = colors.text, fontSize = d.sp(12f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (nav.eta.isNotBlank()) Text(nav.eta, color = colors.subtle, fontSize = d.sp(10f), maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = colors.subtle, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Badge(count: Int, colors: IslandColors, modifier: Modifier) {
    Box(
        modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(Color(0xFFFF5252)),
        contentAlignment = Alignment.Center
    ) {
        Text(if (count > 9) "9+" else "$count", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

/** Tarefas do dia: pendentes primeiro (pelo horário), toque no círculo para concluir. */
@Composable
private fun TodayTasks(d: Dims, tasks: List<TaskItem>, colors: IslandColors) {
    val context = LocalContext.current
    val pending = tasks.filter { !it.done }.sortedWith(compareBy<TaskItem>({ it.timeMinutes ?: Int.MAX_VALUE }, { -it.priority.ordinal }))
    val done = tasks.filter { it.done }
    if (pending.isEmpty() && done.isEmpty()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Nenhuma tarefa para hoje ✨", color = colors.subtle, fontSize = d.sp(12f))
            Spacer(Modifier.height(6.dp))
            IslandChip(null, "Nova tarefa", colors, d, primary = true) { NotificationActions.openMain(context, "agenda") }
        }
        return
    }
    val shown = pending.take(5) + done.take((6 - pending.size.coerceAtMost(5)).coerceIn(0, 2))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { t ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.text.copy(alpha = 0.07f))
                    .clickable { Graph.tasks.toggle(t.id); IslandStateManager.touch() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(18.dp * d.scale)
                        .clip(CircleShape)
                        .border(2.dp, if (t.done) colors.accent else colors.subtle, CircleShape)
                        .background(if (t.done) colors.accent else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    if (t.done) Icon(Icons.Rounded.Check, null, tint = colors.bg, modifier = Modifier.size(12.dp * d.scale))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    t.title, color = if (t.done) colors.subtle else colors.text, fontSize = d.sp(13f),
                    textDecoration = if (t.done) TextDecoration.LineThrough else null,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                val tm = t.timeMinutes
                if (tm != null) {
                    Text("%02d:%02d".format(tm / 60, tm % 60), color = colors.accent, fontSize = d.sp(11f), fontFamily = FontFamily.Monospace)
                }
            }
        }
        val more = pending.size - 5
        if (more > 0) {
            Text(
                "+$more tarefa${if (more == 1) "" else "s"}", color = colors.subtle, fontSize = d.sp(11f),
                modifier = Modifier.clickable { NotificationActions.openMain(context, "agenda") }.padding(start = 6.dp)
            )
        }
    }
}

@Composable
private fun NotificationPane(d: Dims, settings: IslandSettings, n: IslandNotification?, count: Int, index: Int, colors: IslandColors) {
    val context = LocalContext.current
    if (n == null) {
        Text("Nenhuma notificação", color = colors.subtle, fontSize = d.sp(12f), modifier = Modifier.padding(start = 4.dp))
        return
    }
    InfoRow(colors) {
        NotifIcon(n, colors, 26.dp * d.scale)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(n.displayName, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = d.sp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = if (n.kind == NotifKind.MESSAGE && settings.showMessageText) n.text else subtitleFor(n)
            if (sub.isNotBlank()) Text(sub, color = colors.subtle, fontSize = d.sp(11f), maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (count > 1) {
            SmallIcon(Icons.Rounded.ChevronLeft, colors, d) { IslandStateManager.previous() }
            Text("${index + 1}/$count", color = colors.subtle, fontSize = d.sp(11f))
            SmallIcon(Icons.Rounded.ChevronRight, colors, d) { IslandStateManager.next() }
        }
        Spacer(Modifier.weight(1f))
        val meeting = n.meetingUrl
        if (n.kind == NotifKind.SEARCH) {
            SmallIcon(Icons.Rounded.Search, colors, d) { NotificationActions.searchWithAi(context, n.title) }
        } else {
            if (meeting != null) SmallIcon(Icons.Rounded.Videocam, colors, d) { NotificationActions.joinMeeting(context, meeting) }
            if (n.replyAction != null) SmallIcon(Icons.AutoMirrored.Rounded.Reply, colors, d) { NotificationActions.openQuickReply(context, n) }
            SmallIcon(Icons.AutoMirrored.Rounded.OpenInNew, colors, d) { NotificationActions.open(context, n) }
        }
        SmallIcon(Icons.Rounded.Close, colors, d) {
            if (!n.isDemo && (n.kind == NotifKind.MESSAGE || n.kind == NotifKind.CLOCK)) IslandNotificationListener.cancel(n.key)
            IslandStateManager.dismissCurrent()
        }
    }
}

@Composable
private fun MusicPane(d: Dims, media: MediaInfo?, musicOn: Boolean, now: Long, colors: IslandColors) {
    val context = LocalContext.current
    if (media == null) {
        Text(
            if (musicOn) "Tocando áudio em outro app 🎵" else "Nada tocando agora",
            color = colors.subtle, fontSize = d.sp(12f), modifier = Modifier.padding(start = 4.dp)
        )
        return
    }
    InfoRow(colors) {
        val art = media.art
        if (art != null) {
            Image(art, null, Modifier.size(44.dp * d.scale).clip(RoundedCornerShape(10.dp)))
        } else {
            Icon(if (media.isVideo) Icons.Rounded.Videocam else Icons.Rounded.MusicNote, null, tint = colors.accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(media.title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = d.sp(13f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(media.artist, media.appName).filter { it.isNotBlank() }.joinToString(" • "),
                color = colors.subtle, fontSize = d.sp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (media.durationMs > 0) {
                Spacer(Modifier.height(5.dp))
                ProgressBar(media.currentPosition(now).toFloat() / media.durationMs, colors.accent, colors)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        SmallIcon(Icons.Rounded.SkipPrevious, colors, d) { MediaState.previous(); IslandStateManager.touch() }
        SmallIcon(if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, colors, d) { MediaState.playPause(); IslandStateManager.touch() }
        SmallIcon(Icons.Rounded.SkipNext, colors, d) { MediaState.next(); IslandStateManager.touch() }
        Spacer(Modifier.width(8.dp))
        // A IA conta sobre a música / o vídeo
        IslandChip(Icons.Rounded.AutoAwesome, "Sobre", colors, d) {
            val what = if (media.isVideo) "o vídeo" else "a música"
            NotificationActions.searchWithAi(context, "$what \"${media.title}\"${if (media.artist.isNotBlank()) " de ${media.artist}" else ""}")
        }
    }
}

@Composable
private fun InfoRow(colors: IslandColors, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.text.copy(alpha = 0.07f))
            .let { if (onClick != null) it.clickable { onClick() } else it }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color, colors: IslandColors) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(colors.text.copy(alpha = 0.15f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
    }
}

@Composable
private fun IslandChip(
    icon: ImageVector?,
    label: String,
    colors: IslandColors,
    d: Dims,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val bg = if (primary) colors.accent else colors.text.copy(alpha = 0.12f)
    val fg = if (primary) colors.bg else colors.text
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp * d.scale))
            Spacer(Modifier.width(5.dp))
        }
        Text(label, color = fg, fontSize = d.sp(12f), fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SmallIcon(icon: ImageVector, colors: IslandColors, d: Dims, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp * d.scale)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp * d.scale))
    }
}

@Composable
private fun RoundAction(icon: ImageVector, colors: IslandColors, d: Dims, primary: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp * d.scale)
            .clip(CircleShape)
            .background(if (primary) colors.accent else colors.text.copy(alpha = 0.1f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (primary) colors.bg else colors.text, modifier = Modifier.size(19.dp * d.scale))
    }
}
