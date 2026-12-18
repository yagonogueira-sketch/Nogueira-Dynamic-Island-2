package com.seupacote.dynamicisland.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.ai.Assistant
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.ChatMessage
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import kotlinx.coroutines.launch
import java.util.Locale

/** Voz da IA (TextToSpeech em português), liberada quando a tela sai. */
@Composable
fun rememberTts(context: Context): TextToSpeech? {
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("pt", "BR")
                tts = engine
            }
        }
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }
    return tts
}

private val suggestions = listOf(
    "O que eu tenho hoje?",
    "Planeje meu dia",
    "Inicie um foco de 25 minutos",
    "Me lembre de beber água às 15h",
    "Crie uma tarefa diária de alongar às 10h",
    "Pausa a música",
)

/**
 * Conversa com a IA interativa: texto ou voz, respostas faladas e ações executadas.
 * Usado na aba IA e na janelinha aberta pela ilha.
 */
@Composable
fun AssistantPanel(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    autoVoice: Boolean = false,
    autoSearch: String? = null,
    onClose: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val settings by Graph.settings.state.collectAsStateWithLifecycle()
    val reaction by IslandStateManager.reaction.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    val tts = rememberTts(ctx)

    fun speak(reply: String) {
        if (Graph.settings.state.value.voiceReplies && reply.isNotBlank()) {
            tts?.speak(reply.replace(Regex("[*#_`]"), ""), TextToSpeech.QUEUE_FLUSH, null, "ilha-${System.currentTimeMillis()}")
        }
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || Assistant.loading) return
        input = ""
        tts?.stop()
        scope.launch { speak(Assistant.ask(ctx, clean)) }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) send(text)
    }

    fun listen() {
        tts?.stop()
        IslandStateManager.react(AnimKind.SURPRISED) // os olhos "prestam atenção"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale com ${settings.assistantName}")
        try {
            voiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "Reconhecimento de voz indisponível neste aparelho.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) { if (autoVoice) listen() }
    // Pesquisa do texto selecionado (vinda da ilha ou do menu "Perguntar à Ilha")
    LaunchedEffect(autoSearch) {
        val q = autoSearch?.trim()
        if (!q.isNullOrEmpty()) speak(Assistant.search(ctx, q))
    }
    LaunchedEffect(Assistant.messages.size) {
        if (Assistant.messages.isNotEmpty()) listState.animateScrollToItem(Assistant.messages.size - 1)
    }

    Column(modifier) {
        // Cabeçalho com os olhos reagindo
        Row(verticalAlignment = Alignment.CenterVertically) {
            EyesPreview(settings, reaction.tick, reaction.kind, width = 72.dp, height = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(settings.assistantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (Assistant.loading) "Pensando…" else "Pergunte ou peça algo",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { Graph.settings.update { it.copy(voiceReplies = !it.voiceReplies) } }) {
                Icon(if (settings.voiceReplies) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, "Respostas em voz")
            }
            IconButton(onClick = { Assistant.clear(); tts?.stop() }) { Icon(Icons.Rounded.DeleteSweep, "Limpar conversa") }
            if (onClose != null) IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Fechar") }
        }

        Spacer(Modifier.size(8.dp))
        LazyColumn(
            state = listState,
            modifier = if (compact) Modifier.fillMaxWidth().weight(1f, fill = false) else Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(Assistant.messages) { m -> Bubble(m) }
            if (Assistant.loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(6.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("${settings.assistantName} está pensando…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (Assistant.messages.isEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { s -> AssistChip(onClick = { send(s) }, label = { Text(s) }) }
            }
        }

        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Mensagem para ${settings.assistantName}…") },
                shape = RoundedCornerShape(22.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(input) }),
            )
            Spacer(Modifier.width(6.dp))
            if (input.isBlank()) {
                FilledIconButton(onClick = { listen() }, enabled = !Assistant.loading) {
                    Icon(Icons.Rounded.Mic, "Falar")
                }
            } else {
                FilledTonalIconButton(onClick = { send(input) }, enabled = !Assistant.loading) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Enviar")
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    val isUser = m.fromUser
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
        val bg = when {
            m.isError -> MaterialTheme.colorScheme.errorContainer
            isUser -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
        SelectionContainer {
            Text(
                m.text,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp, topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp
                        )
                    )
                    .background(bg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (m.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
