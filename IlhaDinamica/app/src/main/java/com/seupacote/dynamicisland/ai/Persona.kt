package com.seupacote.dynamicisland.ai

import com.seupacote.dynamicisland.data.AppState
import com.seupacote.dynamicisland.data.CalendarState
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.MediaState
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Personalidade e contexto da IA de organização. */
object Persona {

    fun prompt(settings: IslandSettings): String {
        val now = SimpleDateFormat("EEEE, dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
        return "Você é ${settings.assistantName}, uma IA de organização de fluxo de trabalho e assistente de agenda " +
            "que vive na Ilha Dinâmica do celular do usuário. Ajuda a planejar o dia, priorizar tarefas, " +
            "preparar reuniões, manter o foco e cuidar do bem-estar (pausas, água, movimento). " +
            "Seja prática, organizada e gentil. Responda sempre em português do Brasil, de forma breve, " +
            "usando listas curtas quando ajudar. Agora é $now.\n\n" + context()
    }

    /** Agenda e tarefas atuais, para a IA saber do dia do usuário. */
    fun context(): String {
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        val events = CalendarState.upcoming.value.take(15)
        val tasks = Graph.tasks.tasks.value
        return buildString {
            append("AGENDA (próximas 36h):\n")
            if (events.isEmpty()) append("- (nenhum evento ou agenda sem permissão)\n")
            events.forEach { e ->
                append("- ")
                append(if (e.allDay) "dia todo" else fmt.format(Date(e.begin)))
                append(": ${e.title}")
                if (e.location.isNotBlank()) append(" (${e.location.take(60)})")
                append("\n")
            }
            AppState.recent.firstOrNull()?.let { append("APP ABERTO AGORA: ${it.second}\n") }
            if (AppState.recent.size > 1) append("APPS USADOS RECENTEMENTE: ${AppState.recent.drop(1).joinToString { it.second }}\n")
            MediaState.info.value?.let { m ->
                append(if (m.isVideo) "ASSISTINDO: " else "OUVINDO: ")
                append("${m.title}${if (m.artist.isNotBlank()) " — " + m.artist else ""} (${m.appName})\n")
            }
            com.seupacote.dynamicisland.data.ClockState.nextAlarm.value?.let { append("PRÓXIMO ALARME DO CELULAR: ${fmt.format(Date(it))}\n") }
            com.seupacote.dynamicisland.data.WeatherState.info.value?.let { w ->
                append("CLIMA AGORA: ${w.temp}°C, ${w.description}${if (w.place.isNotBlank()) " em " + w.place else ""}; ")
                append("próximos dias: ${w.daily.take(3).joinToString { "${it.min}°–${it.max}° (chuva ${it.rainProb}%)" }}\n")
            }
            com.seupacote.dynamicisland.data.NavState.info.value?.let { n ->
                append("NAVEGANDO (${n.appName}): ${n.distance} ${n.instruction} ${n.eta}\n")
            }
            val f = FocusTimer.state.value
            if (f.running) append("MODO FOCO: ativo, ${f.label()} ${if (f.mode == com.seupacote.dynamicisland.data.FocusMode.STOPWATCH) "decorridos" else "restantes"}\n")
            append("TAREFAS:\n")
            if (tasks.isEmpty()) append("- (nenhuma)\n")
            tasks.take(25).forEach { t ->
                append("- [${if (t.done) "x" else " "}] ${t.title} (${t.priority.label}")
                t.timeMinutes?.let { append(", %02d:%02d".format(it / 60, it % 60)) }
                if (t.daily) append(", diária")
                append(")\n")
            }
        }
    }
}
