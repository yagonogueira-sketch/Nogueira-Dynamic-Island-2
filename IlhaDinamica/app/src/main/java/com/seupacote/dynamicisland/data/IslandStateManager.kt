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

    /** Incrementa a cada evento que deve disparar a animação do personagem. */
    private val _reactionTick = MutableStateFlow(0)
    val reactionTick: StateFlow<Int> = _reactionTick.asStateFlow()

    /** true quando a ilha está sendo hospedada pelo serviço de Acessibilidade. */
    private val _accessibilityHost = MutableStateFlow(false)
    val accessibilityHost: StateFlow<Boolean> = _accessibilityHost.asStateFlow()

    private var timerJob: Job? = null

    private fun settings(): IslandSettings =
        runCatching { Graph.settings.state.value }.getOrDefault(IslandSettings())

    // ---------- Notificações ----------

    fun onNewNotification(n: IslandNotification, alert: Boolean = true) {
        val existing = _active.value.firstOrNull { it.key == n.key }
        val sameContent = existing != null && existing.title == n.title && existing.text == n.text

        _active.update { list -> (listOf(n) + list.filterNot { it.key == n.key }).take(MAX_ACTIVE) }
        _history.update { list -> (listOf(n) + list.filterNot { it.key == n.key && it.text == n.text }).take(MAX_HISTORY) }
        _index.value = 0

        if (!alert || sameContent) return
        _reactionTick.value++
        if (_mode.value != IslandMode.EXPANDED) {
            _mode.value = IslandMode.NOTIFICATION_PEEK
            scheduleCollapse(settings().peekDurationSec * 1000L)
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

    // ---------- Modos ----------

    fun expand() {
        _mode.value = IslandMode.EXPANDED
        _reactionTick.value++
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

    fun poke() { _reactionTick.value++ }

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
        // Ao bloquear, a ilha some e só volta quando chegar notificação.
        if (locked) collapse()
    }

    fun setAccessibilityHost(active: Boolean) { _accessibilityHost.value = active }
}
