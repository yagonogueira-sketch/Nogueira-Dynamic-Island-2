package com.seupacote.dynamicisland.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AppFilterMode
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.service.NotificationActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AppEntry(val packageName: String, val label: String, val icon: ImageBitmap?)

/** Lista os apps instalados (com ícone na gaveta) + apps que já mandaram notificação. */
private fun loadApps(ctx: Context, seen: Map<String, String>): List<AppEntry> {
    val pm = ctx.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val resolved = pm.queryIntentActivities(launcher, 0)
    val map = LinkedHashMap<String, AppEntry>()
    resolved.forEach { ri ->
        val pkg = ri.activityInfo.packageName
        if (pkg == ctx.packageName || map.containsKey(pkg)) return@forEach
        val icon = runCatching { ri.loadIcon(pm).toBitmap(72, 72).asImageBitmap() }.getOrNull()
        map[pkg] = AppEntry(pkg, ri.loadLabel(pm).toString(), icon)
    }
    seen.forEach { (pkg, label) ->
        if (!map.containsKey(pkg)) {
            val icon = runCatching { pm.getApplicationIcon(pkg).toBitmap(72, 72).asImageBitmap() }.getOrNull()
            map[pkg] = AppEntry(pkg, label, icon)
        }
    }
    return map.values.sortedBy { it.label.lowercase() }
}

@Composable
fun AlertsScreen() {
    val ctx = LocalContext.current
    val s by Graph.settings.state.collectAsStateWithLifecycle()
    val seen by Graph.settings.seenApps.collectAsStateWithLifecycle()
    val history by IslandStateManager.history.collectAsStateWithLifecycle()
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { loadApps(ctx, seen) } }
    var query by rememberSaveable { mutableStateOf("") }
    var showAllApps by rememberSaveable { mutableStateOf(false) }

    val filtered = apps.orEmpty().filter {
        query.isBlank() || it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
    }
    // Apps que aparecem na ilha primeiro
    fun enabled(pkg: String) = when (s.appFilterMode) {
        AppFilterMode.ALL -> pkg !in s.blockedApps
        AppFilterMode.SELECTED -> pkg in s.allowedApps
    }
    val shownApps = if (showAllApps || query.isNotBlank()) filtered else filtered.take(12)

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { ScreenHeader("Alertas", "Escolha o que aparece na ilha") }

        item {
            SectionCard("Privacidade") {
                SettingSwitch(
                    "Mostrar o texto da mensagem no card expandido",
                    "Desligado: a ilha mostra só o nome do contato e o ícone do app",
                    s.showMessageText
                ) { v -> Graph.settings.update { it.copy(showMessageText = v) } }
                SettingSwitch(
                    "Aparecer na tela bloqueada",
                    "Com a tela bloqueada a ilha fica escondida e só surge com uma notificação nova (requer o Modo tela bloqueada na aba Início).",
                    s.showOnLockScreen
                ) { v -> Graph.settings.update { it.copy(showOnLockScreen = v) } }
                SettingSwitch(
                    "Esconder o nome na tela bloqueada",
                    "Mostra só o nome do app",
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
            SectionCard("Apps que aparecem na ilha") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterMode.entries.forEach { m ->
                        FilterChip(
                            selected = s.appFilterMode == m,
                            onClick = { Graph.settings.update { it.copy(appFilterMode = m) } },
                            label = { Text(m.label) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (s.appFilterMode == AppFilterMode.ALL) "Todos aparecem, menos os que você desligar."
                    else "Só aparecem os apps que você ligar (${s.allowedApps.size} escolhido(s)).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar app (ex.: WhatsApp)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }

        if (apps == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
        }

        items(shownApps, key = { "app-" + it.packageName }) { app ->
            val on = enabled(app.packageName)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { toggleApp(app.packageName, s.appFilterMode) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (app.icon != null) {
                    Image(app.icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                } else {
                    Spacer(Modifier.size(36.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        app.packageName, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(checked = on, onCheckedChange = { toggleApp(app.packageName, s.appFilterMode) })
            }
        }

        if (!showAllApps && query.isBlank() && filtered.size > shownApps.size) {
            item {
                TextButton(onClick = { showAllApps = true }) { Text("Ver todos os ${filtered.size} apps") }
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
                    Text(n.displayName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (s.showMessageText) {
                        Text(
                            n.text, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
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

private fun toggleApp(pkg: String, mode: AppFilterMode) {
    when (mode) {
        AppFilterMode.ALL -> Graph.settings.toggleBlocked(pkg)
        AppFilterMode.SELECTED -> Graph.settings.toggleAllowed(pkg)
    }
}
