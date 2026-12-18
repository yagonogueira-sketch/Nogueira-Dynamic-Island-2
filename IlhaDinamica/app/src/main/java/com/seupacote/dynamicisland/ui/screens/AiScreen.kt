package com.seupacote.dynamicisland.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.ai.AiClient
import com.seupacote.dynamicisland.characters.CUSTOM_CHARACTER_ID
import com.seupacote.dynamicisland.characters.CharacterAvatar
import com.seupacote.dynamicisland.characters.Characters
import com.seupacote.dynamicisland.data.AiProvider
import com.seupacote.dynamicisland.data.ChatMessage
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.IslandStateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Conversa mantida em memória enquanto o app estiver aberto. */
private object ChatStore {
    val messages = mutableStateListOf<ChatMessage>()
    var loading by mutableStateOf(false)
}

@Composable
fun AiScreen() {
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    var showConfig by rememberSaveable { mutableStateOf(false) }
    var replyTick by remember { mutableIntStateOf(0) }

    val hasKey = when (s.aiProvider) {
        AiProvider.GEMINI -> s.geminiKey.isNotBlank()
        AiProvider.CLAUDE -> s.claudeKey.isNotBlank()
    }
    LaunchedEffect(hasKey) { if (!hasKey) showConfig = true }
    LaunchedEffect(ChatStore.messages.size) {
        if (ChatStore.messages.isNotEmpty()) listState.animateScrollToItem(ChatStore.messages.size - 1)
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || ChatStore.loading) return
        ChatStore.messages += ChatMessage(true, clean)
        ChatStore.loading = true
        scope.launch {
            val settings = Graph.settings.state.value
            val result = AiClient.chat(settings, Characters.personaFor(settings), ChatStore.messages.toList().takeLast(20))
            ChatStore.messages += result.fold(
                onSuccess = { ChatMessage(false, it) },
                onFailure = { ChatMessage(false, it.message ?: "Erro desconhecido", isError = true) }
            )
            ChatStore.loading = false
            replyTick++
            IslandStateManager.poke()
        }
    }

    val name = if (s.characterId == CUSTOM_CHARACTER_ID) s.customCharacterName else Characters.byId(s.characterId).name

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ScreenHeader("IA", "Converse com $name via ${s.aiProvider.label}") }
            IconButton(onClick = { showConfig = !showConfig }) { Icon(Icons.Rounded.Key, "Configurar") }
            IconButton(onClick = { ChatStore.messages.clear() }) { Icon(Icons.Rounded.DeleteSweep, "Limpar conversa") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProvider.entries.forEach { p ->
                FilterChip(
                    selected = s.aiProvider == p,
                    onClick = { Graph.settings.update { it.copy(aiProvider = p) } },
                    label = { Text(p.label) }
                )
            }
        }

        AnimatedVisibility(showConfig) { AiConfig(s) }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (ChatStore.messages.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(96.dp).clip(RoundedCornerShape(48.dp)).background(Color(s.islandColor)),
                            contentAlignment = Alignment.Center
                        ) { CharacterAvatar(s, 76.dp, replyTick) }
                        Spacer(Modifier.height(12.dp))
                        Text("Oi! Sou $name. Como posso ajudar?", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            itemsIndexed(ChatStore.messages) { i, m ->
                Bubble(m, s, if (i == ChatStore.messages.lastIndex && !m.fromUser) replyTick else 0)
            }
            if (ChatStore.loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("$name está pensando…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Atalhos
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(onClick = { send(summaryPrompt()) }, label = { Text("Resumir notificações") })
            AssistChip(onClick = { send(tasksPrompt()) }, label = { Text("Organizar tarefas") })
            AssistChip(onClick = { send("Me conte uma curiosidade geek rápida!") }, label = { Text("Curiosidade geek") })
        }

        Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Mensagem para $name…") },
                shape = RoundedCornerShape(22.dp),
                maxLines = 4,
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { send(input); input = "" },
                enabled = input.isNotBlank() && !ChatStore.loading
            ) { Icon(Icons.AutoMirrored.Rounded.Send, "Enviar") }
        }
    }
}

private fun summaryPrompt(): String {
    val items = IslandStateManager.history.value.filterNot { it.isDemo }.take(15)
    if (items.isEmpty()) return "Ainda não recebi notificações. Me dê uma dica de produtividade curta."
    val list = items.joinToString("\n") { "- [${it.appName}] ${it.title}: ${it.text.take(160)}" }
    return "Resuma de forma bem curta minhas notificações recentes e diga o que parece mais importante:\n$list"
}

private fun tasksPrompt(): String {
    val pending = Graph.tasks.tasks.value.filterNot { it.done }
    if (pending.isEmpty()) return "Não tenho tarefas pendentes. Sugira 3 ideias de tarefas legais para hoje."
    val list = pending.joinToString("\n") { "- (${it.priority.label}) ${it.title}" }
    return "Me ajude a organizar estas tarefas por ordem de execução, com uma dica curta para cada:\n$list"
}

@Composable
private fun Bubble(m: ChatMessage, s: IslandSettings, tick: Int) {
    val isUser = m.fromUser
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(Color(s.islandColor)),
                contentAlignment = Alignment.Center
            ) { CharacterAvatar(s, 26.dp, tick) }
            Spacer(Modifier.width(6.dp))
        }
        val bg = when {
            m.isError -> MaterialTheme.colorScheme.errorContainer
            isUser -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
        SelectionContainer {
            Text(
                m.text,
                modifier = Modifier
                    .widthIn(max = 290.dp)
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

@Composable
private fun AiConfig(s: IslandSettings) {
    val ctx = LocalContext.current
    SectionCard("Configurar ${s.aiProvider.label}") {
        when (s.aiProvider) {
            AiProvider.GEMINI -> {
                KeyField("Chave da API do Gemini", s.geminiKey) { v -> Graph.settings.update { it.copy(geminiKey = v) } }
                ModelField(AiProvider.GEMINI, s.geminiModel) { v -> Graph.settings.update { it.copy(geminiModel = v) } }
                TextButton(onClick = {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                }) { Text("Obter chave no Google AI Studio") }
            }
            AiProvider.CLAUDE -> {
                KeyField("Chave da API do Claude", s.claudeKey) { v -> Graph.settings.update { it.copy(claudeKey = v) } }
                ModelField(AiProvider.CLAUDE, s.claudeModel) { v -> Graph.settings.update { it.copy(claudeModel = v) } }
                TextButton(onClick = {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.anthropic.com/settings/keys")))
                }) { Text("Obter chave no Console da Anthropic") }
            }
        }
        SettingSwitch(
            "Falar como o personagem",
            "A IA responde com a personalidade do personagem escolhido",
            s.useCharacterPersona
        ) { v -> Graph.settings.update { it.copy(useCharacterPersona = v) } }
        Text(
            "As chaves ficam salvas apenas neste aparelho.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun KeyField(label: String, value: String, onSave: (String) -> Unit) {
    var text by remember(label) { mutableStateOf(value) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        delay(500)
        if (text.trim() != value) onSave(text.trim())
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
            }
        }
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ModelField(provider: AiProvider, value: String, onSave: (String) -> Unit) {
    var text by remember(provider) { mutableStateOf(value) }
    LaunchedEffect(text) {
        delay(500)
        if (text.isNotBlank() && text.trim() != value) onSave(text.trim())
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Modelo") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        supportingText = { Text("Pode trocar quando sair um modelo novo", fontWeight = FontWeight.Normal) }
    )
}
