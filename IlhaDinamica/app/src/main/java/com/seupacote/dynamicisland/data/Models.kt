package com.seupacote.dynamicisland.data

import android.app.Notification
import android.app.PendingIntent
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

/** Notificação já "traduzida" para a ilha. Não é serializada (vive só em memória). */
data class IslandNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val appIcon: ImageBitmap? = null,
    val contentIntent: PendingIntent? = null,
    val replyAction: Notification.Action? = null,
    val isDemo: Boolean = false,
    /** true para mensagens de grupo (ex.: grupos do WhatsApp). */
    val isGroup: Boolean = false,
    /** Nome mostrado na ilha: contato, ou "Remetente • Grupo". */
    val displayName: String = title,
)

/** Tipo de animação do personagem. */
enum class AnimKind {
    SIGNATURE,  // animação característica (mensagem de contato / outras notificações)
    GROUP,      // mensagem de grupo: clones saem do círculo e voltam
    TAP,        // toque na ilha
    SURPRISED,  // reação: surpreso
    ANGRY,      // reação: bravo
}

data class AvatarEvent(val tick: Int = 0, val kind: AnimKind = AnimKind.SIGNATURE)

@Serializable
enum class AppFilterMode(val label: String) { ALL("Todos os apps"), SELECTED("Só os que eu escolher") }

enum class IslandMode {
    COLLAPSED,          // Bolinha redonda com o personagem
    NOTIFICATION_PEEK,  // Pílula com a mensagem rápida
    EXPANDED            // Card completo: notificação, tarefas, IA
}

@Serializable
enum class Reaction(val label: String) {
    BOUNCE("Pulinho"),
    SPIN("Giro"),
    SHAKE("Tremidinha"),
    PULSE("Pulsar"),
    FLIP("Cambalhota"),
    FLOAT("Flutuar"),
    SQUASH("Gelatina"),
    WOBBLE("Balançar"),
    DESCEND("Descer na teia"),
}

@Serializable
enum class IslandPosition(val label: String) { LEFT("Esquerda"), CENTER("Centro"), RIGHT("Direita") }

@Serializable
enum class AiProvider(val label: String) { GEMINI("Gemini"), CLAUDE("Claude") }

@Serializable
enum class CustomCharacterType { IMAGE, LOTTIE }

@Serializable
data class IslandSettings(
    // Geral
    val enabled: Boolean = true,
    val hideWhenIdle: Boolean = false,
    val haptics: Boolean = true,

    // Personagem
    /** "avatar" = avatar 3D criado no app; "custom" = imagem/Lottie importada. */
    val characterId: String = "avatar",
    val avatar: AvatarConfig = AvatarConfig(),
    val avatarName: String = "Meu avatar",
    val customCharacterPath: String? = null,
    val customCharacterType: CustomCharacterType? = null,
    val customCharacterName: String = "Meu personagem",
    val customReaction: Reaction = Reaction.BOUNCE,
    val customPersona: String = "",

    // Aparência
    val islandColor: Long = 0xFF000000,
    val accentColor: Long = 0xFF00E5FF,
    val textColor: Long = 0xFFFFFFFF,
    val collapsedSizeDp: Int = 40,
    val peekWidthDp: Int = 300,
    val peekHeightDp: Int = 56,
    val expandedWidthDp: Int = 360,
    val position: IslandPosition = IslandPosition.CENTER,
    val belowStatusBar: Boolean = true,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 6,
    val outlineGlow: Boolean = true,

    // Tempo
    val peekDurationSec: Int = 4,
    val expandedTimeoutSec: Int = 12,

    // Notificações
    val showOnLockScreen: Boolean = true,
    val hideContentOnLock: Boolean = true,
    val ignoreOngoing: Boolean = true,
    val ignoreSilent: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val showTasksInIsland: Boolean = true,

    val showMessageText: Boolean = false,
    val appFilterMode: AppFilterMode = AppFilterMode.ALL,
    val allowedApps: Set<String> = emptySet(),

    // Reações ao que você está fazendo
    val ambientReactions: Boolean = true,
    val shakeReaction: Boolean = true,

    // IA
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val geminiKey: String = "",
    val geminiModel: String = "gemini-3.8-flash",
    val claudeKey: String = "",
    val claudeModel: String = "claude-sonnet-5-5",
    val useCharacterPersona: Boolean = true,
)

@Serializable
enum class TaskPriority(val label: String) { LOW("Baixa"), NORMAL("Normal"), HIGH("Alta") }

@Serializable
data class TaskItem(
    val id: Long,
    val title: String,
    val notes: String = "",
    val done: Boolean = false,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val createdAt: Long = System.currentTimeMillis(),
)

data class ChatMessage(val fromUser: Boolean, val text: String, val isError: Boolean = false)
