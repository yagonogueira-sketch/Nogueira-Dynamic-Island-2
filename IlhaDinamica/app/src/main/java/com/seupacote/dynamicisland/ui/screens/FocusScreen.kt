package com.seupacote.dynamicisland.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.FocusMode
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.MediaState
import com.seupacote.dynamicisland.data.MotionState
import com.seupacote.dynamicisland.service.MediaWatcher
import kotlinx.coroutines.delay

/** Aba Foco: cronômetro de foco, lembretes de bem-estar e música tocando. */
@Composable
fun FocusScreen() {
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    val focus by FocusTimer.state.collectAsStateWithLifecycle()
    val media by MediaState.info.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500L)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader("Foco", "Cronômetro, pausas, água e movimento")

        // ---------------- Cronômetro ----------------
        SectionCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { if (focus.running && focus.mode != FocusMode.STOPWATCH) 1f - focus.fraction(now) else if (focus.running) 1f else 0f },
                        modifier = Modifier.size(190.dp),
                        strokeWidth = 10.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (focus.running) focus.label(now) else "%02d:00".format(s.focusMinutes),
                            fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace
                        )
                        Text(
                            when {
                                !focus.running -> "Pronto para focar"
                                focus.mode == FocusMode.BREAK -> if (focus.paused) "Pausa (parada)" else "Pausa"
                                focus.mode == FocusMode.STOPWATCH -> if (focus.paused) "Cronômetro parado" else "Cronômetro livre"
                                else -> if (focus.paused) "Foco pausado" else "Focando…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (focus.running) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { FocusTimer.toggle() }, modifier = Modifier.weight(1f)) {
                        Icon(if (focus.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (focus.paused) "Continuar" else "Pausar")
                    }
                    OutlinedButton(onClick = { FocusTimer.stop() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Stop, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Parar")
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60).forEach { m ->
                        FilterChip(
                            selected = s.focusMinutes == m,
                            onClick = { Graph.settings.update { it.copy(focusMinutes = m) } },
                            label = { Text("$m min") }
                        )
                    }
                }
                SettingSlider("Tempo de foco", s.focusMinutes, 5..120, " min") { v -> Graph.settings.update { it.copy(focusMinutes = v) } }
                SettingSlider("Pausa depois do foco", s.breakMinutes, 1..30, " min") { v -> Graph.settings.update { it.copy(breakMinutes = v) } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { FocusTimer.start(s.focusMinutes); IslandStateManager.react(AnimKind.HAPPY) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Iniciar foco") }
                    FilledTonalButton(onClick = { FocusTimer.startStopwatch() }, modifier = Modifier.weight(1f)) { Text("Cronômetro livre") }
                }
            }
        }

        SectionCard("Modo foco na ilha") {
            SettingSwitch("Olhos vermelhos no foco", "A borda da ilha conta o tempo que falta", s.focusRedEyes) { v ->
                Graph.settings.update { it.copy(focusRedEyes = v) }
            }
            SettingSwitch(
                "Guardião do foco",
                "Avisa quando você abre redes sociais ou jogos durante o foco (requer o serviço de acessibilidade)",
                s.focusGuard
            ) { v -> Graph.settings.update { it.copy(focusGuard = v) } }
        }

        // ---------------- Bem-estar ----------------
        SectionCard("Bem-estar") {
            SettingSwitch(
                "Lembrar de se mexer",
                "Quando o celular fica parado por muito tempo, a ilha avisa para andar um pouco",
                s.wellbeingEnabled
            ) { v -> Graph.settings.update { it.copy(wellbeingEnabled = v) } }
            SettingSlider("Avisar depois de parado por", s.stillMinutes, 15..120, " min") { v ->
                Graph.settings.update { it.copy(stillMinutes = v) }
            }
            SettingSwitch("Lembrar de beber água", null, s.waterReminder) { v ->
                Graph.settings.update { it.copy(waterReminder = v) }
            }
            SettingSlider("Silêncio a partir de", s.quietStartHour, 18..23, "h") { v ->
                Graph.settings.update { it.copy(quietStartHour = v) }
            }
            SettingSlider("Silêncio até", s.quietEndHour, 4..11, "h") { v ->
                Graph.settings.update { it.copy(quietEndHour = v) }
            }
            val still = ((now - MotionState.lastMoveAt) / 60_000L).coerceAtLeast(0L)
            Text(
                "Último movimento: há $still min",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---------------- Música ----------------
        SectionCard("Música") {
            SettingSwitch("Mostrar música na ilha", "Spotify, YouTube, WhatsApp, player do celular... a ilha curte junto", s.musicEnabled) { v ->
                Graph.settings.update { it.copy(musicEnabled = v) }
                MediaWatcher.refresh()
            }
            SettingSwitch("Qualquer app", "Mostra capa e controles de qualquer app de música ou vídeo", s.musicAnyPlayer) { v ->
                Graph.settings.update { it.copy(musicAnyPlayer = v) }
                MediaWatcher.refresh()
            }
            val m = media
            if (m != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val art = m.art
                    if (art != null) {
                        Image(art, null, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(40.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(m.artist, m.appName).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                        )
                    }
                    IconButton(onClick = { MediaState.previous() }) { Icon(Icons.Rounded.SkipPrevious, "Anterior") }
                    IconButton(onClick = { MediaState.playPause() }) {
                        Icon(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Tocar/pausar")
                    }
                    IconButton(onClick = { MediaState.next() }) { Icon(Icons.Rounded.SkipNext, "Próxima") }
                }
            } else {
                Text(
                    "Nada tocando agora. Abra o Spotify ou o YouTube e dê play.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
