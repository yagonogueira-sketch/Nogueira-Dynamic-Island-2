package com.seupacote.dynamicisland.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AiProvider
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandSettings
import kotlinx.coroutines.delay

/** Aba IA: conversa interativa (texto/voz, com ações) + configuração do Gemini/Claude. */
@Composable
fun AiScreen() {
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    var showConfig by rememberSaveable { mutableStateOf(false) }
    val hasKey = when (s.aiProvider) {
        AiProvider.GEMINI -> s.geminiKey.isNotBlank()
        AiProvider.CLAUDE -> s.claudeKey.isNotBlank()
    }
    LaunchedEffect(hasKey) { if (!hasKey) showConfig = true }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ScreenHeader("IA", "Fale ou escreva: ela organiza, lembra e executa") }
            IconButton(onClick = { showConfig = !showConfig }) { Icon(Icons.Rounded.Key, "Configurar") }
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
        Spacer(Modifier.height(8.dp))
        AssistantPanel(Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp))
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
        NameField(s.assistantName)
        SettingSwitch(
            "Responder em voz",
            "A IA lê as respostas em voz alta",
            s.voiceReplies
        ) { v -> Graph.settings.update { it.copy(voiceReplies = v) } }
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

@Composable
private fun NameField(value: String) {
    var text by remember { mutableStateOf(value) }
    LaunchedEffect(text) {
        delay(600)
        if (text.isNotBlank() && text.trim() != value) Graph.settings.update { it.copy(assistantName = text.trim()) }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.take(20) },
        label = { Text("Nome da IA") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
}
