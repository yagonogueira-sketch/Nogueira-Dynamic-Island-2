package com.seupacote.dynamicisland.data

import android.media.session.MediaController
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// ------------------------------------------------------------------
// Música tocando agora (Spotify, YouTube, YouTube Music...)
// ------------------------------------------------------------------

data class MediaInfo(
    val packageName: String,
    val appName: String,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val positionAt: Long,
    val speed: Float,
    /** Vídeo (YouTube, Netflix...): a ilha diminui e fica "assistindo". */
    val isVideo: Boolean = false,
) {
    /** Posição estimada agora (a sessão só informa quando muda). */
    fun currentPosition(now: Long = System.currentTimeMillis()): Long {
        if (!playing) return positionMs
        return (positionMs + ((now - positionAt) * speed).toLong()).coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE)
    }
}

object MediaState {
    private val _info = MutableStateFlow<MediaInfo?>(null)
    val info: StateFlow<MediaInfo?> = _info.asStateFlow()

    /** Controlador da sessão ativa (para play/pause/próxima). */
    @Volatile
    var controller: MediaController? = null

    fun update(info: MediaInfo?) { _info.value = info }

    fun playPause() {
        val c = controller ?: return
        runCatching { if (_info.value?.playing == true) c.transportControls.pause() else c.transportControls.play() }
    }
    fun next() { runCatching { controller?.transportControls?.skipToNext() } }
    fun previous() { runCatching { controller?.transportControls?.skipToPrevious() } }
}

// ------------------------------------------------------------------
// Cronômetro de foco
// ------------------------------------------------------------------

enum class FocusMode { FOCUS, BREAK, STOPWATCH }

data class FocusState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val mode: FocusMode = FocusMode.FOCUS,
    val totalMs: Long = 0L,
    /** Momento em que termina (contagem regressiva). */
    val endAt: Long = 0L,
    /** Momento em que começou (cronômetro livre). */
    val startAt: Long = 0L,
    /** Tempo guardado ao pausar (restante ou decorrido). */
    val heldMs: Long = 0L,
) {
    fun remainingMs(now: Long = System.currentTimeMillis()): Long = when {
        !running -> 0L
        mode == FocusMode.STOPWATCH -> 0L
        paused -> heldMs
        else -> (endAt - now).coerceAtLeast(0L)
    }

    fun elapsedMs(now: Long = System.currentTimeMillis()): Long = when {
        !running -> 0L
        mode == FocusMode.STOPWATCH -> if (paused) heldMs else now - startAt
        else -> totalMs - remainingMs(now)
    }

    /** 0..1 do progresso (contagem regressiva). */
    fun fraction(now: Long = System.currentTimeMillis()): Float =
        if (totalMs <= 0L) 0f else (elapsedMs(now).toFloat() / totalMs).coerceIn(0f, 1f)

    /** Texto mm:ss (ou h:mm:ss). */
    fun label(now: Long = System.currentTimeMillis()): String {
        val ms = if (mode == FocusMode.STOPWATCH) elapsedMs(now) else remainingMs(now)
        val total = (ms + 999) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}

object FocusTimer {
    private val _state = MutableStateFlow(FocusState())
    val state: StateFlow<FocusState> = _state.asStateFlow()

    fun start(minutes: Int, mode: FocusMode = FocusMode.FOCUS) {
        val now = System.currentTimeMillis()
        val total = minutes * 60_000L
        _state.value = FocusState(running = true, mode = mode, totalMs = total, endAt = now + total, startAt = now)
    }

    fun startStopwatch() {
        _state.value = FocusState(running = true, mode = FocusMode.STOPWATCH, startAt = System.currentTimeMillis())
    }

    fun pause() {
        val s = _state.value
        if (!s.running || s.paused) return
        val now = System.currentTimeMillis()
        _state.value = s.copy(paused = true, heldMs = if (s.mode == FocusMode.STOPWATCH) now - s.startAt else s.remainingMs(now))
    }

    fun resume() {
        val s = _state.value
        if (!s.running || !s.paused) return
        val now = System.currentTimeMillis()
        _state.value = if (s.mode == FocusMode.STOPWATCH) {
            s.copy(paused = false, startAt = now - s.heldMs)
        } else {
            s.copy(paused = false, endAt = now + s.heldMs)
        }
    }

    fun toggle() = if (_state.value.paused) resume() else pause()

    fun stop() { _state.value = FocusState() }

    /** Retorna o modo que acabou de terminar (ou null). Chamado a cada segundo. */
    fun checkFinished(now: Long = System.currentTimeMillis()): FocusMode? {
        val s = _state.value
        if (!s.running || s.paused || s.mode == FocusMode.STOPWATCH) return null
        if (now < s.endAt) return null
        _state.value = FocusState()
        return s.mode
    }
}

// ------------------------------------------------------------------
// Movimento do celular (para os olhos seguirem e para o bem-estar)
// ------------------------------------------------------------------

object MotionState {
    /** Para onde os olhos olham (-1..1 em x e y), a partir da inclinação. */
    private val _gaze = MutableStateFlow(Offset.Zero)
    val gaze: StateFlow<Offset> = _gaze.asStateFlow()

    /** Última vez que o celular (ou você) se mexeu de verdade. */
    @Volatile
    var lastMoveAt: Long = System.currentTimeMillis()

    fun setGaze(o: Offset) {
        val cur = _gaze.value
        if (kotlin.math.abs(cur.x - o.x) > 0.03f || kotlin.math.abs(cur.y - o.y) > 0.03f) _gaze.value = o
    }

    fun moved(now: Long = System.currentTimeMillis()) { lastMoveAt = now }
}

// ------------------------------------------------------------------
// Agenda (eventos de hoje / próximos), atualizada pelo CalendarWatcher
// ------------------------------------------------------------------

data class CalEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val calendarId: Long,
    val calendarName: String,
    val color: Int,
    val location: String,
    val meetingUrl: String?,
)

object CalendarState {
    private val _upcoming = MutableStateFlow<List<CalEvent>>(emptyList())
    val upcoming: StateFlow<List<CalEvent>> = _upcoming.asStateFlow()

    fun update(list: List<CalEvent>) { _upcoming.value = list }
}

// ------------------------------------------------------------------
// Download em andamento (lido das notificações com barra de progresso)
// ------------------------------------------------------------------

data class DownloadInfo(
    val key: String,
    val title: String,
    val appName: String,
    /** 0..1, ou -1 quando não dá para saber a porcentagem. */
    val fraction: Float,
)

object DownloadState {
    private val _info = MutableStateFlow<DownloadInfo?>(null)
    val info: StateFlow<DownloadInfo?> = _info.asStateFlow()

    fun update(info: DownloadInfo?) { _info.value = info }

    fun clear(key: String) { if (_info.value?.key == key) _info.value = null }
}

// ------------------------------------------------------------------
// App em primeiro plano (pela Acessibilidade) — contexto para a IA
// ------------------------------------------------------------------

object AppState {
    private val _current = MutableStateFlow<String?>(null)
    val current: StateFlow<String?> = _current.asStateFlow()

    /** Últimos apps usados (pacote → nome), do mais recente para o mais antigo. */
    val recent = ArrayDeque<Pair<String, String>>()

    fun set(pkg: String, label: String) {
        _current.value = pkg
        recent.removeAll { it.first == pkg }
        recent.addFirst(pkg to label)
        while (recent.size > 8) recent.removeLast()
    }
}

// ------------------------------------------------------------------
// Humor dos olhos: sono, estresse, enjoo, música e carregador
// ------------------------------------------------------------------

object MoodState {
    /** 0..1: sono pela hora (à noite vai aumentando). */
    private val _sleepy = MutableStateFlow(0f)
    val sleepy: StateFlow<Float> = _sleepy.asStateFlow()

    /** 0..1: estresse por usar muito o celular de madrugada sem bloquear. */
    private val _stress = MutableStateFlow(0f)
    val stress: StateFlow<Float> = _stress.asStateFlow()

    /** 0..1: enjoo por muito movimento seguido. */
    private val _sick = MutableStateFlow(0f)
    val sick: StateFlow<Float> = _sick.asStateFlow()

    /** Algum app está tocando áudio de mídia (WhatsApp, YouTube, Spotify, player do celular...). */
    private val _audio = MutableStateFlow(false)
    val audio: StateFlow<Boolean> = _audio.asStateFlow()

    private val _charging = MutableStateFlow(false)
    val charging: StateFlow<Boolean> = _charging.asStateFlow()

    /** Quando a tela foi desbloqueada pela última vez (sessão de uso atual). */
    @Volatile
    var sessionStart: Long = System.currentTimeMillis()

    /** Trocas de app recentes (para medir "mexendo muito no celular"). */
    private val switches = ArrayDeque<Long>()

    // Só emite quando muda o suficiente, para não redesenhar à toa
    private fun set(flow: MutableStateFlow<Float>, v: Float) {
        val c = v.coerceIn(0f, 1f)
        if (kotlin.math.abs(flow.value - c) >= 0.04f || (c == 0f && flow.value != 0f) || (c == 1f && flow.value != 1f)) flow.value = c
    }

    fun setSleepy(v: Float) = set(_sleepy, v)
    fun setStress(v: Float) = set(_stress, v)
    fun setSick(v: Float) = set(_sick, v)

    /** Muito enjoado: vomita códigos de programação por alguns segundos. */
    private val _vomiting = MutableStateFlow(false)
    val vomiting: StateFlow<Boolean> = _vomiting.asStateFlow()
    fun setVomiting(on: Boolean) { if (_vomiting.value != on) _vomiting.value = on }
    fun setAudio(on: Boolean) { if (_audio.value != on) _audio.value = on }
    fun setCharging(on: Boolean) { if (_charging.value != on) _charging.value = on }

    @Synchronized
    fun appSwitched(now: Long = System.currentTimeMillis()) {
        switches.addLast(now)
        while (switches.isNotEmpty() && now - switches.first() > 10 * 60_000L) switches.removeFirst()
    }

    @Synchronized
    fun switchesLast10Min(now: Long = System.currentTimeMillis()): Int {
        while (switches.isNotEmpty() && now - switches.first() > 10 * 60_000L) switches.removeFirst()
        return switches.size
    }
}

// ------------------------------------------------------------------
// Saudação ao desbloquear ("BOM DIA", "BOA TARDE", "BOA NOITE")
// ------------------------------------------------------------------

object GreetingState {
    private val _text = MutableStateFlow<String?>(null)
    val text: StateFlow<String?> = _text.asStateFlow()

    fun show(text: String?) { _text.value = text }
}

// ------------------------------------------------------------------
// Relógio do celular: próximo alarme
// ------------------------------------------------------------------

object ClockState {
    private val _nextAlarm = MutableStateFlow<Long?>(null)
    /** Horário do próximo alarme do celular (millis) ou null. */
    val nextAlarm: StateFlow<Long?> = _nextAlarm.asStateFlow()

    fun refresh(context: android.content.Context) {
        val am = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
        _nextAlarm.value = runCatching { am.nextAlarmClock?.triggerTime }.getOrNull()
    }
}

// ------------------------------------------------------------------
// Janela da ilha: enquanto o card está aberto ela ocupa a tela toda
// (animação suave, sem redimensionar a janela a cada quadro, e toque fora fecha)
// ------------------------------------------------------------------

/** Onde a ilha estava na tela (px) antes de a janela crescer. align: -1 esquerda, 0 centro, 1 direita. */
data class HostAnchor(val left: Int, val right: Int, val top: Int, val align: Int)

object IslandHost {
    private val _anchor = MutableStateFlow<HostAnchor?>(null)
    val anchor: StateFlow<HostAnchor?> = _anchor.asStateFlow()

    fun set(a: HostAnchor?) { _anchor.value = a }
}

// ------------------------------------------------------------------
// Bateria
// ------------------------------------------------------------------

object BatteryState {
    /** Temperatura da bateria em °C (última leitura). */
    @Volatile
    var tempC: Float = 0f

    private val _low = MutableStateFlow(false)
    /** Bateria fraca (15% ou menos) e fora da tomada: a ilha fica sonolenta. */
    val low: StateFlow<Boolean> = _low.asStateFlow()

    private val _level = MutableStateFlow(-1)
    /** Porcentagem da bateria (-1 = ainda não lida). */
    val level: StateFlow<Int> = _level.asStateFlow()

    private val _charging = MutableStateFlow(false)
    val charging: StateFlow<Boolean> = _charging.asStateFlow()

    fun update(level: Int, charging: Boolean) {
        val low = level in 0..15 && !charging
        if (_low.value != low) _low.value = low
        if (_level.value != level) _level.value = level
        if (_charging.value != charging) _charging.value = charging
    }
}

// ------------------------------------------------------------------
// Ligação tocando e alarme tocando
// ------------------------------------------------------------------

data class RingInfo(val key: String, val since: Long, val name: String?)

object CallState {
    private val _ringing = MutableStateFlow<RingInfo?>(null)
    val ringing: StateFlow<RingInfo?> = _ringing.asStateFlow()

    fun ring(key: String, name: String?) {
        val cur = _ringing.value
        _ringing.value = if (cur != null) cur.copy(name = name ?: cur.name) else RingInfo(key, System.currentTimeMillis(), name)
    }

    fun end(key: String? = null) {
        val cur = _ringing.value ?: return
        if (key == null || cur.key == key || key == "phone") _ringing.value = null
    }
}

object AlarmState {
    private val _ringing = MutableStateFlow<RingInfo?>(null)
    val ringing: StateFlow<RingInfo?> = _ringing.asStateFlow()

    fun ring(key: String, name: String?) {
        if (_ringing.value?.key != key) _ringing.value = RingInfo(key, System.currentTimeMillis(), name)
    }

    fun stop(key: String) { if (_ringing.value?.key == key) _ringing.value = null }
}

// ------------------------------------------------------------------
// Navegação (Waze / Google Maps em rota)
// ------------------------------------------------------------------

data class NavInfo(
    val key: String,
    val packageName: String,
    val appName: String,
    /** Distância até a próxima manobra (ex.: "200 m"). */
    val distance: String,
    /** Instrução (ex.: "Vire à direita na Rua X"). */
    val instruction: String,
    /** Chegada / tempo restante (ex.: "12 min • 14:32"). */
    val eta: String,
    /** Seta da manobra (ícone grande da notificação), se houver. */
    val arrow: ImageBitmap?,
    val contentIntent: android.app.PendingIntent?,
)

object NavState {
    private val _info = MutableStateFlow<NavInfo?>(null)
    val info: StateFlow<NavInfo?> = _info.asStateFlow()

    fun update(i: NavInfo) { _info.value = i }
    fun clear(key: String) { if (_info.value?.key == key) _info.value = null }
}

// ------------------------------------------------------------------
// Leitura facial (tela ligou bloqueada: o sistema provavelmente está lendo o rosto)
// ------------------------------------------------------------------

object FaceScanState {
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    fun set(on: Boolean) { if (_scanning.value != on) _scanning.value = on }
}

// ------------------------------------------------------------------
// Saúde do aparelho: muito quente, pouca memória ou travando → alerta vermelho
// ------------------------------------------------------------------

enum class HealthIssue(val label: String) { HOT("Quente"), MEMORY("Memória cheia"), LAG("Travando"), BATTERY("Bateria baixa") }

data class HealthAlert(val issue: HealthIssue, val detail: String)

object DeviceHealth {
    private val _alert = MutableStateFlow<HealthAlert?>(null)
    val alert: StateFlow<HealthAlert?> = _alert.asStateFlow()

    fun set(a: HealthAlert?) { if (_alert.value != a) _alert.value = a }
}
