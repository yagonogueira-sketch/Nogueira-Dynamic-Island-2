package com.seupacote.dynamicisland.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.islandStore: DataStore<Preferences> by preferencesDataStore(name = "island")

internal val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}

/** Configurações (persistidas como JSON no DataStore). */
class SettingsRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.islandStore
    private val key = stringPreferencesKey("settings")
    private val seenKey = stringPreferencesKey("seen_apps")

    // Só decodifica de novo quando o texto das configurações muda de verdade
    val state: StateFlow<IslandSettings> = store.data
        .map { prefs -> prefs[key] }
        .distinctUntilChanged()
        .map { json -> migrate(json?.let { runCatching { AppJson.decodeFromString<IslandSettings>(it) }.getOrNull() } ?: IslandSettings()) }
        .stateIn(scope, SharingStarted.Eagerly, migrate(IslandSettings()))

    /** Atualiza padrões de versões antigas (ex.: v2.2 passa a aceitar música/vídeo de qualquer app). */
    private fun migrate(s0: IslandSettings): IslandSettings {
        var s = s0
        if (s.settingsVersion < 2) s = s.copy(musicAnyPlayer = true, settingsVersion = 2)
        // v2.7: óculos viraram armação + lente + tamanho
        if (s.settingsVersion < 3) {
            val (frame, lens) = when (s.eyes.glasses) {
                GlassesStyle.NONE -> GlassesFrame.NONE to GlassesLens.CLEAR
                GlassesStyle.READING -> GlassesFrame.RECT_THIN to GlassesLens.CLEAR
                GlassesStyle.ROUND_BLUE -> GlassesFrame.ROUND to GlassesLens.BLUE
                GlassesStyle.CLASSIC_LILAC -> GlassesFrame.CLASSIC to GlassesLens.LILAC
                GlassesStyle.ROUND_DARK -> GlassesFrame.ROUND to GlassesLens.SUN
                GlassesStyle.MIRROR -> GlassesFrame.BIG_ROUND to GlassesLens.MIRROR
                GlassesStyle.SLIM_SUN -> GlassesFrame.RECT_THIN to GlassesLens.SUN
                GlassesStyle.AVIATOR -> GlassesFrame.AVIATOR to GlassesLens.SUN
            }
            s = s.copy(
                eyes = s.eyes.copy(glassesFrame = frame, glassesLens = lens, glasses = GlassesStyle.NONE),
                settingsVersion = 3
            )
        }
        return s
    }

    /** Apps que já mandaram notificação: pacote -> nome. Usado na tela de filtros. */
    val seenApps: StateFlow<Map<String, String>> = store.data
        .map { prefs ->
            prefs[seenKey]?.let { runCatching { AppJson.decodeFromString<Map<String, String>>(it) }.getOrNull() }
                ?: emptyMap()
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    fun update(transform: (IslandSettings) -> IslandSettings) {
        scope.launch {
            store.edit { prefs ->
                val current = prefs[key]?.let {
                    runCatching { AppJson.decodeFromString<IslandSettings>(it) }.getOrNull()
                } ?: IslandSettings()
                prefs[key] = AppJson.encodeToString(transform(migrate(current)))
            }
        }
    }

    fun rememberApp(packageName: String, label: String) {
        if (seenApps.value[packageName] == label) return
        scope.launch {
            store.edit { prefs ->
                val map = prefs[seenKey]?.let {
                    runCatching { AppJson.decodeFromString<Map<String, String>>(it) }.getOrNull()
                } ?: emptyMap()
                prefs[seenKey] = AppJson.encodeToString(map + (packageName to label))
            }
        }
    }

    fun toggleAllowed(packageName: String) = update { s ->
        s.copy(allowedApps = if (packageName in s.allowedApps) s.allowedApps - packageName else s.allowedApps + packageName)
    }

    fun toggleBlocked(packageName: String) = update { s ->
        s.copy(blockedApps = if (packageName in s.blockedApps) s.blockedApps - packageName else s.blockedApps + packageName)
    }
}

/** Lista de tarefas (persistida como JSON no DataStore). */
class TaskRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.islandStore
    private val key = stringPreferencesKey("tasks")

    val tasks: StateFlow<List<TaskItem>> = store.data
        .map { prefs ->
            prefs[key]?.let { runCatching { AppJson.decodeFromString<List<TaskItem>>(it) }.getOrNull() }
                ?: emptyList()
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private fun mutate(block: (List<TaskItem>) -> List<TaskItem>) {
        scope.launch {
            store.edit { prefs ->
                val current = prefs[key]?.let {
                    runCatching { AppJson.decodeFromString<List<TaskItem>>(it) }.getOrNull()
                } ?: emptyList()
                prefs[key] = AppJson.encodeToString(block(current))
            }
        }
    }

    fun add(
        title: String,
        priority: TaskPriority = TaskPriority.NORMAL,
        notes: String = "",
        timeMinutes: Int? = null,
        daily: Boolean = false,
    ) {
        if (title.isBlank()) return
        mutate {
            listOf(
                TaskItem(
                    id = System.nanoTime(), title = title.trim(), notes = notes.trim(),
                    priority = priority, timeMinutes = timeMinutes, daily = daily
                )
            ) + it
        }
    }

    private val dayKey = stringPreferencesKey("tasks_day")

    /** Tarefas diárias voltam a ficar pendentes quando o dia vira. */
    fun resetDailyIfNeeded() {
        val today = java.time.LocalDate.now().toString()
        scope.launch {
            store.edit { prefs ->
                if (prefs[dayKey] == today) return@edit
                prefs[dayKey] = today
                val current = prefs[key]?.let {
                    runCatching { AppJson.decodeFromString<List<TaskItem>>(it) }.getOrNull()
                } ?: return@edit
                prefs[key] = AppJson.encodeToString(current.map { if (it.daily) it.copy(done = false) else it })
            }
        }
    }

    fun toggle(id: Long) = mutate { list -> list.map { if (it.id == id) it.copy(done = !it.done) else it } }

    fun edit(item: TaskItem) = mutate { list -> list.map { if (it.id == item.id) item else it } }

    fun delete(id: Long) = mutate { list -> list.filterNot { it.id == id } }

    fun clearDone() = mutate { list -> list.filterNot { it.done } }
}

/** Localizador simples de dependências (evita DI pesado para um app deste tamanho). */
object Graph {
    lateinit var settings: SettingsRepository
        private set
    lateinit var tasks: TaskRepository
        private set
    lateinit var appScope: CoroutineScope
        private set

    fun init(context: Context, scope: CoroutineScope) {
        appScope = scope
        settings = SettingsRepository(context.applicationContext, scope)
        tasks = TaskRepository(context.applicationContext, scope)
    }
}
