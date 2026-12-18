package com.seupacote.dynamicisland.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.CalEvent
import com.seupacote.dynamicisland.data.CalendarRepository
import com.seupacote.dynamicisland.data.CalendarState
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.service.NotificationActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun dayStart(offsetDays: Int = 0): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, offsetDays)
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Aba Agenda: eventos do Google Agenda (via agenda do celular) + tarefas. */
@Composable
fun AgendaScreen() {
    var showTasks by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader("Agenda", "Reuniões e tarefas do dia, com aviso antes de cada evento")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showTasks, onClick = { showTasks = false }, label = { Text("Eventos") })
                FilterChip(selected = showTasks, onClick = { showTasks = true }, label = { Text("Tarefas") })
            }
        }
        Box(Modifier.weight(1f)) {
            if (showTasks) TasksScreen(showHeader = false) else EventsList()
        }
    }
}

@Composable
private fun EventsList() {
    val ctx = LocalContext.current
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val hasPerm = remember(refresh) { CalendarRepository.hasPermission(ctx) }

    var events by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
    var calendars by remember { mutableStateOf<List<CalendarRepository.CalendarInfo>>(emptyList()) }
    LaunchedEffect(refresh, s.calendarIds, hasPerm) {
        if (!hasPerm) return@LaunchedEffect
        val (ev, cals) = withContext(Dispatchers.IO) {
            CalendarRepository.events(ctx, dayStart(0), dayStart(2), s.calendarIds) to CalendarRepository.calendars(ctx)
        }
        events = ev
        calendars = cals
        CalendarState.update(ev)
    }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val now = System.currentTimeMillis()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (!hasPerm) {
            item {
                SectionCard("Conectar agenda") {
                    Text(
                        "Permita o acesso à agenda do celular. Sua conta Google sincronizada traz os eventos do Google Agenda automaticamente.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { permLauncher.launch(Manifest.permission.READ_CALENDAR) }) { Text("Permitir acesso") }
                }
            }
        } else {
            item {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Hoje e amanhã", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = { CalendarRepository.newEvent(ctx) }) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Evento")
                    }
                }
            }
            if (events.isEmpty()) {
                item {
                    Text(
                        "Nenhum evento hoje ou amanhã. 🎉",
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val tomorrow = dayStart(1)
            val grouped = events.groupBy { it.begin >= tomorrow }
            listOf(false to "Hoje", true to "Amanhã").forEach { (isTomorrow, label) ->
                val list = grouped[isTomorrow].orEmpty()
                if (list.isNotEmpty()) {
                    item {
                        Text(
                            label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(list, key = { "${it.id}-${it.begin}" }) { e ->
                        EventRow(e, timeFmt, now)
                    }
                }
            }
        }

        item {
            SectionCard("Avisos da agenda") {
                SettingSwitch("Avisar antes dos eventos", "A ilha mostra o aviso e um botão para entrar na reunião", s.calendarEnabled) { v ->
                    Graph.settings.update { it.copy(calendarEnabled = v) }
                }
                Text("Quanto tempo antes", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { m ->
                        FilterChip(
                            selected = s.calendarLeadMin == m,
                            onClick = { Graph.settings.update { it.copy(calendarLeadMin = m) } },
                            label = { Text("$m min") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                SettingSwitch("Resumo do dia", "No primeiro desbloqueio da manhã: eventos e tarefas de hoje", s.dailySummary) { v ->
                    Graph.settings.update { it.copy(dailySummary = v) }
                }
                SettingSwitch("Mostrar tarefas na ilha", null, s.showTasksInIsland) { v ->
                    Graph.settings.update { it.copy(showTasksInIsland = v) }
                }
            }
        }

        if (hasPerm && calendars.isNotEmpty()) {
            item {
                SectionCard("Agendas") {
                    Text(
                        if (s.calendarIds.isEmpty()) "Usando todas as agendas visíveis." else "Usando só as agendas ligadas.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    calendars.forEach { c ->
                        val on = s.calendarIds.isEmpty() || c.id in s.calendarIds
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(c.color or 0xFF000000.toInt())))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(c.account, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Switch(checked = on, onCheckedChange = { checked ->
                                Graph.settings.update { st ->
                                    val base = if (st.calendarIds.isEmpty()) calendars.map { it.id }.toSet() else st.calendarIds
                                    val next = if (checked) base + c.id else base - c.id
                                    // Todas ligadas = volta para "todas"
                                    st.copy(calendarIds = if (next.size == calendars.size) emptySet() else next)
                                }
                            })
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun EventRow(e: CalEvent, timeFmt: SimpleDateFormat, now: Long) {
    val ctx = LocalContext.current
    val happening = !e.allDay && now in e.begin until e.end
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { CalendarRepository.openEvent(ctx, e.id, e.begin) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(Color(e.color or 0xFF000000.toInt())))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.width(56.dp)) {
            if (e.allDay) {
                Text("Dia todo", style = MaterialTheme.typography.labelMedium)
            } else {
                Text(timeFmt.format(Date(e.begin)), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(timeFmt.format(Date(e.end)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(e.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                if (happening) "Agora" else null,
                e.location.takeIf { it.isNotBlank() && !it.startsWith("http") },
                e.calendarName.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val url = e.meetingUrl
        if (url != null) {
            TextButton(onClick = { NotificationActions.joinMeeting(ctx, url) }) {
                Icon(Icons.Rounded.Videocam, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Entrar")
            }
        }
    }
}
