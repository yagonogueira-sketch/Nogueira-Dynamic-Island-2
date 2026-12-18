package com.seupacote.dynamicisland.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Fonte única de verdade da ilha. Tudo roda na Main thread
 * (o NotificationListener também entrega os callbacks na Main).
 */
object IslandStateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private const val MAX_ACTIVE = 20
    private const val MAX_HISTORY = 60

    private val _mode = MutableStateFlow(IslandMode.COLLAPSED)
    val mode: StateFlow<IslandMode> = _mode.asStateFlow()

    /** Notificações ativas na ilha (mais recente primeiro). */
    private val _active = MutableStateFlow<List<IslandNotification>>(emptyList())
    val active: StateFlow<List<IslandNotification>> = _active.asStateFlow()

    private val _index = MutableStateFlow(0)
    val index: StateFlow<Int> = _index.asStateFlow()

    val current: StateFlow<IslandNotification?> = combine(_active, _index) { list, i ->
        list.getOrNull(i.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Histórico das últimas notificações (para a aba Alertas). */
    private val _history = MutableStateFlow<List<IslandNotification>>(emptyList())
    val history: StateFlow<List<IslandNotification>> = _history.asStateFlow()

    private val _isScreenLocked = MutableStateFlow(false)
    val isScreenLocked: StateFlow<Boolean> = _isScreenLocked.asStateFlow()

    /** Cada evento novo dispara uma animação dos olhos (mensagem, alerta, feliz, bravo...). */
    private val _reaction = MutableStateFlow(AvatarEvent())
    val reaction: StateFlow<AvatarEvent> = _reaction.asStateFlow()

    private val recentAlerts = ArrayDeque<Long>()
    private var lastAmbientAt = 0L
    private var lastFloodAt = 0L

    /** Dispara uma animação nos olhos. */
    fun react(kind: AnimKind) {
        _reaction.value = AvatarEvent(_reaction.value.tick + 1, kind)
    }

    /**
     * Reação "espontânea" ao que o usuário está fazendo (surpreso / bravo).
     * Respeita a configuração e um intervalo mínimo para não ficar chato.
     */
    fun ambient(kind: AnimKind, cooldownMs: Long = 60_000L) {
        if (!settings().ambientReactions || _isScreenLocked.value) return
        val now = System.currentTimeMillis()
        if (now - lastAmbientAt < cooldownMs) return
        lastAmbientAt = now
        react(kind)
    }

    /** Reação espontânea com atraso (ex.: depois da animação de desbloqueio). */
    fun ambientLater(kind: AnimKind, delayMs: Long, cooldownMs: Long = 60_000L) {
        scope.launch {
            delay(delayMs)
            ambient(kind, cooldownMs)
        }
    }

    /** true quando a ilha está sendo hospedada pelo serviço de Acessibilidade. */
    private val _accessibilityHost = MutableStateFlow(false)
    val accessibilityHost: StateFlow<Boolean> = _accessibilityHost.asStateFlow()

    private var timerJob: Job? = null

    private fun settings(): IslandSettings =
        runCatching { Graph.settings.state.value }.getOrDefault(IslandSettings())

    // ---------- Notificações ----------

    fun onNewNotification(n: IslandNotification, alert: Boolean = true) {
        // Na tela bloqueada não notifica nada: guarda em silêncio e mostra depois de desbloquear
        if (_isScreenLocked.value) {
            _active.update { list -> (listOf(n) + list.filterNot { it.key == n.key }).take(MAX_ACTIVE) }
            _history.update { list -> (listOf(n) + list.filterNot { it.key == n.key && it.text == n.text }).take(MAX_HISTORY) }
            _index.value = 0
            return
        }
        val existing = _active.value.firstOrNull { it.key == n.key }
        val sameContent = existing != null && existing.title == n.title && existing.text == n.text

        _active.update { list -> (listOf(n) + list.filterNot { it.key == n.key }).take(MAX_ACTIVE) }
        _history.update { list -> (listOf(n) + list.filterNot { it.key == n.key && it.text == n.text }).take(MAX_HISTORY) }
        _index.value = 0

        if (!alert || sameContent) return

        // Muitas mensagens em sequência deixam o personagem bravo
        val now = System.currentTimeMillis()
        recentAlerts.addLast(now)
        while (recentAlerts.isNotEmpty() && now - recentAlerts.first() > 15_000L) recentAlerts.removeFirst()
        val flood = recentAlerts.size >= 4 && now - lastFloodAt > 60_000L && settings().ambientReactions
        if (flood) lastFloodAt = now
        react(
            when {
                flood -> AnimKind.ANGRY
                n.kind == NotifKind.CALENDAR || n.kind == NotifKind.TASK || n.kind == NotifKind.CLOCK -> AnimKind.ALERT
                n.kind == NotifKind.WELLBEING -> AnimKind.LOOK_AROUND
                n.kind == NotifKind.FOCUS || n.kind == NotifKind.DOWNLOAD -> AnimKind.HAPPY
                n.kind == NotifKind.SEARCH -> AnimKind.SURPRISED
                n.isGroup -> AnimKind.GROUP
                else -> AnimKind.MESSAGE
            }
        )
        if (_mode.value != IslandMode.EXPANDED) {
            _mode.value = IslandMode.NOTIFICATION_PEEK
            // Pergunta de pesquisa e resumo da agenda ficam um pouco mais na tela
            val secs = if (n.kind == NotifKind.SEARCH || n.kind == NotifKind.CALENDAR) {
                maxOf(9, settings().peekDurationSec)
            } else settings().peekDurationSec
            scheduleCollapse(secs * 1000L)
        } else {
            scheduleCollapse(settings().expandedTimeoutSec * 1000L)
        }
    }

    fun removeByKey(key: String) {
        _active.update { list -> list.filterNot { it.key == key } }
        if (_active.value.isEmpty() && _mode.value == IslandMode.NOTIFICATION_PEEK) collapse()
        _index.update { it.coerceIn(0, (_active.value.size - 1).coerceAtLeast(0)) }
    }

    fun dismissCurrent() {
        current.value?.let { removeByKey(it.key) }
        if (_active.value.isEmpty()) collapse() else touch()
    }

    fun dismissAll() {
        _active.value = emptyList()
        collapse()
    }

    fun next() { _index.update { (it + 1).coerceAtMost(_active.value.size - 1).coerceAtLeast(0) }; touch() }
    fun previous() { _index.update { (it - 1).coerceAtLeast(0) }; touch() }

    // ---------- Pesquisa do texto selecionado ----------

    private var lastSearchText: String? = null
    private var lastSearchAt = 0L

    /** Pergunta na ilha se quer pesquisar o texto que você selecionou. */
    fun askSearch(text: String, appName: String) {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 2 || clean.length > 300) return
        val now = System.currentTimeMillis()
        if (clean == lastSearchText && now - lastSearchAt < 20_000L) return
        lastSearchText = clean
        lastSearchAt = now
        onNewNotification(
            IslandNotification(
                key = "search", packageName = "search", appName = appName,
                title = clean, text = "Pesquisar com a IA?", postedAt = now,
                kind = NotifKind.SEARCH, displayName = clean,
            )
        )
    }

    // ---------- Modos ----------

    fun expand() {
        _mode.value = IslandMode.EXPANDED
        react(AnimKind.TAP)
        scheduleCollapse(settings().expandedTimeoutSec * 1000L)
    }

    fun collapse() {
        timerJob?.cancel()
        _mode.value = IslandMode.COLLAPSED
    }

    fun toggle() = if (_mode.value == IslandMode.EXPANDED) collapse() else expand()

    /** Reinicia o timer de auto-recolher quando o usuário interage. */
    fun touch() {
        val s = settings()
        when (_mode.value) {
            IslandMode.EXPANDED -> scheduleCollapse(s.expandedTimeoutSec * 1000L)
            IslandMode.NOTIFICATION_PEEK -> scheduleCollapse(s.peekDurationSec * 1000L)
            IslandMode.COLLAPSED -> Unit
        }
    }

    fun poke() = react(AnimKind.TAP)

    private fun scheduleCollapse(millis: Long) {
        timerJob?.cancel()
        if (millis <= 0) return
        timerJob = scope.launch {
            delay(millis)
            _mode.value = IslandMode.COLLAPSED
        }
    }

    // ---------- Tela / host ----------

    fun setScreenLocked(locked: Boolean) {
        if (_isScreenLocked.value == locked) return
        _isScreenLocked.value = locked
        // Na tela bloqueada fica só a pílula com os olhos olhando para frente
        if (locked) collapse()
    }

    private var lastHappyAt = 0L

    /** Senha certa: olhos fechados sorrindo. */
    fun onPasswordSucceeded() {
        lastHappyAt = System.currentTimeMillis()
        react(AnimKind.HAPPY)
    }

    /** Senha errada: olhos bravos. */
    fun onPasswordFailed() = react(AnimKind.ANGRY)

    /** Desbloqueou: sorri (se ainda não sorriu) e depois pisca o olho direito. */
    fun onUnlocked() {
        scope.launch {
            val now = System.currentTimeMillis()
            if (now - lastHappyAt > 3_000L) {
                react(AnimKind.HAPPY)
                delay(1_000L)
            } else {
                delay((1_000L - (now - lastHappyAt)).coerceAtLeast(0L))
            }
            react(AnimKind.WINK_RIGHT)
            // Avisos que chegaram enquanto estava bloqueado
            val pending = _active.value.size
            if (pending > 0) {
                delay(800L)
                _mode.value = IslandMode.NOTIFICATION_PEEK
                scheduleCollapse(settings().peekDurationSec * 1000L)
            }
        }
    }

    fun setAccessibilityHost(active: Boolean) { _accessibilityHost.value = active }
}
