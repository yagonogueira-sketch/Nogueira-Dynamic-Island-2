package com.seupacote.dynamicisland.ui.island

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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
import com.seupacote.dynamicisland.characters.CharacterAvatar
import com.seupacote.dynamicisland.characters.Characters
import com.seupacote.dynamicisland.characters.InteractionGeometry
import com.seupacote.dynamicisland.characters.InteractionLayer
import com.seupacote.dynamicisland.characters.InteractionTargets
import com.seupacote.dynamicisland.characters.NotifFx
import com.seupacote.dynamicisland.characters.notificationFx
import com.seupacote.dynamicisland.characters.rememberAvatarAnim
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.AvatarEvent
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

/**
 * Margem transparente em volta da ilha, para o personagem poder sair do círculo e voltar.
 * O IslandWindowController compensa essa margem na posição da janela.
 */
object IslandLayout {
    const val OVERFLOW_DP = 20
    const val OVERFLOW_BOTTOM_DP = 36
}

/** Lembra a última animação tocada, para não repetir quando a ilha reaparece. */
private object IslandAnimMemory {
    var lastTick = 0
}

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
    val reaction by IslandStateManager.reaction.collectAsStateWithLifecycle()
    val tasks by Graph.tasks.tasks.collectAsStateWithLifecycle()

    // Regras de visibilidade
    val visible = settings.enabled && when {
        locked -> settings.showOnLockScreen && mode != IslandMode.COLLAPSED && current != null
        settings.hideWhenIdle -> mode != IslandMode.COLLAPSED
        else -> true
    }

    val view = LocalView.current
    LaunchedEffect(reaction.tick) {
        if (reaction.tick > 0 && settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn(),
        exit = scaleOut(targetScale = 0.4f) + fadeOut(),
    ) {
        IslandSurface(settings, mode, current, active.size, index, locked, reaction, tasks)
    }
}

/** Tamanho e posição do personagem em cada modo (ele "viaja" suavemente entre eles). */
private data class AvatarSlot(val size: Dp, val x: Dp, val y: Dp)

private fun slotFor(mode: IslandMode, s: IslandSettings): AvatarSlot {
    val collapsed = s.collapsedSizeDp.dp
    return when (mode) {
        IslandMode.COLLAPSED -> {
            val size = collapsed * 0.78f
            AvatarSlot(size, (collapsed - size) / 2, (collapsed - size) / 2)
        }
        IslandMode.NOTIFICATION_PEEK -> AvatarSlot(s.peekHeightDp.dp - 14.dp, 8.dp, 7.dp)
        IslandMode.EXPANDED -> AvatarSlot(44.dp, 16.dp, 14.dp)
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
) {
    val context = LocalContext.current
    val colors = IslandColors(
        bg = Color(settings.islandColor),
        accent = Color(settings.accentColor),
        text = Color(settings.textColor),
        subtle = Color(settings.textColor).copy(alpha = 0.65f),
    )
    val tick = reaction.tick

    val collapsed = settings.collapsedSizeDp.dp
    val bouncy = spring<Dp>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    val corner by animateDpAsState(
        targetValue = when (mode) {
            IslandMode.COLLAPSED -> collapsed / 2
            IslandMode.NOTIFICATION_PEEK -> settings.peekHeightDp.dp / 2
            IslandMode.EXPANDED -> 34.dp
        },
        animationSpec = bouncy, label = "corner"
    )
    val shape = RoundedCornerShape(corner)

    val density = LocalDensity.current
    val isCustom = Characters.isCustom(settings)
    val move = if (isCustom) null else settings.avatar.move
    val anim = rememberAvatarAnim(
        tick = tick,
        kind = reaction.kind,
        shouldPlay = { it > IslandAnimMemory.lastTick },
        onPlay = { IslandAnimMemory.lastTick = it },
    )

    val slot = slotFor(mode, settings)
    val avatarSize by animateDpAsState(slot.size, bouncy, label = "avSize")
    val avatarX by animateDpAsState(slot.x, bouncy, label = "avX")
    val avatarY by animateDpAsState(slot.y, bouncy, label = "avY")
    // No círculo mostra o rosto em close; na pílula e no card, do busto para cima
    val headZoom by animateFloatAsState(
        targetValue = if (mode == IslandMode.COLLAPSED) 1f else 0.6f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "zoom"
    )

    // Brilho da borda que pulsa quando chega notificação
    val glow = remember { Animatable(0f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            glow.snapTo(1f)
            glow.animateTo(0.25f, tween(1400))
        }
    }
    val borderAlpha = if (settings.outlineGlow && (mode != IslandMode.COLLAPSED || count > 0)) glow.value.coerceAtLeast(0.2f) else 0f

    // Onde estão o personagem e a notificação (para as interações)
    val geometry: () -> InteractionGeometry? = {
        with(density) {
            val sPx = avatarSize.toPx()
            val center = Offset(avatarX.toPx() + sPx / 2f, avatarY.toPx() + sPx / 2f)
            when (mode) {
                IslandMode.NOTIFICATION_PEEK -> {
                    val w = settings.peekWidthDp.dp.toPx()
                    val h = settings.peekHeightDp.dp.toPx()
                    InteractionGeometry(
                        avatarCenter = center, avatarSize = sPx,
                        icon = Offset(w - 26.dp.toPx(), h / 2f),
                        content = Rect(8.dp.toPx() + h - 14.dp.toPx() + 10.dp.toPx(), 0f, w - 14.dp.toPx(), h)
                    )
                }
                IslandMode.EXPANDED -> {
                    val w = settings.expandedWidthDp.dp.toPx()
                    InteractionGeometry(
                        avatarCenter = center, avatarSize = sPx,
                        icon = Offset(w - 29.dp.toPx(), 36.dp.toPx()),
                        content = Rect(70.dp.toPx(), 14.dp.toPx(), w - 16.dp.toPx(), 58.dp.toPx())
                    )
                }
                IslandMode.COLLAPSED -> null
            }
        }
    }
    val fx: () -> NotifFx = {
        notificationFx(
            move, anim.kind, anim.progress.value,
            density.density, with(density) { avatarSize.toPx() }
        )
    }

    // Toques muito rápidos e repetidos deixam o personagem bravo
    val taps = remember { ArrayDeque<Long>() }

    Box(
        Modifier.padding(
            start = IslandLayout.OVERFLOW_DP.dp,
            end = IslandLayout.OVERFLOW_DP.dp,
            top = IslandLayout.OVERFLOW_DP.dp,
            bottom = IslandLayout.OVERFLOW_BOTTOM_DP.dp
        )
    ) {
        // Corpo da ilha
        Box(
            modifier = Modifier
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
                        val now = System.currentTimeMillis()
                        taps.addLast(now)
                        while (taps.isNotEmpty() && now - taps.first() > 1500L) taps.removeFirst()
                        if (taps.size >= 4 && settings.ambientReactions) {
                            taps.clear()
                            IslandStateManager.react(AnimKind.ANGRY)
                        } else when (mode) {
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
                    // A saída termina antes da entrada começar: nunca aparecem dois conteúdos ao mesmo tempo
                    (fadeIn(tween(180, delayMillis = 100)) + scaleIn(tween(240, delayMillis = 100), initialScale = 0.94f))
                        .togetherWith(fadeOut(tween(80)))
                        .using(
                            SizeTransform(clip = true) { _, _ ->
                                spring(dampingRatio = 0.72f, stiffness = 420f)
                            }
                        )
                },
                label = "island"
            ) { m ->
                when (m) {
                    IslandMode.COLLAPSED -> Collapsed(collapsed, count, colors)
                    IslandMode.NOTIFICATION_PEEK -> Peek(settings, current, locked, colors, fx)
                    IslandMode.EXPANDED -> Expanded(settings, current, count, index, locked, tasks, colors, fx)
                }
            }
        }

        // Personagem por cima, sem recorte: pode sair do círculo e voltar
        CharacterAvatar(
            settings = settings,
            size = avatarSize,
            reactionTick = tick,
            kind = reaction.kind,
            anim = anim,
            headZoom = { headZoom },
            targets = {
                geometry()?.let { g -> InteractionTargets(g.icon - g.avatarCenter, g.content.center - g.avatarCenter) }
            },
            modifier = Modifier.offset(x = avatarX, y = avatarY),
        )

        // Efeitos que vão até a notificação (shuriken, portal, pergaminho, tiros...)
        InteractionLayer(
            move = move,
            anim = anim,
            geometry = geometry,
            modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
private fun Collapsed(size: Dp, count: Int, colors: IslandColors) {
    Box(Modifier.size(size)) {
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

/** Nome mostrado: na tela bloqueada (com privacidade ligada) só o app. */
private fun nameFor(n: IslandNotification?, locked: Boolean, s: IslandSettings): String = when {
    n == null -> "Nova mensagem"
    locked && s.hideContentOnLock -> n.appName
    else -> n.displayName
}

/** A pílula mostra só o nome do contato e o ícone do app, nunca o texto da mensagem. */
@Composable
private fun Peek(settings: IslandSettings, n: IslandNotification?, locked: Boolean, colors: IslandColors, fx: () -> NotifFx) {
    val h = settings.peekHeightDp.dp
    Row(
        modifier = Modifier
            .width(settings.peekWidthDp.dp)
            .height(h)
            .padding(start = 8.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(h - 14.dp))
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier.weight(1f).notificationFx(fx),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                nameFor(n, locked, settings),
                modifier = Modifier.weight(1f),
                color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(24.dp).iconFx(fx)) {
                n?.appIcon?.let {
                    Image(it, contentDescription = n.appName, modifier = Modifier.size(24.dp).clip(CircleShape))
                }
            }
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
    tasks: List<TaskItem>,
    colors: IslandColors,
    fx: () -> NotifFx,
) {
    val context = LocalContext.current
    val characterName = Characters.nameOf(settings)
    val time = remember(n?.postedAt) {
        n?.postedAt?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it)) }
    }
    val showText = settings.showMessageText && !(locked && settings.hideContentOnLock)

    Column(
        Modifier
            .width(settings.expandedWidthDp.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Cabeçalho (o personagem fica desenhado por cima deste espaço)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).notificationFx(fx)) {
                Text(
                    if (n != null) nameFor(n, locked, settings) else characterName,
                    color = if (n != null) colors.text else colors.accent,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (n != null) listOfNotNull(n.appName, time).joinToString(" • ") else "Tudo tranquilo por aqui",
                    color = colors.subtle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            n?.appIcon?.let {
                Image(it, contentDescription = null, modifier = Modifier.size(26.dp).iconFx(fx).clip(RoundedCornerShape(8.dp)))
            }
            if (count > 1) {
                SmallIcon(Icons.Rounded.ChevronLeft, colors) { IslandStateManager.previous() }
                Text("${index + 1}/$count", color = colors.subtle, fontSize = 11.sp)
                SmallIcon(Icons.Rounded.ChevronRight, colors) { IslandStateManager.next() }
            }
        }

        if (n != null) {
            if (showText && n.text.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(n.text, color = colors.subtle, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandChip(Icons.AutoMirrored.Rounded.OpenInNew, "Abrir", colors, primary = true) {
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
                                IslandStateManager.react(AnimKind.SURPRISED)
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

/** Aplica na notificação o efeito da animação do personagem (aparecer, sumir, abrir do centro...). */
private fun Modifier.notificationFx(fx: () -> NotifFx): Modifier = this
    .graphicsLayer {
        val f = fx()
        alpha = f.contentAlpha.coerceIn(0f, 1f)
        scaleX = f.contentScale
        scaleY = f.contentScale
        translationX = f.contentDx
        translationY = f.contentDy
    }
    .drawWithContent {
        val r = fx().reveal
        if (r >= 1f) {
            drawContent()
        } else if (r > 0f) {
            clipRect(left = size.width * (0.5f - r / 2f), right = size.width * (0.5f + r / 2f)) {
                this@drawWithContent.drawContent()
            }
        }
    }

/** Efeito no ícone do app (tremer, ser segurado, ficar entortado pelo soco). */
private fun Modifier.iconFx(fx: () -> NotifFx): Modifier = this.graphicsLayer {
    val f = fx()
    rotationZ = f.iconRot
    scaleX = f.iconScaleX
    scaleY = f.iconScaleY
    translationX = f.iconDx
    translationY = f.iconDy
}
