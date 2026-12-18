package com.seupacote.dynamicisland.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.PowerManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.seupacote.dynamicisland.data.CalEvent
import com.seupacote.dynamicisland.data.CalendarRepository
import com.seupacote.dynamicisland.data.CalendarState
import com.seupacote.dynamicisland.data.FocusMode
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.ClockState
import com.seupacote.dynamicisland.data.GreetingState
import com.seupacote.dynamicisland.data.Holidays
import com.seupacote.dynamicisland.data.WeatherState
import com.seupacote.dynamicisland.data.MoodState
import com.seupacote.dynamicisland.data.MotionState
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.NotifKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Tudo que roda em segundo plano enquanto a ilha está ativa:
 *  - Agenda: avisa X minutos antes de cada evento e quando começa; resumo do dia ao desbloquear
 *  - Tarefas com horário: avisa na hora
 *  - Bem-estar: celular parado há muito tempo → andar um pouco e beber água
 *  - Foco: avisa quando o cronômetro termina e começa a pausa
 */
class IslandWatchers(private val context: Context) : SensorEventListener {

    private var job: Job? = null
    private val alerted = HashSet<String>()
    private val prefs = context.getSharedPreferences("watchers", Context.MODE_PRIVATE)
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var stepSensorOn = false
    private var stepBaseline = -1f
    private var lastWellbeingAt = System.currentTimeMillis()

    fun start(scope: CoroutineScope) {
        if (job != null) return
        startStepCounter()
        job = scope.launch {
            var tick = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                checkFocus()
                if (tick % 30 == 0) checkCalendar(now)
                if (tick % 15 == 3) checkMood(now)
                // Atraso do próprio relógio: se o celular está travando, o "1 segundo" demora bem mais
                val up = android.os.SystemClock.uptimeMillis()
                if (lastTickAt > 0 && power.isInteractive) {
                    lags.addLast(up - lastTickAt - 1_000L)
                    while (lags.size > 10) lags.removeFirst()
                }
                lastTickAt = up
                if (tick % 5 == 2) checkHealth(now)
                if (tick % 60 == 30) ClockState.refresh(context)
                if (tick % 1800 == 40 && power.isInteractive) Graph.appScope.launch { WeatherState.refresh(context) }
                if (tick % 5 == 1) MoodState.setAudio(runCatching { audio.isMusicActive }.getOrDefault(false))
                if (tick % 30 == 5) checkWellbeing(now)
                if (tick % 60 == 10) {
                    Graph.tasks.resetDailyIfNeeded()
                    if (alerted.size > 500) alerted.clear()
                }
                tick++
                delay(1_000L)
            }
        }
    }

    /**
     * Na primeira vez que desbloqueia em cada período aparece embaixo da ilha:
     * 07h–11h59 "BOM DIA", 12h–18h59 "BOA TARDE", 19h–23h59 "BOA NOITE".
     */
    private fun showGreeting(s: com.seupacote.dynamicisland.data.IslandSettings) {
        if (!s.greetings) return
        val cal = Calendar.getInstance()
        val text = when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 7..11 -> "BOM DIA"
            in 12..18 -> "BOA TARDE"
            in 19..23 -> "BOA NOITE"
            else -> return
        }
        val key = java.time.LocalDate.now().toString() + "|" + text
        if (prefs.getString("greeting", null) == key) return
        prefs.edit().putString("greeting", key).apply()
        Graph.appScope.launch {
            delay(600L)
            GreetingState.show(text)
            delay(5_000L)
            GreetingState.show(null)
        }
    }

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var stressWarned = false
    private var lastTickAt = 0L
    private val lags = ArrayDeque<Long>()
    private var lastBadAt = 0L
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager

    /**
     * Saúde do aparelho (a cada 5 s com a tela ligada):
     *  - quente: estado térmico do sistema "grave" ou bateria a 43 °C ou mais
     *  - memória: o sistema avisa memória baixa ou sobra menos de 10%
     *  - travando: o relógio do app atrasou mais de 0,25 s em 4 dos últimos 10 segundos
     *    (sinal de CPU no limite; o Android não deixa ler o uso de CPU de outros apps)
     */
    private fun checkHealth(now: Long) {
        val s = Graph.settings.state.value
        if (!s.deviceAlerts || !power.isInteractive) {
            com.seupacote.dynamicisland.data.DeviceHealth.set(null)
            return
        }
        val temp = com.seupacote.dynamicisland.data.BatteryState.tempC
        val thermal = if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus else 0
        val mem = android.app.ActivityManager.MemoryInfo().also { runCatching { activityManager.getMemoryInfo(it) } }
        val freePct = if (mem.totalMem > 0) mem.availMem * 100 / mem.totalMem else 100
        val lagging = lags.count { it > 250 } >= 4
        val alert = when {
            (Build.VERSION.SDK_INT >= 29 && thermal >= PowerManager.THERMAL_STATUS_SEVERE) || temp >= 43f ->
                com.seupacote.dynamicisland.data.HealthAlert(com.seupacote.dynamicisland.data.HealthIssue.HOT, if (temp > 0f) "${temp.toInt()}°C" else "Quente")
            mem.lowMemory || freePct < 10 ->
                com.seupacote.dynamicisland.data.HealthAlert(com.seupacote.dynamicisland.data.HealthIssue.MEMORY, "Memória $freePct%")
            lagging ->
                com.seupacote.dynamicisland.data.HealthAlert(com.seupacote.dynamicisland.data.HealthIssue.LAG, "Travando")
            else -> null
        }
        val cur = com.seupacote.dynamicisland.data.DeviceHealth.alert.value
        if (alert != null) {
            lastBadAt = now
            if (cur == null) IslandStateManager.react(AnimKind.ALERT)
            com.seupacote.dynamicisland.data.DeviceHealth.set(alert)
        } else if (cur != null && now - lastBadAt > 20_000L) {
            // só sai do alerta depois de 20 s normal
            com.seupacote.dynamicisland.data.DeviceHealth.set(null)
        }
    }

    /**
     * Horário: das 21h às 6h59 os olhos vão ficando sonolentos.
     * Se ficar muito tempo no celular sem bloquear (ou trocando de app sem parar), ficam estressados.
     */
    private fun checkMood(now: Long) {
        val s = Graph.settings.state.value
        MoodState.setSleepy(Holidays.sleepiness(s))
        if (!s.nightMood || !Holidays.isNight(s) || !power.isInteractive) {
            MoodState.setStress(0f)
            stressWarned = false
            return
        }
        val minutes = (now - MoodState.sessionStart) / 60_000f
        val byTime = ((minutes - 15f) / 30f).coerceIn(0f, 1f)
        val bySwitches = (MoodState.switchesLast10Min(now) / 30f).coerceIn(0f, 1f)
        val stress = (byTime * 0.75f + bySwitches * 0.5f).coerceIn(0f, 1f)
        MoodState.setStress(stress)
        if (stress > 0.6f && !stressWarned) {
            stressWarned = true
            IslandStateManager.react(AnimKind.ANGRY)
        } else if (stress < 0.2f) stressWarned = false
    }

    fun stop() {
        job?.cancel()
        job = null
        if (stepSensorOn) sensors.unregisterListener(this)
        stepSensorOn = false
    }

    // ---------------- Foco ----------------

    private fun checkFocus() {
        when (FocusTimer.checkFinished()) {
            FocusMode.FOCUS -> {
                val pause = Graph.settings.state.value.breakMinutes
                post("focus:${System.currentTimeMillis()}", "Foco concluído! 🎉", "Pausa de $pause min começando agora", NotifKind.FOCUS, "Foco")
                FocusTimer.start(pause, FocusMode.BREAK)
            }
            FocusMode.BREAK -> post("focus:${System.currentTimeMillis()}", "Pausa terminou", "Bora voltar ao foco? Toque em Foco na ilha", NotifKind.FOCUS, "Foco")
            else -> Unit
        }
    }

    // ---------------- Agenda e tarefas ----------------

    private fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private suspend fun checkCalendar(now: Long) {
        val s = Graph.settings.state.value
        if (s.calendarEnabled && CalendarRepository.hasPermission(context)) {
            val events = withContext(Dispatchers.IO) {
                CalendarRepository.events(context, startOfDay(), now + 36 * 3_600_000L, s.calendarIds)
            }
            CalendarState.update(events)
            val lead = s.calendarLeadMin * 60_000L
            for (e in events) {
                if (e.allDay) continue
                val until = e.begin - now
                if (until in 1..lead && alerted.add("${e.id}:${e.begin}:lead")) {
                    val min = ((until + 59_999) / 60_000).toInt()
                    postEvent(e, "Em $min min • ${timeFmt.format(Date(e.begin))}")
                } else if (until in -90_000L..0L && alerted.add("${e.id}:${e.begin}:start")) {
                    postEvent(e, "Começando agora")
                }
            }
        } else {
            CalendarState.update(emptyList())
        }

        // Tarefas com horário
        val cal = Calendar.getInstance()
        val minutesNow = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val today = java.time.LocalDate.now().toString()
        for (t in Graph.tasks.tasks.value) {
            val at = t.timeMinutes ?: continue
            if (t.done) continue
            if (minutesNow - at in 0..1 && alerted.add("task:${t.id}:$today")) {
                post(
                    "task:${t.id}:$today", t.title,
                    "Tarefa${if (t.daily) " diária" else ""} • %02d:%02d".format(at / 60, at % 60),
                    NotifKind.TASK, "Tarefas"
                )
            }
        }
    }

    private fun postEvent(e: CalEvent, text: String) {
        IslandStateManager.onNewNotification(
            IslandNotification(
                key = "cal:${e.id}:${e.begin}",
                packageName = "calendar",
                appName = e.calendarName.ifBlank { "Agenda" },
                title = e.title,
                text = text,
                postedAt = System.currentTimeMillis(),
                kind = NotifKind.CALENDAR,
                eventId = e.id,
                eventBegin = e.begin,
                meetingUrl = e.meetingUrl,
            )
        )
    }

    private fun post(key: String, title: String, text: String, kind: NotifKind, appName: String) {
        IslandStateManager.onNewNotification(
            IslandNotification(
                key = key, packageName = context.packageName, appName = appName,
                title = title, text = text, postedAt = System.currentTimeMillis(), kind = kind,
            )
        )
    }

    /** Resumo do dia no primeiro desbloqueio da manhã. */
    fun onUnlock() {
        val s = Graph.settings.state.value
        ClockState.refresh(context)
        showGreeting(s)
        // Clima: ícone e temperatura na ilha toda vez que desbloqueia
        if (s.weatherEnabled) Graph.appScope.launch {
            WeatherState.refresh(context)
            if (WeatherState.info.value != null) {
                delay(1_200L)
                WeatherState.setFlash(true)
                delay(6_000L)
                WeatherState.setFlash(false)
            }
        }
        if (!s.dailySummary) return
        val cal = Calendar.getInstance()
        if (cal.get(Calendar.HOUR_OF_DAY) < 5) return
        val today = java.time.LocalDate.now().toString()
        if (prefs.getString("summary_day", null) == today) return
        prefs.edit().putString("summary_day", today).apply()

        val now = System.currentTimeMillis()
        val endOfDay = startOfDay() + 24 * 3_600_000L
        val events = CalendarState.upcoming.value.filter { it.begin in startOfDay() until endOfDay }
        val pendingTasks = Graph.tasks.tasks.value.count { !it.done }
        val next = events.firstOrNull { !it.allDay && it.begin > now }
        val greeting = when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Bom dia!"
            in 12..17 -> "Boa tarde!"
            else -> "Boa noite!"
        }
        val text = buildString {
            append("Hoje: ${events.size} evento${if (events.size == 1) "" else "s"} e $pendingTasks tarefa${if (pendingTasks == 1) "" else "s"}")
            if (next != null) append(" • Próximo: ${next.title} às ${timeFmt.format(Date(next.begin))}")
        }
        // espera a animação de desbloqueio terminar
        Graph.appScope.launch {
            delay(2_200L)
            post("summary:$today", greeting, text, NotifKind.CALENDAR, "Seu dia")
        }
    }

    // ---------------- Bem-estar ----------------

    private fun startStepCounter() {
        if (Build.VERSION.SDK_INT >= 29 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) return
        val step = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        stepSensorOn = sensors.registerListener(this, step, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val steps = event.values[0]
        if (stepBaseline < 0f) {
            stepBaseline = steps
            return
        }
        // Andou de verdade (alguns passos seguidos)
        if (steps - stepBaseline >= 15f) {
            stepBaseline = steps
            MotionState.moved()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun checkWellbeing(now: Long) {
        val s = Graph.settings.state.value
        if (!s.wellbeingEnabled) return
        if (IslandStateManager.isScreenLocked.value) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val quiet = if (s.quietStartHour > s.quietEndHour) {
            hour >= s.quietStartHour || hour < s.quietEndHour
        } else hour in s.quietStartHour until s.quietEndHour
        if (quiet) return
        // Não atrapalha reuniões em andamento
        if (CalendarState.upcoming.value.any { !it.allDay && now in it.begin until it.end }) return

        val limit = s.stillMinutes * 60_000L
        if (now - MotionState.lastMoveAt < limit || now - lastWellbeingAt < limit) return
        lastWellbeingAt = now
        MotionState.moved()
        val text = if (s.waterReminder) "Levante, ande um pouco e beba um copo de água 💧" else "Levante e ande um pouquinho 🚶"
        post("wellbeing:$now", "Você está parado há ${s.stillMinutes} min", text, NotifKind.WELLBEING, "Bem-estar")
    }
}
