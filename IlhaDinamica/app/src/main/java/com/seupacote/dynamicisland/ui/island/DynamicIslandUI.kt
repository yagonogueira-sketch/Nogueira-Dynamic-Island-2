package com.seupacote.dynamicisland.ui.island

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.characters.CUSTOM_CHARACTER_ID
import com.seupacote.dynamicisland.characters.CharacterAvatar
import com.seupacote.dynamicisland.characters.Characters
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandMode
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.TaskItem
import com.seupacote.dynamicisland.service.IslandNotificationListener
import com.seupacote.dynamicisland.service.NotificationActions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Cores derivadas das configurações. */
private data class IslandColors(val bg: Color, val accent: Color, val text: Color, val subtle: Color)

@Composable
fun DynamicIslandUI() {
    val settings by Graph.settings.state.collectAsStateWithLifecycle()
    val mode by IslandStateManager.mode.collectAsStateWithLifecycle()
    val current by IslandStateManager.current.collectAsStateWithLifecycle()
    val active by IslandStateManager.active.collectAsStateWithLifecycle()
    val index by IslandStateManager.index.collectAsStateWithLifecycle()
    val locked by IslandStateManager.isScreenLocked.collectAsStateWithLifecycle()
    val tick by IslandStateManager.reactionTick.collectAsStateWithLifecycle()
    val tasks by Graph.tasks.tasks.collectAsStateWithLifecycle()

    // Regras de visibilidade
    val visible = settings.enabled && when {
        locked -> settings.showOnLockScreen && mode != IslandMode.COLLAPSED && current != null
        settings.hideWhenIdle -> mode != IslandMode.COLLAPSED
        else -> true
    }

    val view = LocalView.current
    LaunchedEffect(tick) {
        if (tick > 0 && settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn(),
        exit = scaleOut(targetScale = 0.4f) + fadeOut(),
    ) {
        IslandSurface(settings, mode, current, active.size, index, locked, tick, tasks)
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
    tick: Int,
    tasks: List<TaskItem>,
) {
    val context = LocalContext.current
    val colors = IslandColors(
        bg = Color(settings.islandColor),
        accent = Color(settings.accentColor),
        text = Color(settings.textColor),
        subtle = Color(settings.textColor).copy(alpha = 0.65f),
    )

    val collapsed = settings.collapsedSizeDp.dp
    val corner by animateDpAsState(
        targetValue = when (mode) {
            IslandMode.COLLAPSED -> collapsed / 2
            IslandMode.NOTIFICATION_PEEK -> settings.peekHeightDp.dp / 2
            IslandMode.EXPANDED -> 34.dp
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "corner"
    )
    val shape = RoundedCornerShape(corner)

    // Brilho da borda que pulsa quando chega notificação
    val glow = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            glow.snapTo(1f)
            glow.animateTo(0.25f, tween(1400))
        }
    }
    val borderAlpha = if (settings.outlineGlow && (mode != IslandMode.COLLAPSED || count > 0)) glow.value.coerceAtLeast(0.2f) else 0f

    Box(
        modifier = Modifier
            .padding(4.dp)
            .border(1.dp, colors.accent.copy(alpha = borderAlpha), shape)
            .clip(shape)
            .background(colors.bg)
            .pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        when {
                            drag < -40f -> IslandStateManager.collapse()     // deslizar p/ cima: recolhe
                            drag > 40f -> IslandStateManager.expand()        // deslizar p/ baixo: expande
                        }
                    },
                    onVerticalDrag = { change, dy -> change.consume(); drag += dy }
                )
            }
            .combinedClickable(
                onClick = {
                    when (mode) {
                        IslandMode.EXPANDED -> IslandStateManager.collapse()
                        else -> IslandStateManager.expand()
                    }
                },
                onLongClick = { if (!locked) NotificationActions.openMain(context, "estilo") }
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(tween(200, delayMillis = 80)) + scaleIn(tween(260, delayMillis = 60), initialScale = 0.9f))
                    .togetherWith(fadeOut(tween(90)))
                    .using(
                        SizeTransform(clip = true) { _, _ ->
                            spring(dampingRatio = 0.72f, stiffness = 420f)
                        }
                    )
            },
            label = "island"
        ) { m ->
            when (m) {
                IslandMode.COLLAPSED -> Collapsed(settings, collapsed, count, tick, colors)
                IslandMode.NOTIFICATION_PEEK -> Peek(settings, current, locked, tick, colors)
                IslandMode.EXPANDED -> Expanded(settings, current, count, index, locked, tick, tasks, colors)
            }
        }
    }
}

@Composable
private fun Collapsed(settings: IslandSettings, size: Dp, count: Int, tick: Int, colors: IslandColors) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        CharacterAvatar(settings, size * 0.78f, tick)
        if (count > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
        }
    }
}

private fun displayTexts(n: IslandNotification?, locked: Boolean, s: IslandSettings): Pair<String, String> {
    if (n == null) return "Nova mensagem" to ""
    return if (locked && s.hideContentOnLock) "Nova notificação" to n.appName else n.title to n.text
}

@Composable
private fun Peek(settings: IslandSettings, n: IslandNotification?, locked: Boolean, tick: Int, colors: IslandColors) {
    val (title, text) = displayTexts(n, locked, settings)
    val h = settings.peekHeightDp.dp
    Row(
        modifier = Modifier
            .width(settings.peekWidthDp.dp)
            .height(h)
            .padding(start = 8.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IslandAvatar(settings, n, h - 14.dp, tick)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (text.isNotEmpty()) {
                Text(text, color = colors.subtle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        n?.appIcon?.let {
            Spacer(Modifier.width(8.dp))
            Image(it, contentDescription = n.appName, modifier = Modifier.size(22.dp).clip(CircleShape))
        }
    }
}

@Composable
private fun Expanded(
    settings: IslandSettings,
    n: IslandNotification?,
    count: Int,
    index: Int,
    locked: Boolean,
    tick: Int,
    tasks: List<TaskItem>,
    colors: IslandColors,
) {
    val context = LocalContext.current
    val name = if (settings.characterId == CUSTOM_CHARACTER_ID) settings.customCharacterName
    else Characters.byId(settings.characterId).name
    val (title, text) = displayTexts(n, locked, settings)
    val time = remember(n?.postedAt) {
        n?.postedAt?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) }
    }

    Column(
        Modifier
            .width(settings.expandedWidthDp.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Cabeçalho
        Row(verticalAlignment = Alignment.CenterVertically) {
            IslandAvatar(settings, n, 44.dp, tick)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    if (n != null) listOfNotNull(n.appName, time).joinToString(" • ") else "Tudo tranquilo por aqui",
                    color = colors.subtle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (count > 1) {
                SmallIcon(Icons.Rounded.ChevronLeft, colors) { IslandStateManager.previous() }
                Text("${index + 1}/$count", color = colors.subtle, fontSize = 11.sp)
                SmallIcon(Icons.Rounded.ChevronRight, colors) { IslandStateManager.next() }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (n != null) {
            Row(verticalAlignment = Alignment.Top) {
                n.appIcon?.let {
                    Image(it, contentDescription = null, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (text.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(text, color = colors.subtle, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandChip(Icons.Rounded.OpenInNew, "Abrir", colors, primary = true) {
                    NotificationActions.open(context, n)
                }
                if (n.replyAction != null && !locked) {
                    IslandChip(Icons.AutoMirrored.Rounded.Reply, "Responder", colors) {
                        NotificationActions.openQuickReply(context, n)
                    }
                }
                IslandChip(Icons.Rounded.Close, "Dispensar", colors) {
                    if (!n.isDemo) IslandNotificationListener.cancel(n.key)
                    IslandStateManager.dismissCurrent()
                }
            }
        } else {
            Text("Nenhuma notificação nova", color = colors.subtle, fontSize = 13.sp)
        }

        if (!locked && settings.showTasksInIsland) {
            val pending = tasks.filterNot { it.done }
            Spacer(Modifier.height(14.dp))
            Text(
                "TAREFAS • ${pending.size} pendente${if (pending.size == 1) "" else "s"}",
                color = colors.subtle, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            if (pending.isEmpty()) {
                Text("Nada pendente. Missão cumprida! 🎉", color = colors.subtle, fontSize = 12.sp)
            } else {
                pending.take(3).forEach { task ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                Graph.tasks.toggle(task.id)
                                IslandStateManager.poke()
                                IslandStateManager.touch()
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (task.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(task.title, color = colors.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (!locked) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandChip(Icons.Rounded.AutoAwesome, settings.aiProvider.label, colors, Modifier.weight(1f)) {
                    NotificationActions.openMain(context, "ia")
                }
                IslandChip(Icons.Rounded.Checklist, "Tarefas", colors, Modifier.weight(1f)) {
                    NotificationActions.openMain(context, "tarefas")
                }
                IslandChip(Icons.Rounded.Palette, "Estilo", colors, Modifier.weight(1f)) {
                    NotificationActions.openMain(context, "estilo")
                }
            }
        }
    }
}

/** true quando a notificação deve mostrar a equipe de 3 personagens. */
private fun useTeam(settings: IslandSettings, n: IslandNotification?): Boolean =
    settings.groupModeEnabled && n?.isGroup == true && settings.groupCharacterIds.isNotEmpty()

/**
 * Avatar da ilha: um personagem, ou a equipe de 3 (lado a lado, descendo um após o outra)
 * quando a mensagem vem de um grupo do WhatsApp.
 */
@Composable
private fun IslandAvatar(settings: IslandSettings, n: IslandNotification?, size: Dp, tick: Int) {
    if (!useTeam(settings, n)) {
        CharacterAvatar(settings, size, tick)
        return
    }
    val ids = settings.groupCharacterIds.take(3)
    val each = size * 0.8f
    val step = each * 0.78f
    Box(contentAlignment = Alignment.CenterStart) {
        ids.forEachIndexed { i, id ->
            CharacterAvatar(
                settings, each, tick,
                modifier = Modifier.padding(start = step * i),
                characterIdOverride = id,
                reactionDelayMs = i * 220L,
            )
        }
    }
}

@Composable
private fun IslandChip(
    icon: ImageVector,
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
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SmallIcon(icon: ImageVector, colors: IslandColors, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
    }
}
