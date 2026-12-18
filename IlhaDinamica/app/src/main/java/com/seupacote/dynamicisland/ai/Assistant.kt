package com.seupacote.dynamicisland.ai

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.ChatMessage
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.MediaState
import com.seupacote.dynamicisland.data.TaskPriority
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * A IA interativa da ilha: conversa (texto ou voz) e EXECUTA ações no celular.
 * A conversa é compartilhada entre a aba IA e a janelinha que abre pela ilha.
 */
object Assistant {
    val messages = mutableStateListOf<ChatMessage>()
    var loading by mutableStateOf(false)
        private set

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val actionLine = Regex("""^\s*@acao\s+(\{.*\})\s*$""", RegexOption.MULTILINE)

    /** Instruções para a IA pedir ações ao app. */
    private const val ACTIONS = """
Você pode EXECUTAR ações no celular. Para isso, além da resposta, escreva uma linha por ação, exatamente neste formato:
@acao {"tipo":"tarefa","titulo":"Comprar pão","hora":"18:30","diaria":false,"prioridade":"normal"}
@acao {"tipo":"concluir_tarefa","titulo":"Comprar pão"}
@acao {"tipo":"foco","minutos":25}
@acao {"tipo":"cronometro"}
@acao {"tipo":"parar_foco"}
@acao {"tipo":"evento","titulo":"Reunião com Ana","inicio":"2026-12-18T15:00","duracao":30}
@acao {"tipo":"musica","comando":"pausar"}   (comandos: tocar, pausar, proxima, anterior)
Regras: "hora" (HH:mm), "diaria" e "prioridade" (baixa, normal, alta) são opcionais. Use datas no formato AAAA-MM-DDTHH:mm.
Só peça ações quando o usuário quiser que algo seja feito. Nunca explique o formato @acao para o usuário; a resposta em si deve ser curta e natural, pois pode ser lida em voz alta."""

    /** Pesquisa um texto selecionado (com busca na web quando possível). */
    suspend fun search(context: Context, selected: String): String =
        ask(
            context,
            "Pesquise e explique de forma curta e clara: \"$selected\". Se for uma palavra, dê o significado; " +
                "se for um nome, lugar, produto ou assunto, diga o que é e o mais importante sobre ele.",
            webSearch = true
        )

    /** Envia [text] para a IA, executa as ações pedidas e devolve a resposta (sem as linhas de ação). */
    suspend fun ask(context: Context, text: String, webSearch: Boolean = false): String {
        val clean = text.trim()
        if (clean.isEmpty() || loading) return ""
        messages += ChatMessage(true, clean)
        loading = true
        IslandStateManager.react(AnimKind.LOOK_AROUND) // "pensando"

        val settings = Graph.settings.state.value
        val result = AiClient.chat(settings, Persona.prompt(settings) + "\n" + ACTIONS, messages.toList().takeLast(20), webSearch)
        loading = false

        return result.fold(
            onSuccess = { raw ->
                val done = actionLine.findAll(raw).mapNotNull { m ->
                    runCatching { execute(context, json.parseToJsonElement(m.groupValues[1]).jsonObject) }.getOrNull()
                }.toList()
                val reply = raw.replace(actionLine, "").trim()
                val full = listOf(reply, done.joinToString("\n")).filter { it.isNotBlank() }.joinToString("\n\n")
                messages += ChatMessage(false, full.ifBlank { "Feito!" })
                IslandStateManager.react(if (done.isNotEmpty()) AnimKind.HAPPY else AnimKind.MESSAGE)
                reply.ifBlank { done.joinToString(". ") }
            },
            onFailure = {
                val msg = it.message ?: "Erro desconhecido"
                messages += ChatMessage(false, msg, isError = true)
                IslandStateManager.react(AnimKind.SURPRISED)
                msg
            }
        )
    }

    fun clear() = messages.clear()

    // ---------------- Ações ----------------

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull

    private fun parseTime(hhmm: String?): Int? {
        val parts = hhmm?.split(":") ?: return null
        val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    /** Executa uma ação e devolve uma confirmação curta (ou null se não reconhecida). */
    private fun execute(context: Context, a: JsonObject): String? {
        return when (a.str("tipo")?.lowercase()) {
            "tarefa" -> {
                val title = a.str("titulo")?.takeIf { it.isNotBlank() } ?: return null
                val time = parseTime(a.str("hora"))
                val daily = a["diaria"]?.jsonPrimitive?.booleanOrNull ?: false
                val priority = when (a.str("prioridade")?.lowercase()) {
                    "alta" -> TaskPriority.HIGH
                    "baixa" -> TaskPriority.LOW
                    else -> TaskPriority.NORMAL
                }
                Graph.tasks.add(title, priority, timeMinutes = time, daily = daily)
                "✅ Tarefa criada: $title" + (time?.let { " às %02d:%02d".format(it / 60, it % 60) } ?: "") +
                    (if (daily) " (todo dia)" else "")
            }
            "concluir_tarefa" -> {
                val title = a.str("titulo")?.lowercase() ?: return null
                val task = Graph.tasks.tasks.value.firstOrNull { !it.done && it.title.lowercase().contains(title) }
                    ?: return "⚠️ Não achei a tarefa \"$title\""
                Graph.tasks.toggle(task.id)
                "✅ Concluída: ${task.title}"
            }
            "foco" -> {
                val min = a["minutos"]?.jsonPrimitive?.intOrNull?.coerceIn(1, 240) ?: Graph.settings.state.value.focusMinutes
                FocusTimer.start(min)
                "⏱️ Foco de $min min iniciado"
            }
            "cronometro" -> {
                FocusTimer.startStopwatch()
                "⏱️ Cronômetro iniciado"
            }
            "parar_foco" -> {
                FocusTimer.stop()
                "⏹️ Cronômetro parado"
            }
            "evento" -> {
                val title = a.str("titulo") ?: return null
                val start = runCatching { LocalDateTime.parse(a.str("inicio")) }.getOrNull() ?: return null
                val minutes = a["duracao"]?.jsonPrimitive?.intOrNull ?: 60
                val begin = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                // Abre a agenda já preenchida: você só confirma
                val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, title)
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + minutes * 60_000L)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
                "📅 Evento pronto para salvar: $title (${"%02d/%02d %02d:%02d".format(start.dayOfMonth, start.monthValue, start.hour, start.minute)})"
            }
            "musica" -> {
                when (a.str("comando")?.lowercase()) {
                    "tocar", "pausar" -> MediaState.playPause()
                    "proxima", "próxima" -> MediaState.next()
                    "anterior" -> MediaState.previous()
                    else -> return null
                }
                "🎵 Ok"
            }
            else -> null
        }
    }
}
