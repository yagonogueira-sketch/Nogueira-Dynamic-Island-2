package com.seupacote.dynamicisland.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.characters.CUSTOM_CHARACTER_ID
import com.seupacote.dynamicisland.characters.CharacterAvatar
import com.seupacote.dynamicisland.characters.Characters
import com.seupacote.dynamicisland.data.CustomCharacterType
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandPosition
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.Reaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun StyleScreen() {
    val settings by Graph.settings.state.collectAsStateWithLifecycle()
    val s = settings

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader("Estilo", "Personagem, cores, tamanho e posição")

        SectionCard("Personagem") {
            Text(
                "Toque para escolher. Cada um tem sua própria animação ao chegar notificação.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            val ticks = remember { mutableStateMapOf<String, Int>() }
            Characters.all.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { def ->
                        CharacterCell(
                            modifier = Modifier.weight(1f),
                            settings = s,
                            id = def.id,
                            name = def.name,
                            genre = def.genre,
                            selected = s.characterId == def.id,
                            tick = ticks[def.id] ?: 0,
                        ) {
                            ticks[def.id] = (ticks[def.id] ?: 0) + 1
                            Graph.settings.update { it.copy(characterId = def.id) }
                            IslandStateManager.poke()
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        TeamCard(s)

        CustomCharacterCard(s)

        SectionCard("Cores") {
            ColorSwatches("Fundo da ilha", IslandBgPalette, s.islandColor) { c -> Graph.settings.update { it.copy(islandColor = c) } }
            ColorSwatches("Cor de destaque", AccentPalette, s.accentColor) { c -> Graph.settings.update { it.copy(accentColor = c) } }
            ColorSwatches("Texto", TextPalette, s.textColor) { c -> Graph.settings.update { it.copy(textColor = c) } }
            SettingSwitch("Borda brilhante", "Pulsa na cor de destaque quando chega notificação", s.outlineGlow) { v ->
                Graph.settings.update { it.copy(outlineGlow = v) }
            }
        }

        SectionCard("Tamanho") {
            SettingSlider("Bolinha (minimizada)", s.collapsedSizeDp, 26..60, " dp") { v -> Graph.settings.update { it.copy(collapsedSizeDp = v) } }
            SettingSlider("Largura da pílula", s.peekWidthDp, 200..380, " dp") { v -> Graph.settings.update { it.copy(peekWidthDp = v) } }
            SettingSlider("Altura da pílula", s.peekHeightDp, 40..76, " dp") { v -> Graph.settings.update { it.copy(peekHeightDp = v) } }
            SettingSlider("Largura expandida", s.expandedWidthDp, 280..420, " dp") { v -> Graph.settings.update { it.copy(expandedWidthDp = v) } }
        }

        SectionCard("Posição") {
            Text("Lugar da ilha no topo da tela", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = s.position == pos,
                        onClick = { Graph.settings.update { it.copy(position = pos) } },
                        label = { Text(pos.label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Ajuste até a bolinha ficar em volta da câmera frontal. Muda ao vivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingSlider("Distância do topo", s.offsetYDp, 0..120, " dp") { v -> Graph.settings.update { it.copy(offsetYDp = v) } }
            SettingSlider("Deslocamento horizontal", s.offsetXDp, -160..160, " dp") { v -> Graph.settings.update { it.copy(offsetXDp = v) } }
        }

        SectionCard("Comportamento") {
            SettingSlider("Tempo da pílula", s.peekDurationSec, 2..12, " s") { v -> Graph.settings.update { it.copy(peekDurationSec = v) } }
            SettingSlider("Fechar expandida após", s.expandedTimeoutSec, 5..60, " s") { v -> Graph.settings.update { it.copy(expandedTimeoutSec = v) } }
            SettingSwitch("Vibrar ao reagir", null, s.haptics) { v -> Graph.settings.update { it.copy(haptics = v) } }
            SettingSwitch("Mostrar tarefas na ilha", null, s.showTasksInIsland) { v -> Graph.settings.update { it.copy(showTasksInIsland = v) } }
            SettingSwitch(
                "Esconder quando ociosa",
                "A bolinha some e a ilha só aparece quando chega notificação (também com a tela desbloqueada)",
                s.hideWhenIdle
            ) { v -> Graph.settings.update { it.copy(hideWhenIdle = v) } }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Modo equipe: 3 personagens aparecem juntos nas mensagens de grupo do WhatsApp. */
@Composable
private fun TeamCard(s: IslandSettings) {
    var tick by remember { mutableIntStateOf(0) }
    val options = Characters.all.map { it.id to it.name } +
        (if (s.customCharacterPath != null) listOf(CUSTOM_CHARACTER_ID to s.customCharacterName) else emptyList())
    val slots = (s.groupCharacterIds + listOf("tece", "pulinho", "tita")).take(3)

    SectionCard("Equipe nos grupos do WhatsApp") {
        SettingSwitch(
            "Mostrar a equipe",
            "Quando a mensagem vier de um grupo, 3 personagens aparecem juntos",
            s.groupModeEnabled
        ) { v -> Graph.settings.update { it.copy(groupModeEnabled = v) } }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(Color(s.islandColor))
                .clickable { tick++ }
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                slots.forEachIndexed { i, id ->
                    CharacterAvatar(s, 48.dp, tick, characterIdOverride = id, reactionDelayMs = i * 220L)
                }
            }
        }
        Text(
            "Toque na prévia para ver a animação.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        slots.forEachIndexed { slot, selectedId ->
            Spacer(Modifier.height(10.dp))
            Text("Personagem ${slot + 1}", style = MaterialTheme.typography.labelLarge)
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                options.forEach { (id, name) ->
                    FilterChip(
                        selected = selectedId == id,
                        onClick = {
                            Graph.settings.update { cur ->
                                val list = (cur.groupCharacterIds + listOf("tece", "pulinho", "tita")).take(3).toMutableList()
                                list[slot] = id
                                cur.copy(groupCharacterIds = list)
                            }
                            tick++
                        },
                        label = { Text(name) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterCell(
    modifier: Modifier,
    settings: IslandSettings,
    id: String,
    name: String,
    genre: String,
    selected: Boolean,
    tick: Int,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(27.dp)).background(Color(settings.islandColor)),
            contentAlignment = Alignment.Center
        ) {
            CharacterAvatar(settings, 44.dp, tick, characterIdOverride = id)
        }
        Spacer(Modifier.height(6.dp))
        Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
        Text(
            genre, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp
        )
    }
}

@Composable
private fun CustomCharacterCard(s: IslandSettings) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(s.customCharacterName) }
    var persona by remember { mutableStateOf(s.customPersona) }

    // Salva os campos de texto com um pequeno atraso (debounce)
    LaunchedEffect(name, persona) {
        delay(600)
        if (name != s.customCharacterName || persona != s.customPersona) {
            Graph.settings.update { it.copy(customCharacterName = name.ifBlank { "Meu personagem" }, customPersona = persona) }
        }
    }

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingUri = uri }
    LaunchedEffect(pendingUri) {
        val uri = pendingUri ?: return@LaunchedEffect
        val result = withContext(Dispatchers.IO) { importCharacter(ctx, uri) }
        if (result != null) {
            Graph.settings.update {
                it.copy(
                    characterId = CUSTOM_CHARACTER_ID,
                    customCharacterPath = result.first,
                    customCharacterType = result.second
                )
            }
            tick++
        } else {
            Toast.makeText(ctx, "Arquivo não suportado. Use PNG, JPG, WEBP ou Lottie (.json).", Toast.LENGTH_LONG).show()
        }
        pendingUri = null
    }

    SectionCard("Personagem personalizado") {
        Text(
            "Use a imagem ou animação Lottie (.json) do personagem que você quiser: anime, HQ, desenho, games…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(s.islandColor))
                    .border(
                        if (s.characterId == CUSTOM_CHARACTER_ID) 2.dp else 0.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(32.dp)
                    )
                    .clickable {
                        if (s.customCharacterPath != null) {
                            Graph.settings.update { it.copy(characterId = CUSTOM_CHARACTER_ID) }
                            tick++
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (s.customCharacterPath != null) {
                    CharacterAvatar(s, 52.dp, tick, characterIdOverride = CUSTOM_CHARACTER_ID)
                } else {
                    Text("?", color = Color.White, fontSize = 24.sp)
                }
            }
            Spacer(Modifier.width(14.dp))
            FilledTonalButton(onClick = { picker.launch(arrayOf("image/*", "application/json", "application/octet-stream")) }) {
                Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Importar")
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Nome") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = persona, onValueChange = { persona = it },
            label = { Text("Personalidade para a IA (opcional)") },
            placeholder = { Text("Ex.: Você é um herói confiante que fala com bordões épicos…") },
            modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4
        )
        Spacer(Modifier.height(12.dp))
        Text("Animação de reação", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Reaction.entries.forEach { r ->
                FilterChip(
                    selected = s.customReaction == r,
                    onClick = { Graph.settings.update { it.copy(customReaction = r) }; tick++ },
                    label = { Text(r.label) }
                )
            }
        }
    }
}

/** Copia o arquivo escolhido para a pasta privada do app. Retorna (caminho, tipo). */
private fun importCharacter(ctx: Context, uri: Uri): Pair<String, CustomCharacterType>? {
    return try {
        val resolver = ctx.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }.orEmpty().lowercase()

        val type = when {
            mime.startsWith("image/") -> CustomCharacterType.IMAGE
            mime.contains("json") || displayName.endsWith(".json") -> CustomCharacterType.LOTTIE
            else -> null
        } ?: return null

        val dir = File(ctx.filesDir, "characters").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val ext = if (type == CustomCharacterType.LOTTIE) "json" else "img"
        val out = File(dir, "custom_${System.currentTimeMillis()}.$ext")
        val input = resolver.openInputStream(uri) ?: return null
        input.use { inp -> out.outputStream().use { inp.copyTo(it) } }
        out.absolutePath to type
    } catch (e: Exception) {
        null
    }
}
