package com.seupacote.dynamicisland.ui.island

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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.AvatarEvent
import com.seupacote.dynamicisland.data.CalEvent
import com.seupacote.dynamicisland.data.CalendarState
import com.seupacote.dynamicisland.data.FocusMode
import com.seupacote.dynamicisland.data.FocusState
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandMode
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.MediaInfo
import com.seupacote.dynamicisland.data.MediaState
import com.seupacote.dynamicisland.data.MotionState
import com.seupacote.dynamicisland.data.NotifKind
import com.seupacote.dynamicisland.data.TaskItem
import com.seupacote.dynamicisland.eyes.EyesView
import com.seupacote.dynamicisland.eyes.rememberEyeAnim
import com.seupacote.dynamicisland.service.IslandNotificationListener
import com.seupacote.dynamicisland.service.NotificationActions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Margem transparente em volta da ilha (para o brilho dos olhos).
 * O IslandWindowController compensa essa margem na posição da janela.
 */
object IslandLayout {
    const val OVERFLOW_DP = 8
    const val OVERFLOW_BOTTOM_DP = 8
}

/** Lembra a última animação tocada, para não repetir quando a ilha reaparece. */
private object IslandAnimMemory {
    var lastTick = 0
}

private data class IslandColors(val bg: Color, val accent: Color, val text: Color, val subtle: Color)

/** Algo "ao vivo" na ilha minimizada: cronômetro de foco ou música. */
private enum class Live { NONE, FOCUS, MUSIC }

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

    // Na tela bloqueada fica só a pílula com os olhos (nada de notificação)
    val mode = if (locked) IslandMode.COLLAPSED else rawMode
    val live = when {
        locked -> Live.NONE
        focus.running -> Live.FOCUS
        settings.musicEnabled && media?.playing == true -> Live.MUSIC
        else -> Live.NONE
    }

    val visible = settings.enabled && when {
        locked -> settings.lockScreenEyes
        settings.hideWhenIdle -> mode != IslandMode.COLLAPSED || live != Live.NONE
        else -> true
    }

    val view = LocalView.current
    LaunchedEffect(reaction.tick) {
        if (reaction.tick > 0 && settings.haptics && !locked) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn(),
        exit = scaleOut(targetScale = 0.4f) + fadeOut(),
    ) {
        IslandSurface(settings, mode, current, active.size, index, locked, reaction, tasks, media, focus, events, live)
    }
}

/** Tamanho e posição dos olhos em cada modo (eles "viajam" suavemente entre os modos). */
private data class EyesSlot(val w: Dp, val h: Dp, val x: Dp, val y: Dp)

private fun slotFor(mode: IslandMode, s: IslandSettings): EyesSlot {
    val h = s.collapsedSizeDp.dp
    return when (mode) {
        IslandMode.COLLAPSED -> EyesSlot(h * 2f, h, 0.dp, 0.dp)
        IslandMode.NOTIFICATION_PEEK -> {
            val eh = s.peekHeightDp.dp - 18.dp
            EyesSlot(eh * 1.6f, eh, 10.dp, 9.dp)
        }
        IslandMode.EXPANDED -> EyesSlot(68.dp, 42.dp, 14.dp, 12.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IslandSurface(
    settings: IslandSettings,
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
    live: Live,
) {
    val context = LocalContext.current
    val colors = IslandColors(
        bg = Color(settings.islandColor),
        accent = Color(settings.accentColor),
        text = Color(settings.textColor),
        subtle = Color(settings.textColor).copy(alpha = 0.65f),
    )
    val tick = reaction.tick
    val gaze by MotionState.gaze.collectAsStateWithLifecycle()

    val anim = rememberEyeAnim(
        tick = tick,
        kind = reaction.kind,
        shouldPlay = { it > IslandAnimMemory.lastTick },
        onPlay = { IslandAnimMemory.lastTick = it },
    )

    // Relógio para o cronômetro e a barra da música
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(focus.running, media?.playing, mode) {
        while (focus.running || (media?.playing == true && mode == IslandMode.EXPANDED)) {
            now = System.currentTimeMillis()
            delay(500L)
        }
        now = System.currentTimeMillis()
    }

    val pillH = settings.collapsedSizeDp.dp
    val bouncy = spring<Dp>(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
    val corner by animateDpAsState(
        targetValue = when (mode) {
            IslandMode.COLLAPSED -> pillH / 2
            IslandMode.NOTIFICATION_PEEK -> settings.peekHeightDp.dp / 2
            IslandMode.EXPANDED -> 34.dp
        },
        animationSpec = bouncy, label = "corner"
    )
    val shape = RoundedCornerShape(corner)

    val slot = slotFor(mode, settings)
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
    val borderAlpha = if (settings.outlineGlow && mode != IslandMode.COLLAPSED) glow.value.coerceAtLeast(0.2f) else 0f

    // Toques muito rápidos e repetidos deixam os olhos bravos
    val taps = remember { ArrayDeque<Long>() }

    Box(
        Modifier.padding(
            start = IslandLayout.OVERFLOW_DP.dp,
            end = IslandLayout.OVERFLOW_DP.dp,
            top = IslandLayout.OVERFLOW_DP.dp,
            bottom = IslandLayout.OVERFLOW_BOTTOM_DP.dp
        )
    ) {
        Box(
            modifier = Modifier
                .border(1.dp, colors.accent.copy(alpha = borderAlpha), shape)
                .clip(shape)
                .background(colors.bg)
                .pointerInput(locked) {
                    if (locked) return@pointerInput
                    var drag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = {
                            when {
                                drag < -40f -> IslandStateManager.collapse()
                                drag > 40f -> IslandStateManager.expand()
                            }
                        },
                        onVerticalDrag = { change, dy -> change.consume(); drag += dy }
                    )
                }
                .combinedClickable(
                    onClick = {
                        if (!locked) {
                            val t = System.currentTimeMillis()
                            taps.addLast(t)
                            while (taps.isNotEmpty() && t - taps.first() > 1500L) taps.removeFirst()
                            if (taps.size >= 4 && settings.ambientReactions) {
                                taps.clear()
                                IslandStateManager.react(AnimKind.ANGRY)
                            } else when (mode) {
                                IslandMode.EXPANDED -> IslandStateManager.collapse()
                                else -> IslandStateManager.expand()
                            }
                        }
                    },
                    // Toque longo: falar com a IA
                    onLongClick = { if (!locked) NotificationActions.openAssistant(context, voice = true) }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    // A saída termina antes da entrada começar: nunca aparecem dois conteúdos juntos
                    (fadeIn(tween(180, delayMillis = 100)) + scaleIn(tween(240, delayMillis = 100), initialScale = 0.95f))
                        .togetherWith(fadeOut(tween(80)))
                        .using(SizeTransform(clip = true) { _, _ -> spring(dampingRatio = 0.75f, stiffness = 420f) })
                },
                label = "island"
            ) { m ->
                when (m) {
                    IslandMode.COLLAPSED -> Collapsed(pillH, live, focus, media, now, colors, count, locked)
                    IslandMode.NOTIFICATION_PEEK -> Peek(settings, current, colors, slot.w)
                    IslandMode.EXPANDED -> Expanded(settings, current, count, index, tasks, media, focus, events, now, colors)
                }
            }
        }

        // Os olhos ficam por cima e "viajam" entre a pílula, o aviso e o card
        EyesView(
            eyes = settings.eyes,
            width = eyesW,
            height = eyesH,
            reactionTick = tick,
            kind = reaction.kind,
            anim = anim,
            gaze = gaze,
            locked = locked,
            musicPlaying = media?.playing == true && settings.musicEnabled,
            modifier = Modifier.offset(x = eyesX, y = eyesY),
        )
    }
}

// ------------------------------------------------------------------
// Pílula minimizada: olhos + (cronômetro ou música)
// ------------------------------------------------------------------

@Composable
private fun Collapsed(
    h: Dp,
    live: Live,
    focus: FocusState,
    media: MediaInfo?,
    now: Long,
    colors: IslandColors,
    count: Int,
    locked: Boolean,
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
            Live.FOCUS -> Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Timer, null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    focus.label(now), color = if (focus.mode == FocusMode.BREAK) colors.subtle else colors.accent,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace
                )
            }
            Live.MUSIC -> Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Equalizer(colors.accent, playing = media?.playing == true)
                Spacer(Modifier.width(6.dp))
                val art = media?.art
                if (art != null) {
                    Image(art, null, Modifier.size(h - 12.dp).clip(RoundedCornerShape(6.dp)))
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                }
            }
            Live.NONE -> Unit
        }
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
// Aviso rápido: só o nome do contato / evento e o ícone
// ------------------------------------------------------------------

private fun kindIcon(kind: NotifKind): ImageVector? = when (kind) {
    NotifKind.CALENDAR -> Icons.Rounded.CalendarMonth
    NotifKind.TASK -> Icons.Rounded.TaskAlt
    NotifKind.WELLBEING -> Icons.Rounded.LocalDrink
    NotifKind.FOCUS -> Icons.Rounded.Timer
    NotifKind.MUSIC -> Icons.Rounded.MusicNote
    NotifKind.MESSAGE -> null
}

/** Linha de baixo do aviso. Mensagens não mostram o conteúdo. */
private fun subtitleFor(n: IslandNotification): String = when (n.kind) {
    NotifKind.MESSAGE -> if (n.isGroup) "Mensagem no grupo" else n.appName
    NotifKind.MUSIC -> listOf(n.text, n.appName).filter { it.isNotBlank() }.joinToString(" • ")
    else -> n.text
}

@Composable
private fun Peek(settings: IslandSettings, n: IslandNotification?, colors: IslandColors, eyesW: Dp) {
    val h = settings.peekHeightDp.dp
    Row(
        modifier = Modifier
            .width(settings.peekWidthDp.dp)
            .height(h)
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(eyesW))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                n?.displayName ?: "Tudo em dia",
                color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            val sub = n?.let { subtitleFor(it) }.orEmpty()
            if (sub.isNotBlank()) {
                Text(sub, color = colors.subtle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        NotifIcon(n, colors, 26.dp)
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
        ) { Icon(icon, null, tint = colors.accent, modifier = Modifier.size(size * 0.6f)) }
    }
}

// ------------------------------------------------------------------
// Card expandido: aviso, música, foco, agenda
// ------------------------------------------------------------------

@Composable
private fun Expanded(
    settings: IslandSettings,
    n: IslandNotification?,
    count: Int,
    index: Int,
    tasks: List<TaskItem>,
    media: MediaInfo?,
    focus: FocusState,
    events: List<CalEvent>,
    now: Long,
    colors: IslandColors,
) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM • HH:mm", Locale("pt", "BR")) }

    Column(
        Modifier
            .width(settings.expandedWidthDp.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Cabeçalho (os olhos ficam desenhados por cima deste espaço)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(width = 66.dp, height = 42.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(settings.assistantName, color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(dateFmt.format(Date(now)), color = colors.subtle, fontSize = 11.sp)
            }
            if (count > 1) {
                SmallIcon(Icons.Rounded.ChevronLeft, colors) { IslandStateManager.previous() }
                Text("${index + 1}/$count", color = colors.subtle, fontSize = 11.sp)
                SmallIcon(Icons.Rounded.ChevronRight, colors) { IslandStateManager.next() }
            }
        }

        // Aviso atual
        if (n != null) {
            Section(colors) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NotifIcon(n, colors, 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(n.displayName, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val sub = if (n.kind == NotifKind.MESSAGE && settings.showMessageText) n.text else subtitleFor(n)
                        if (sub.isNotBlank()) Text(sub, color = colors.subtle, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val meeting = n.meetingUrl
                    if (n.kind == NotifKind.CALENDAR && meeting != null) {
                        IslandChip(Icons.Rounded.Videocam, "Entrar", colors, primary = true) {
                            NotificationActions.joinMeeting(context, meeting)
                        }
                    }
                    IslandChip(Icons.AutoMirrored.Rounded.OpenInNew, "Abrir", colors, primary = meeting == null) {
                        NotificationActions.open(context, n)
                    }
                    if (n.replyAction != null) {
                        IslandChip(Icons.AutoMirrored.Rounded.Reply, "Responder", colors) {
                            NotificationActions.openQuickReply(context, n)
                        }
                    }
                    IslandChip(Icons.Rounded.Close, "Ok", colors) {
                        if (!n.isDemo && n.kind == NotifKind.MESSAGE) IslandNotificationListener.cancel(n.key)
                        IslandStateManager.dismissCurrent()
                    }
                }
            }
        }

        // Música tocando
        if (media != null && settings.musicEnabled) {
            Section(colors) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val art = media.art
                    if (art != null) {
                        Image(art, null, Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)))
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = colors.accent, modifier = Modifier.size(32.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(media.title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(media.artist, media.appName).filter { it.isNotBlank() }.joinToString(" • "),
                            color = colors.subtle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    SmallIcon(Icons.Rounded.SkipPrevious, colors) { MediaState.previous(); IslandStateManager.touch() }
                    SmallIcon(if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, colors) {
                        MediaState.playPause(); IslandStateManager.touch()
                    }
                    SmallIcon(Icons.Rounded.SkipNext, colors) { MediaState.next(); IslandStateManager.touch() }
                }
                if (media.durationMs > 0) {
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(media.currentPosition(now).toFloat() / media.durationMs, colors)
                }
            }
        }

        // Foco
        Section(colors) {
            if (focus.running) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Timer, null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            focus.label(now), color = colors.text, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace
                        )
                        Text(
                            when (focus.mode) {
                                FocusMode.FOCUS -> if (focus.paused) "Foco pausado" else "Foco"
                                FocusMode.BREAK -> "Pausa"
                                FocusMode.STOPWATCH -> if (focus.paused) "Cronômetro pausado" else "Cronômetro"
                            },
                            color = colors.subtle, fontSize = 11.sp
                        )
                    }
                    SmallIcon(if (focus.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, colors) {
                        FocusTimer.toggle(); IslandStateManager.touch()
                    }
                    SmallIcon(Icons.Rounded.Stop, colors) { FocusTimer.stop(); IslandStateManager.touch() }
                }
                if (focus.mode != FocusMode.STOPWATCH) {
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(focus.fraction(now), colors)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Timer, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    Text("Foco", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    IslandChip(null, "${settings.focusMinutes} min", colors, primary = true) {
                        FocusTimer.start(settings.focusMinutes)
                        IslandStateManager.react(AnimKind.HAPPY)
                        IslandStateManager.touch()
                    }
                    IslandChip(null, "Livre", colors) {
                        FocusTimer.startStopwatch()
                        IslandStateManager.touch()
                    }
                }
            }
        }

        // Agenda e tarefas
        val upcoming = events.filter { !it.allDay && it.end > now }.take(2)
        val pending = if (settings.showTasksInIsland) tasks.filterNot { it.done }.take(2) else emptyList()
        if (upcoming.isNotEmpty() || pending.isNotEmpty()) {
            Section(colors) {
                upcoming.forEach { e ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { NotificationActions.openMain(context, "agenda") }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(e.color or 0xFF000000.toInt())))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (e.begin <= now) "agora" else timeFmt.format(Date(e.begin)),
                            color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(44.dp)
                        )
                        Text(e.title, color = colors.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                pending.forEach { task ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Graph.tasks.toggle(task.id)
                                IslandStateManager.react(AnimKind.HAPPY)
                                IslandStateManager.touch()
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (task.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(task.title, color = colors.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IslandChip(Icons.Rounded.Mic, "Falar", colors, Modifier.weight(1f), primary = true) {
                NotificationActions.openAssistant(context, voice = true)
            }
            IslandChip(Icons.Rounded.AutoAwesome, "IA", colors, Modifier.weight(1f)) {
                NotificationActions.openAssistant(context, voice = false)
            }
            IslandChip(Icons.Rounded.CalendarMonth, "Agenda", colors, Modifier.weight(1f)) {
                NotificationActions.openMain(context, "agenda")
            }
            IslandChip(Icons.Rounded.Visibility, "Olhos", colors, Modifier.weight(1f)) {
                NotificationActions.openMain(context, "olhos")
            }
        }
    }
}

@Composable
private fun Section(colors: IslandColors, content: @Composable () -> Unit) {
    Spacer(Modifier.height(10.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.text.copy(alpha = 0.07f))
            .padding(12.dp)
    ) { content() }
}

@Composable
private fun ProgressBar(fraction: Float, colors: IslandColors) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(colors.text.copy(alpha = 0.15f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(colors.accent)
        )
    }
}

@Composable
private fun IslandChip(
    icon: ImageVector?,
    label: String,
    colors: IslandColors,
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SmallIcon(icon: ImageVector, colors: IslandColors, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(20.dp))
    }
}
