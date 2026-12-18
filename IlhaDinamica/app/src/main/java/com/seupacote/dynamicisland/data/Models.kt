package com.seupacote.dynamicisland.data

import android.app.Notification
import android.app.PendingIntent
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable

/** De onde veio o aviso mostrado na ilha. */
enum class NotifKind { MESSAGE, CALENDAR, TASK, WELLBEING, FOCUS, MUSIC, SEARCH, DOWNLOAD, CLOCK }

/** Aviso já "traduzido" para a ilha. Não é serializado (vive só em memória). */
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
    val kind: NotifKind = NotifKind.MESSAGE,
    /** Evento da agenda (para abrir no calendário). */
    val eventId: Long? = null,
    val eventBegin: Long? = null,
    /** Link da reunião (Meet, Zoom, Teams), se houver. */
    val meetingUrl: String? = null,
)

/** Animações dos olhos. */
enum class AnimKind {
    MESSAGE,     // chegou mensagem: a íris gira rápido e volta a girar devagar
    GROUP,       // mensagem de grupo
    ALERT,       // evento da agenda: arregala e olha para o aviso
    TAP,         // toque na ilha: piscadinha dupla
    SURPRISED,   // surpreso
    ANGRY,       // bravo (senha errada, chacoalhar, muitos toques)
    HAPPY,       // olhos fechados sorrindo (senha certa)
    WINK_RIGHT,  // pisca o olho direito (desbloqueou)
    SLEEPY,      // sonolento (madrugada, bateria fraca)
    DIZZY,       // tonto (chacoalhou o celular)
    LOOK_AROUND, // olha para os lados (hora de se mexer)
    SICK,        // enjoado (o celular se mexeu demais por um tempo)
}

data class AvatarEvent(val tick: Int = 0, val kind: AnimKind = AnimKind.MESSAGE)

@Serializable
enum class AppFilterMode(val label: String) { ALL("Todos os apps"), SELECTED("Só os que eu escolher") }

enum class IslandMode {
    COLLAPSED,          // Pílula com os olhos (e timer/música, se ativos)
    NOTIFICATION_PEEK,  // Pílula com o aviso rápido
    EXPANDED            // Card completo: aviso, música, foco, agenda
}

@Serializable
enum class IslandPosition(val label: String) { LEFT("Esquerda"), CENTER("Centro"), RIGHT("Direita") }

@Serializable
enum class AiProvider(val label: String) { GEMINI("Gemini"), CLAUDE("Claude") }

/** Estilo da íris. Os que giram aceleram quando chega mensagem. */
@Serializable
enum class EyeStyle(val label: String, val rotates: Boolean) {
    ROBOT("Robô", false),
    CLASSIC("Clássico", false),
    CAT("Felino", false),
    SPIRAL("Espiral", true),
    PETALS("Pétalas", true),
    GALAXY("Galáxia", true),
    CRYSTAL("Cristal", true),
    CUSTOM("Minha imagem", true),
    /** Olhos com pálpebras e sobrancelhas que mudam de expressão sozinhos. */
    EXPRESSIVE("Expressivo", false),
}

/** Fundo da ilha: cor sólida ou vidro (transparente, fosco). */
@Serializable
enum class IslandBackground(val label: String) {
    SOLID("Cor sólida"), GLASS("Vidro escuro"), GLASS_LIGHT("Vidro claro"),
}

/** Fantasia/chapéu da ilha. hat = chapéu (à noite vira gorro de pijama), corner = enfeite de canto, wear = desenhado nos olhos. */
@Serializable
enum class Costume(val label: String, val hat: Boolean, val corner: Boolean, val wear: Boolean) {
    NONE("Nenhuma", false, false, false),
    PAJAMA("Gorro de pijama", true, false, true),
    EASTER("Orelhas de coelho (Páscoa)", true, false, true),
    CARNIVAL("Máscara de Carnaval", false, true, false),
    SAO_JOAO("Chapéu de palha (São João)", true, false, true),
    HALLOWEEN("Abóbora e fantasmas (Halloween)", false, true, false),
    SANTA("Gorro de Natal vermelho", true, false, true),
    GREEN_HAT("Gorro verde (Natal)", true, false, true),
    NEW_YEAR("Gravatinha borboleta (Ano Novo)", false, false, true),
}

/** Como escolher a fantasia: pela data (feriados) ou fixa. */
@Serializable
enum class CostumePick(val label: String) {
    AUTO("Pela data"), OFF("Nenhuma"), EASTER("Páscoa"), CARNIVAL("Carnaval"),
    SAO_JOAO("São João"), HALLOWEEN("Halloween"), CHRISTMAS("Natal"), NEW_YEAR("Ano Novo"),
}

/** Tamanho da ilha: se adapta sozinho, ou otimizado para celular ou tablet. */
@Serializable
enum class DeviceType(val label: String) { AUTO("Automático"), PHONE("Celular"), TABLET("Tablet") }

@Serializable
enum class ChristmasStyle(val label: String) { SANTA("Gorro vermelho"), GREEN_HAT("Gorro verde") }

@Serializable
enum class EyeShape(val label: String) { ROUND("Redondo"), ALMOND("Amêndoa"), WIDE("Largo") }

@Serializable
data class EyeSettings(
    val style: EyeStyle = EyeStyle.ROBOT,
    val shape: EyeShape = EyeShape.ROUND,
    val irisColor: Long = 0xFF4CF0B0,
    val accentColor: Long = 0xFFE9FFF6,
    /** true = fundo do olho escuro com íris brilhante; false = branco clássico. */
    val darkSclera: Boolean = true,
    val glow: Boolean = true,
    /** Voltas por minuto do giro lento. */
    val spinRpm: Int = 6,
    val blink: Boolean = true,
    /** Os olhos seguem a inclinação do celular. */
    val followMotion: Boolean = true,
    val customIrisPath: String? = null,
    /** (v2.6) modelo único de óculos — convertido para armação + lente. */
    val glasses: GlassesStyle = GlassesStyle.NONE,
    /** Cor da armação (0 = cor padrão da armação). */
    val glassesColor: Long = 0,
    /** Óculos: armação, lente e tamanho (%) — se mexem junto com os olhos. */
    val glassesFrame: GlassesFrame = GlassesFrame.NONE,
    val glassesLens: GlassesLens = GlassesLens.CLEAR,
    val glassesSize: Int = 100,
)

/** Armações dos óculos. */
@Serializable
enum class GlassesFrame(val label: String, val thin: Boolean) {
    NONE("Sem óculos", false),
    ROUND("Redonda grossa", false),
    ROUND_THIN("Redonda fina", true),
    BIG_ROUND("Redonda grande", false),
    CLASSIC("Clássica", false),
    SQUARE("Quadrada grossa", false),
    RECT_THIN("Retangular fina", true),
    CAT_EYE("Gatinho", false),
    AVIATOR("Aviador", true),
}

/** Lentes dos óculos. dark = lente escura (de sol / espelhada). */
@Serializable
enum class GlassesLens(val label: String, val tint: Long, val dark: Boolean) {
    CLEAR("Transparente", 0x1AE3F2FD, false),
    SUN("De sol", 0xD01C1D20, true),
    LILAC("Lilás", 0x709575CD, false),
    PINK("Rosa", 0x70F48FB1, false),
    YELLOW("Amarelo", 0x70FFD54F, false),
    BLUE("Azul", 0x707986CB, false),
    MIRROR("Espelhada", 0xC0454A52, true),
}

/** Modelos de óculos. sun = lente escura de sol. */
@Serializable
enum class GlassesStyle(val label: String, val sun: Boolean) {
    NONE("Sem óculos", false),
    READING("Leitura transparente", false),
    ROUND_BLUE("Redondo lente azul", false),
    CLASSIC_LILAC("Clássico lente lilás", false),
    ROUND_DARK("Redondo de sol", true),
    MIRROR("Redondo espelhado", true),
    SLIM_SUN("Retangular fino de sol", true),
    AVIATOR("Aviador de sol", true),
}

@Serializable
enum class FocusPreset(val minutes: Int) { SHORT(15), POMODORO(25), DEEP(45), HOUR(60) }

@Serializable
data class IslandSettings(
    // Geral
    val enabled: Boolean = true,
    val hideWhenIdle: Boolean = false,
    val haptics: Boolean = true,

    // Olhos
    val eyes: EyeSettings = EyeSettings(),

    // Aparência da ilha
    val islandColor: Long = 0xFF000000,
    val accentColor: Long = 0xFF4CF0B0,
    val textColor: Long = 0xFFFFFFFF,
    /** Altura da pílula minimizada (a largura é ~2x, para caber os dois olhos). */
    val collapsedSizeDp: Int = 34,
    val peekWidthDp: Int = 250,
    val peekHeightDp: Int = 58,
    val expandedWidthDp: Int = 320,
    /** Ajusta o tamanho da ilha à tela (celular, tablet, dobrável). */
    val autoScale: Boolean = true,
    val position: IslandPosition = IslandPosition.CENTER,
    val belowStatusBar: Boolean = true,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 6,
    val outlineGlow: Boolean = true,

    // Tempo
    val peekDurationSec: Int = 5,
    val expandedTimeoutSec: Int = 15,

    // Tela bloqueada
    /** Mostra os olhos na tela bloqueada (sem nenhuma notificação). */
    val lockScreenEyes: Boolean = true,
    /** Reage à senha certa/errada (requer ativar o administrador do app). */
    val passwordReactions: Boolean = true,

    // Notificações
    val ignoreOngoing: Boolean = true,
    val ignoreSilent: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val showMessageText: Boolean = false,
    val appFilterMode: AppFilterMode = AppFilterMode.SELECTED,
    val allowedApps: Set<String> = setOf("com.whatsapp", "com.whatsapp.w4b"),

    // Agenda
    val calendarEnabled: Boolean = true,
    val calendarLeadMin: Int = 10,
    /** Agendas escolhidas (vazio = todas as visíveis). */
    val calendarIds: Set<Long> = emptySet(),
    val dailySummary: Boolean = true,
    val showTasksInIsland: Boolean = true,

    // Foco e bem-estar
    val wellbeingEnabled: Boolean = true,
    val stillMinutes: Int = 40,
    val waterReminder: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,

    // Música e vídeo
    val musicEnabled: Boolean = true,
    val musicAnyPlayer: Boolean = true,
    val musicNotes: Boolean = true,
    val watchVideos: Boolean = true,

    // Foco
    val focusRedEyes: Boolean = true,
    /** Avisa quando você abre um app que distrai durante o foco. */
    val focusGuard: Boolean = true,

    // Downloads
    val downloadProgress: Boolean = true,
    val matrixEffect: Boolean = true,

    // Pesquisa do texto selecionado
    val selectionSearch: Boolean = true,

    // Reações ao que você está fazendo
    val ambientReactions: Boolean = true,
    val shakeReaction: Boolean = true,
    /** Muito movimento por alguns segundos (carro, ônibus, chacoalhar) → olhos enjoados. */
    val motionSickness: Boolean = true,

    // IA
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val geminiKey: String = "",
    val geminiModel: String = "gemini-3.8-flash",
    val claudeKey: String = "",
    val claudeModel: String = "claude-sonnet-5-5",
    val assistantName: String = "Ilha",
    // Fundo da ilha
    val islandBackground: IslandBackground = IslandBackground.SOLID,
    /** Vidro: quanto o fundo fica desfocado com o card aberto (0–100%). */
    val glassBlurPercent: Int = 60,
    /** Borda do card aberto. */
    val cardBorder: Boolean = true,
    val cardBorderColor: Long = 0xFF4CF0B0,
    val cardBorderWidthDp: Int = 2,
    /** Imagem escolhida para o fundo da ilha (cópia na pasta do app). */
    val islandBgPath: String? = null,
    val islandBgAlpha: Float = 0.55f,
    /** Raios caindo no fundo enquanto carrega. */
    val chargingEffect: Boolean = true,

    // Horário
    /** À noite os olhos ficam sonolentos; usar muito o celular de madrugada deixa estressado. */
    val nightMood: Boolean = true,
    val nightStartHour: Int = 21,
    val nightEndHour: Int = 7,
    /** Gorro de pijama à noite. */
    val pajamaHat: Boolean = true,

    // Aparelho
    val deviceType: DeviceType = DeviceType.AUTO,

    // Clima
    val weatherEnabled: Boolean = true,
    /** Cidade para o clima quando não há permissão de localização (ex.: "São Paulo"). */
    val weatherCity: String = "",

    // Ligações, navegação, hora cheia, bateria e leitura facial
    val callReactions: Boolean = true,
    val navigationEnabled: Boolean = true,
    val hourChime: Boolean = true,
    val lowBatterySleepy: Boolean = true,
    val faceScanEyes: Boolean = true,
    /** Alerta vermelho quando o aparelho está muito quente, sem memória ou travando. */
    val deviceAlerts: Boolean = true,

    // Relógio do celular: alarmes, timer e cronômetro aparecem na ilha
    val clockAlerts: Boolean = true,
    /** "BOM DIA / BOA TARDE / BOA NOITE" na primeira vez que desbloqueia em cada período. */
    val greetings: Boolean = true,

    // Fantasias de feriado
    val costumePick: CostumePick = CostumePick.AUTO,
    val christmasStyle: ChristmasStyle = ChristmasStyle.SANTA,

    /** Versão das configurações salvas (para migrar padrões antigos). */
    val settingsVersion: Int = 0,
    /** A IA responde em voz alta. */
    val voiceReplies: Boolean = true,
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
    /** Horário do lembrete em minutos desde 00:00 (null = sem horário). */
    val timeMinutes: Int? = null,
    /** Tarefa diária: volta a ficar pendente todo dia. */
    val daily: Boolean = false,
)

data class ChatMessage(val fromUser: Boolean, val text: String, val isError: Boolean = false)
