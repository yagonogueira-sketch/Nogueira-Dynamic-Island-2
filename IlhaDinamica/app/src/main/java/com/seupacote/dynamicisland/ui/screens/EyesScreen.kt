package com.seupacote.dynamicisland.ui.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.EyeSettings
import com.seupacote.dynamicisland.data.EyeShape
import com.seupacote.dynamicisland.data.EyeStyle
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandPosition
import com.seupacote.dynamicisland.data.IslandStateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Cores para a íris / brilho dos olhos. */
private val EyePalette = listOf(
    0xFF4CF0B0, 0xFF00E5FF, 0xFF42A5F5, 0xFF7C4DFF, 0xFFE040FB, 0xFFFF4081,
    0xFFFF5252, 0xFFFF9100, 0xFFFFD740, 0xFF76FF03, 0xFFFFFFFF,
)
private val EyeAccentPalette = listOf(
    0xFFE9FFF6, 0xFFFFFFFF, 0xFFB2EBF2, 0xFFE1BEE7, 0xFFFFE0B2, 0xFF7C4DFF, 0xFF00E5FF, 0xFFFFD740, 0xFF212121,
)

/** Aba Olhos: estilo, cores e animações dos olhos + aparência da ilha. */
@Composable
fun EyesScreen() {
    val ctx = LocalContext.current
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    val e = s.eyes
    var tick by remember { mutableIntStateOf(0) }
    var kind by remember { mutableStateOf(AnimKind.MESSAGE) }

    fun eyes(transform: (EyeSettings) -> EyeSettings) = Graph.settings.update { it.copy(eyes = transform(it.eyes)) }
    fun play(k: AnimKind) {
        kind = k
        tick++
        IslandStateManager.react(k)
    }

    var pending by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }
    LaunchedEffect(pending) {
        val uri = pending ?: return@LaunchedEffect
        val path = withContext(Dispatchers.IO) { importIris(ctx, uri) }
        if (path != null) eyes { it.copy(style = EyeStyle.CUSTOM, customIrisPath = path) }
        else Toast.makeText(ctx, "Não consegui usar essa imagem.", Toast.LENGTH_SHORT).show()
        pending = null
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader("Olhos", "Estilo, cores e animações")

        SectionCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                EyesPreview(s, tick, kind, width = 200.dp, height = 110.dp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Testar animação", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    AnimKind.MESSAGE to "Mensagem",
                    AnimKind.ALERT to "Reunião",
                    AnimKind.HAPPY to "Feliz",
                    AnimKind.WINK_RIGHT to "Piscadinha",
                    AnimKind.ANGRY to "Bravo",
                    AnimKind.SURPRISED to "Surpreso",
                    AnimKind.SLEEPY to "Sono",
                    AnimKind.DIZZY to "Tonto",
                    AnimKind.LOOK_AROUND to "Olhar em volta",
                ).forEach { (k, label) -> AssistChip(onClick = { play(k) }, label = { Text(label) }) }
            }
        }

        SectionCard("Estilo") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EyeStyle.entries.forEach { st ->
                    FilterChip(
                        selected = e.style == st,
                        onClick = {
                            if (st == EyeStyle.CUSTOM && e.customIrisPath == null) picker.launch(arrayOf("image/*"))
                            else { eyes { it.copy(style = st) }; play(AnimKind.MESSAGE) }
                        },
                        label = { Text(st.label + if (st.rotates) " ↻" else "") }
                    )
                }
            }
            if (e.style == EyeStyle.CUSTOM) {
                Spacer(Modifier.height(6.dp))
                AssistChip(onClick = { picker.launch(arrayOf("image/*")) }, label = { Text("Trocar imagem da íris") })
            }
            if (e.style != EyeStyle.ROBOT) {
                Spacer(Modifier.height(10.dp))
                Text("Formato", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EyeShape.entries.forEach { sh ->
                        FilterChip(selected = e.shape == sh, onClick = { eyes { it.copy(shape = sh) } }, label = { Text(sh.label) })
                    }
                }
            }
            if (e.style.rotates) {
                SettingSlider("Velocidade do giro", e.spinRpm, 1..30, " rpm") { v -> eyes { it.copy(spinRpm = v) } }
                Text(
                    "Gira devagar e acelera quando chega mensagem.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionCard("Cores dos olhos") {
            ColorSwatches(if (e.style == EyeStyle.ROBOT) "Brilho" else "Íris", EyePalette, e.irisColor) { c -> eyes { it.copy(irisColor = c) } }
            ColorSwatches(if (e.style == EyeStyle.ROBOT) "Centro" else "Detalhes", EyeAccentPalette, e.accentColor) { c -> eyes { it.copy(accentColor = c) } }
            SettingSwitch("Brilho em volta", null, e.glow) { v -> eyes { it.copy(glow = v) } }
            if (e.style != EyeStyle.ROBOT) {
                SettingSwitch("Fundo do olho escuro", "Desligado: olho branco clássico", e.darkSclera) { v -> eyes { it.copy(darkSclera = v) } }
            }
        }

        SectionCard("Comportamento dos olhos") {
            SettingSwitch("Piscar", null, e.blink) { v -> eyes { it.copy(blink = v) } }
            SettingSwitch("Seguir o movimento do celular", "Incline o celular e os olhos acompanham", e.followMotion) { v ->
                eyes { it.copy(followMotion = v) }
            }
            SettingSwitch(
                "Reagir ao que você faz",
                "Surpreso no carregador e na câmera, sono de madrugada, bravo com toques repetidos",
                s.ambientReactions
            ) { v -> Graph.settings.update { it.copy(ambientReactions = v) } }
            SettingSwitch("Ficar tonto ao chacoalhar", null, s.shakeReaction) { v -> Graph.settings.update { it.copy(shakeReaction = v) } }
            SettingSwitch("Vibrar ao reagir", null, s.haptics) { v -> Graph.settings.update { it.copy(haptics = v) } }
        }

        SectionCard("Tela bloqueada") {
            SettingSwitch(
                "Mostrar os olhos",
                "Olhando para frente, sem nenhuma notificação (requer “Olhos na tela bloqueada” no Início)",
                s.lockScreenEyes
            ) { v -> Graph.settings.update { it.copy(lockScreenEyes = v) } }
            SettingSwitch(
                "Reagir à senha",
                "Sorri quando acerta, fica bravo quando erra e pisca o olho direito ao desbloquear (requer “Reagir à senha” no Início)",
                s.passwordReactions
            ) { v -> Graph.settings.update { it.copy(passwordReactions = v) } }
        }

        SectionCard("Ilha: cores") {
            ColorSwatches("Fundo", IslandBgPalette, s.islandColor) { c -> Graph.settings.update { it.copy(islandColor = c) } }
            ColorSwatches("Destaque", AccentPalette, s.accentColor) { c -> Graph.settings.update { it.copy(accentColor = c) } }
            ColorSwatches("Texto", TextPalette, s.textColor) { c -> Graph.settings.update { it.copy(textColor = c) } }
            SettingSwitch("Borda brilhante", null, s.outlineGlow) { v -> Graph.settings.update { it.copy(outlineGlow = v) } }
        }

        SectionCard("Ilha: efeitos") {
            SettingSwitch("Notas musicais de fundo", "Notas passando na ilha enquanto toca música", s.musicNotes) { v ->
                Graph.settings.update { it.copy(musicNotes = v) }
            }
            SettingSwitch("Assistir vídeos", "Com filme ou vídeo tocando, a ilha diminui e os olhos olham para baixo", s.watchVideos) { v ->
                Graph.settings.update { it.copy(watchVideos = v) }
            }
            SettingSwitch("Progresso de download", "A borda da ilha carrega junto com a porcentagem do download", s.downloadProgress) { v ->
                Graph.settings.update { it.copy(downloadProgress = v) }
            }
            SettingSwitch("Letras caindo (Matrix)", "Fundo de letras caindo durante o download", s.matrixEffect) { v ->
                Graph.settings.update { it.copy(matrixEffect = v) }
            }
            SettingSwitch(
                "Pesquisar texto selecionado",
                "Ao selecionar uma palavra ou frase, a ilha pergunta se você quer pesquisar com a IA (requer o serviço de acessibilidade)",
                s.selectionSearch
            ) { v -> Graph.settings.update { it.copy(selectionSearch = v) } }
        }

        SectionCard("Ilha: tamanho e posição") {
            SettingSlider("Altura da pílula", s.collapsedSizeDp, 24..48, " dp") { v -> Graph.settings.update { it.copy(collapsedSizeDp = v) } }
            SettingSlider("Largura do aviso", s.peekWidthDp, 220..380, " dp") { v -> Graph.settings.update { it.copy(peekWidthDp = v) } }
            SettingSlider("Largura do card", s.expandedWidthDp, 300..420, " dp") { v -> Graph.settings.update { it.copy(expandedWidthDp = v) } }
            SettingSwitch(
                "Adaptar ao aparelho",
                "Ajusta o tamanho da ilha à tela de qualquer celular ou tablet",
                s.autoScale
            ) { v -> Graph.settings.update { it.copy(autoScale = v) } }
            Text("Posição", style = MaterialTheme.typography.bodyLarge)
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
            SettingSwitch("Abaixo da barra de status", "Logo abaixo do relógio, câmera e bateria", s.belowStatusBar) { v ->
                Graph.settings.update { it.copy(belowStatusBar = v) }
            }
            SettingSlider("Distância extra do topo", s.offsetYDp, 0..120, " dp") { v -> Graph.settings.update { it.copy(offsetYDp = v) } }
            SettingSlider("Deslocamento horizontal", s.offsetXDp, -160..160, " dp") { v -> Graph.settings.update { it.copy(offsetXDp = v) } }
        }

        SectionCard("Ilha: tempo") {
            SettingSlider("Tempo do aviso", s.peekDurationSec, 2..15, " s") { v -> Graph.settings.update { it.copy(peekDurationSec = v) } }
            SettingSlider("Fechar o card após", s.expandedTimeoutSec, 5..60, " s") { v -> Graph.settings.update { it.copy(expandedTimeoutSec = v) } }
            SettingSwitch(
                "Esconder quando ociosa",
                "Só aparece com aviso, música ou cronômetro",
                s.hideWhenIdle
            ) { v -> Graph.settings.update { it.copy(hideWhenIdle = v) } }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Copia a imagem da íris escolhida para a pasta privada do app. */
private fun importIris(ctx: Context, uri: Uri): String? = try {
    val dir = File(ctx.filesDir, "eyes").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val out = File(dir, "iris_${System.currentTimeMillis()}.img")
    val input = ctx.contentResolver.openInputStream(uri)
    if (input == null) null else {
        input.use { inp -> out.outputStream().use { inp.copyTo(it) } }
        out.absolutePath
    }
} catch (e: Exception) {
    null
}
