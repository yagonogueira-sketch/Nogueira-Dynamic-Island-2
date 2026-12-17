package com.seupacote.dynamicisland.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.service.NotificationActions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlertsScreen() {
    val ctx = LocalContext.current
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    val seen by Graph.settings.seenApps.collectAsStateWithLifecycle()
    val history by IslandStateManager.history.collectAsStateWithLifecycle()
    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        item { ScreenHeader("Alertas", "Escolha o que aparece na ilha") }

        item {
            SectionCard("Tela bloqueada") {
                SettingSwitch(
                    "Aparecer quando chegar notificação",
                    "Com a tela bloqueada a ilha fica escondida e só surge com uma notificação nova (requer o Modo tela bloqueada na aba Início).",
                    s.showOnLockScreen
                ) { v -> Graph.settings.update { it.copy(showOnLockScreen = v) } }
                SettingSwitch(
                    "Ocultar conteúdo",
                    "Mostra só o nome do app, não o texto da mensagem",
                    s.hideContentOnLock
                ) { v -> Graph.settings.update { it.copy(hideContentOnLock = v) } }
            }
        }

        item {
            SectionCard("Filtros") {
                SettingSwitch(
                    "Ignorar notificações persistentes",
                    "Downloads, música, GPS, serviços em execução",
                    s.ignoreOngoing
                ) { v -> Graph.settings.update { it.copy(ignoreOngoing = v) } }
                SettingSwitch(
                    "Ignorar notificações silenciosas",
                    "Só mostra o que normalmente faria som",
                    s.ignoreSilent
                ) { v -> Graph.settings.update { it.copy(ignoreSilent = v) } }
            }
        }

        item {
            SectionCard("Apps") {
                if (seen.isEmpty()) {
                    Text(
                        "Os apps aparecem aqui depois de enviarem a primeira notificação. Depois é só desligar os que você não quer ver na ilha.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    seen.entries.sortedBy { it.value.lowercase() }.forEach { (pkg, label) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyLarge)
                                Text(pkg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = pkg !in s.blockedApps,
                                onCheckedChange = { Graph.settings.toggleBlocked(pkg) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Recentes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) TextButton(onClick = { IslandStateManager.dismissAll() }) { Text("Limpar ilha") }
            }
        }

        if (history.isEmpty()) {
            item {
                Text(
                    "Nenhuma notificação ainda.",
                    modifier = Modifier.padding(4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(history) { n ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !n.isDemo) { NotificationActions.open(ctx, n) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                n.appIcon?.let {
                    Image(it, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(n.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        n.text, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(timeFmt.format(Date(n.postedAt)), style = MaterialTheme.typography.labelSmall)
                    Text(n.appName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
