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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.ChristmasStyle
import com.seupacote.dynamicisland.data.CostumePick
import com.seupacote.dynamicisland.data.DeviceType
import com.seupacote.dynamicisland.data.GlassesFrame
import com.seupacote.dynamicisland.data.GlassesLens
import com.seupacote.dynamicisland.data.Holidays
import com.seupacote.dynamicisland.data.WeatherState
import com.seupacote.dynamicisland.data.IslandBackground
import com.seupacote.dynamicisland.data.EyeSettings
import com.seupacote.dynamicisland.data.EyeShape
import com.seupacote.dynamicisland.data.EyeStyle
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandPosition
import com.seupacote.dynamicisland.data.IslandStateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Cores para a íris / brilho dos olhos. */
private val EyePalette = listOf(
    0xFF4CF0B0, 0xFF00E5FF, 0xFF42A5F5, 0xFF7C4DFF, 0xFFE040FB, 0xFFFF4081,
    0xFFFF5252, 0xFFFF9100, 0xFFFFD740, 0xFF76FF03, 0xFFFFFFFF,
    // castanho, azul e verde (cores de olho)
    0xFF8D5524, 0xFF5D3A1A, 0xFF1E88E5, 0xFF0D47A1, 0xFF43A047, 0xFF1B5E20,
)
/** Cores da armação dos óculos. */
private val GlassesFramePalette = listOf(
    0xFF111214, 0xFFB0BEC5, 0xFFD4AF37, 0xFF8D5524, 0xFFC62828, 0xFF1565C0, 0xFF2E7D32, 0xFFAD1457, 0xFFFFFFFF,
)

/** Cores da borda do card. */
private val CardBorderPalette = listOf(
    0xFF4CF0B0, 0xFF00E5FF, 0xFF42A5F5, 0xFF7C4DFF, 0xFFE040FB, 0xFFFF4081, 0xFFFF5252,
    0xFFFF9100, 0xFFFFD740, 0xFF76FF03, 0xFF43A047, 0xFF8D5524, 0xFFFFFFFF, 0xFF9E9E9E,
)
private val EyeAccentPalette = listOf(
    0xFFE9FFF6, 0xFFFFFFFF, 0xFFB2EBF2, 0xFFE1BEE7, 0xFFFFE0B2, 0xFF7C4DFF, 0xFF00E5FF, 0xFFFFD740, 0xFF212121,
    // castanho, azul e verde também no centro
    0xFFC68642, 0xFF8D5524, 0xFF90CAF9, 0xFF1E88E5, 0xFFA5D6A7, 0xFF43A047,
)

/** Aba Olhos: estilo, cores e animações dos olhos + aparência da ilha. */
@Composable
fun EyesScreen(onOpenNotifications: () -> Unit = {}) {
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

    // Imagem de fundo da ilha
    var pendingBg by remember { mutableStateOf<Uri?>(null) }
    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingBg = it }
    LaunchedEffect(pendingBg) {
        val uri = pendingBg ?: return@LaunchedEffect
        val path = withContext(Dispatchers.IO) { importImage(ctx, uri, "background", "fundo") }
        if (path != null) Graph.settings.update { it.copy(islandBgPath = path) }
        else Toast.makeText(ctx, "Não consegui usar essa imagem.", Toast.LENGTH_SHORT).show()
        pendingBg = null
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
                    AnimKind.SICK to "Enjoado",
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
            if (e.style == EyeStyle.EXPRESSIVE) {
                Text(
                    "Troca de expressão sozinho (travesso, desconfiado, convencido, curioso) e reage a tudo: bravo, surpreso, feliz, sono e enjoo.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (e.style.rotates) {
                SettingSlider("Velocidade do giro", e.spinRpm, 1..30, " rpm") { v -> eyes { it.copy(spinRpm = v) } }
                Text(
                    "Gira devagar e acelera quando chega mensagem.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionCard("Óculos") {
            Text("Armação", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassesFrame.entries.forEach { g ->
                    FilterChip(
                        selected = e.glassesFrame == g,
                        onClick = { eyes { it.copy(glassesFrame = g) }; play(AnimKind.SURPRISED) },
                        label = { Text(g.label) }
                    )
                }
            }
            if (e.glassesFrame != GlassesFrame.NONE) {
                Spacer(Modifier.height(10.dp))
                Text("Lente", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassesLens.entries.forEach { lens ->
                        FilterChip(
                            selected = e.glassesLens == lens,
                            onClick = { eyes { it.copy(glassesLens = lens) } },
                            label = { Text(lens.label + if (lens.dark) " 🕶" else "") }
                        )
                    }
                }
                SettingSlider("Tamanho dos óculos", e.glassesSize, 70..140, "%") { v -> eyes { it.copy(glassesSize = v) } }
                Spacer(Modifier.height(4.dp))
                FilterChip(
                    selected = e.glassesColor == 0L,
                    onClick = { eyes { it.copy(glassesColor = 0L) } },
                    label = { Text("Cor padrão da armação") }
                )
                ColorSwatches("Cor da armação", GlassesFramePalette, e.glassesColor) { c -> eyes { it.copy(glassesColor = c) } }
                Text(
                    "Os óculos se mexem com os olhos: balançam com a música, escorregam com sono, pulam no susto e ficam tortos com enjoo. Os de lente escura sobem para a testa na leitura facial.",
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
            SettingSwitch(
                "Ficar enjoado com muito movimento",
                "Se o celular se mexer muito por alguns segundos, os olhos ficam verdes e balançando",
                s.motionSickness
            ) { v -> Graph.settings.update { it.copy(motionSickness = v) } }
            SettingSwitch("Vibrar ao reagir", null, s.haptics) { v -> Graph.settings.update { it.copy(haptics = v) } }
        }

        SectionCard("Clima") {
            val scope = rememberCoroutineScope()
            SettingSwitch(
                "Mostrar o clima",
                "Ícone e temperatura ao desbloquear; previsão detalhada no card",
                s.weatherEnabled
            ) { v -> Graph.settings.update { it.copy(weatherEnabled = v) } }
            OutlinedTextField(
                value = s.weatherCity,
                onValueChange = { v -> Graph.settings.update { it.copy(weatherCity = v.take(60)) } },
                label = { Text("Cidade (se não permitir a localização)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            AssistChip(
                onClick = {
                    scope.launch {
                        WeatherState.refresh(ctx, force = true)
                        Toast.makeText(
                            ctx,
                            WeatherState.info.value?.let { "Agora: ${it.temp}° • ${it.description}" } ?: "Não consegui pegar o clima.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                label = { Text("Atualizar clima agora") }
            )
        }

        SectionCard("Ligações, GPS e mais") {
            SettingSwitch("Ligação tocando", "Olhos assustados e tremendo; se demorar para atender ficam bravos e aparece o telefone", s.callReactions) { v ->
                Graph.settings.update { it.copy(callReactions = v) }
            }
            SettingSwitch("Navegação (Waze / Google Maps)", "Mostra a próxima manobra; toque para abrir o mini mapa", s.navigationEnabled) { v ->
                Graph.settings.update { it.copy(navigationEnabled = v) }
            }
            SettingSwitch("Hora cheia", "A cada hora (08h, 09h...) a hora aparece ao lado dos olhos", s.hourChime) { v ->
                Graph.settings.update { it.copy(hourChime = v) }
            }
            SettingSwitch("Sono com bateria fraca", "Com 15% ou menos os olhos ficam sonolentos e cochilam", s.lowBatterySleepy) { v ->
                Graph.settings.update { it.copy(lowBatterySleepy = v) }
            }
            SettingSwitch(
                "Alerta vermelho do aparelho",
                "A ilha fica vermelha quando o celular está muito quente, sem memória, travando ou com a bateria abaixo de 10%. Carregando acima de 85% ela fica verde",
                s.deviceAlerts
            ) { v -> Graph.settings.update { it.copy(deviceAlerts = v) } }
            SettingSwitch("Leitura facial", "Ao ligar a tela bloqueada, os olhos ficam fixos e verdes enquanto o sistema lê o rosto", s.faceScanEyes) { v ->
                Graph.settings.update { it.copy(faceScanEyes = v) }
            }
        }

        SectionCard("Horário") {
            SettingSwitch(
                "Olhos com sono à noite",
                "Ficam sonolentos à noite e estressados se você usar muito o celular sem bloquear",
                s.nightMood
            ) { v -> Graph.settings.update { it.copy(nightMood = v) } }
            SettingSlider("A noite começa às", s.nightStartHour, 18..23, "h") { v -> Graph.settings.update { it.copy(nightStartHour = v) } }
            SettingSlider("A noite termina às", s.nightEndHour, 4..10, "h") { v -> Graph.settings.update { it.copy(nightEndHour = v) } }
            SettingSwitch("Gorro de pijama à noite", null, s.pajamaHat) { v -> Graph.settings.update { it.copy(pajamaHat = v) } }
            SettingSwitch(
                "Saudação ao abrir o celular",
                "BOM DIA (7h–11h59), BOA TARDE (12h–18h59) e BOA NOITE (19h–23h59) na primeira vez de cada período",
                s.greetings
            ) { v -> Graph.settings.update { it.copy(greetings = v) } }
            SettingSwitch(
                "Relógio do celular",
                "Alarmes, timer e cronômetro aparecem na ilha; o próximo alarme aparece no card",
                s.clockAlerts
            ) { v -> Graph.settings.update { it.copy(clockAlerts = v) } }
        }

        SectionCard("Fantasias de feriado") {
            val today = remember(s) { Holidays.costume(s, Holidays.isNight(s)) }
            Text(
                "Agora: ${today.label}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CostumePick.entries.forEach { c ->
                    FilterChip(selected = s.costumePick == c, onClick = { Graph.settings.update { it.copy(costumePick = c) } }, label = { Text(c.label) })
                }
            }
            Text(
                "Pela data: Carnaval (máscara), Páscoa (orelhas de coelho), junho (chapéu de palha), Halloween (abóbora e fantasmas) e Natal.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text("No Natal", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChristmasStyle.entries.forEach { c ->
                    FilterChip(selected = s.christmasStyle == c, onClick = { Graph.settings.update { it.copy(christmasStyle = c) } }, label = { Text(c.label) })
                }
            }
        }

        SectionCard("Fundo da ilha") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { bgPicker.launch(arrayOf("image/*")) },
                    label = { Text(if (s.islandBgPath == null) "Escolher imagem" else "Trocar imagem") }
                )
                if (s.islandBgPath != null) {
                    AssistChip(onClick = { Graph.settings.update { it.copy(islandBgPath = null) } }, label = { Text("Remover") })
                }
            }
            if (s.islandBgPath != null) {
                SettingSlider("Intensidade da imagem", (s.islandBgAlpha * 100).toInt(), 15..100, "%") { v ->
                    Graph.settings.update { it.copy(islandBgAlpha = v / 100f) }
                }
            }
            SettingSwitch("Letras caindo ao carregar", "Letras caindo estilo Matrix no fundo da ilha enquanto o celular carrega", s.chargingEffect) { v ->
                Graph.settings.update { it.copy(chargingEffect = v) }
            }
        }

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notificações na ilha", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Escolha de quais apps você quer ver as notificações",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenNotifications) { Text("Escolher apps") }
            }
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

        SectionCard("Ilha: fundo") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandBackground.entries.forEach { b ->
                    FilterChip(
                        selected = s.islandBackground == b,
                        onClick = { Graph.settings.update { it.copy(islandBackground = b) } },
                        label = { Text(b.label) }
                    )
                }
            }
            if (s.islandBackground != IslandBackground.SOLID) {
                SettingSlider("Desfoque do fundo", s.glassBlurPercent, 0..100, "%") { v ->
                    Graph.settings.update { it.copy(glassBlurPercent = v) }
                }
            }
            Text(
                "Vidro: fundo transparente e fosco, só os olhos ficam com cor. Com o card aberto, o fundo do celular fica desfocado na porcentagem escolhida (Android 12+ com o desfoque ativo no aparelho; nos outros, o fundo escurece).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Card: borda") {
            SettingSwitch("Borda no card aberto", null, s.cardBorder) { v -> Graph.settings.update { it.copy(cardBorder = v) } }
            if (s.cardBorder) {
                ColorSwatches("Cor da borda", CardBorderPalette, s.cardBorderColor) { c -> Graph.settings.update { it.copy(cardBorderColor = c) } }
                SettingSlider("Espessura", s.cardBorderWidthDp, 1..5, " dp") { v -> Graph.settings.update { it.copy(cardBorderWidthDp = v) } }
            }
        }

        SectionCard("Ilha: cores") {
            if (s.islandBackground == IslandBackground.SOLID) {
                ColorSwatches("Fundo", IslandBgPalette, s.islandColor) { c -> Graph.settings.update { it.copy(islandColor = c) } }
            }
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
            Text("Aparelho", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceType.entries.forEach { t ->
                    FilterChip(selected = s.deviceType == t, onClick = { Graph.settings.update { it.copy(deviceType = t) } }, label = { Text(t.label) })
                }
            }
            Text(
                "A ilha sempre se adapta à tela; em Tablet ela fica maior e o card mais largo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            SettingSwitch(
                "Abaixo da barra de status",
                "Logo abaixo do relógio, câmera e bateria. Em cima da barra, o toque só funciona com a Acessibilidade ativada",
                s.belowStatusBar
            ) { v ->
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
private fun importIris(ctx: Context, uri: Uri): String? = importImage(ctx, uri, "eyes", "iris")

/** Copia uma imagem escolhida para a pasta privada do app (apagando a anterior). */
private fun importImage(ctx: Context, uri: Uri, folder: String, prefix: String): String? = try {
    val dir = File(ctx.filesDir, folder).apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val out = File(dir, "${prefix}_${System.currentTimeMillis()}.img")
    val input = ctx.contentResolver.openInputStream(uri)
    if (input == null) null else {
        input.use { inp -> out.outputStream().use { inp.copyTo(it) } }
        out.absolutePath
    }
} catch (e: Exception) {
    null
}
