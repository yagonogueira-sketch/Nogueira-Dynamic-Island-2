package com.seupacote.dynamicisland.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.CalendarState
import com.seupacote.dynamicisland.data.DownloadInfo
import com.seupacote.dynamicisland.data.DownloadState
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.NotifKind
import com.seupacote.dynamicisland.service.DynamicIslandService
import com.seupacote.dynamicisland.service.IslandAccessibilityService
import com.seupacote.dynamicisland.service.IslandAdminReceiver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Perms(
    val overlay: Boolean,
    val listener: Boolean,
    val postNotifications: Boolean,
    val calendar: Boolean,
    val activity: Boolean,
    val accessibility: Boolean,
    val admin: Boolean,
    val battery: Boolean,
    val location: Boolean,
    val phone: Boolean,
)

private fun granted(ctx: Context, perm: String) =
    ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

private fun readPerms(ctx: Context): Perms {
    val pm = ctx.getSystemService(PowerManager::class.java)
    return Perms(
        overlay = Settings.canDrawOverlays(ctx),
        listener = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName),
        postNotifications = Build.VERSION.SDK_INT < 33 || granted(ctx, Manifest.permission.POST_NOTIFICATIONS),
        calendar = granted(ctx, Manifest.permission.READ_CALENDAR),
        activity = Build.VERSION.SDK_INT < 29 || granted(ctx, Manifest.permission.ACTIVITY_RECOGNITION),
        accessibility = IslandAccessibilityService.isEnabled(ctx),
        admin = IslandAdminReceiver.isActive(ctx),
        battery = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true,
        location = granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION),
        phone = granted(ctx, Manifest.permission.READ_PHONE_STATE),
    )
}

/** Testes para ver cada animação na ilha. */
private fun demo(ctx: Context, kind: NotifKind) {
    val now = System.currentTimeMillis()
    val n = when (kind) {
        NotifKind.CALENDAR -> IslandNotification(
            key = "demo-cal-$now", packageName = "calendar", appName = "Agenda",
            title = "Reunião de planejamento", text = "Em 10 min • ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now + 600_000))}",
            postedAt = now, isDemo = true, kind = NotifKind.CALENDAR, meetingUrl = "https://meet.google.com/"
        )
        NotifKind.WELLBEING -> IslandNotification(
            key = "demo-wb-$now", packageName = ctx.packageName, appName = "Bem-estar",
            title = "Você está parado há 40 min", text = "Levante, ande um pouco e beba um copo de água 💧",
            postedAt = now, isDemo = true, kind = NotifKind.WELLBEING
        )
        else -> IslandNotification(
            key = "demo-msg-$now", packageName = ctx.packageName, appName = "WhatsApp",
            title = "Ana", text = "Oi! Tudo certo para hoje?", postedAt = now, isDemo = true
        )
    }
    IslandStateManager.onNewNotification(n)
}

@Composable
fun HomeScreen(onOpenNotifications: () -> Unit) {
    val ctx = LocalContext.current
    val settings by Graph.settings.state.collectAsStateWithLifecycle()
    val events by CalendarState.upcoming.collectAsStateWithLifecycle()
    val tasks by Graph.tasks.tasks.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val perms = remember(refresh) { readPerms(ctx) }
    var previewTick by remember { mutableIntStateOf(0) }
    var previewKind by remember { mutableIntStateOf(0) }
    val kinds = AnimKind.entries

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val multiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }

    fun play(k: AnimKind) {
        previewKind = k.ordinal
        previewTick++
        IslandStateManager.react(k)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader(settings.assistantName, "Sua IA de organização, agenda e foco")

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EyesPreview(settings, previewTick, kinds[previewKind], width = 110.dp, height = 64.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (settings.enabled) "Ilha ligada" else "Ilha desligada",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = if (settings.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val now = System.currentTimeMillis()
                    val next = events.firstOrNull { !it.allDay && it.begin > now }
                    Text(
                        next?.let { "Próximo: ${it.title} às ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.begin))}" }
                            ?: "${tasks.count { !it.done }} tarefa(s) pendente(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = { on ->
                        Graph.settings.update { it.copy(enabled = on) }
                        if (on) DynamicIslandService.start(ctx) else DynamicIslandService.stop(ctx)
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
            val scope = rememberCoroutineScope()
            Text("Testar na ilha", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { demo(ctx, NotifKind.MESSAGE); previewKind = AnimKind.MESSAGE.ordinal; previewTick++ }, label = { Text("Mensagem") })
                AssistChip(onClick = { demo(ctx, NotifKind.CALENDAR); previewKind = AnimKind.ALERT.ordinal; previewTick++ }, label = { Text("Reunião") })
                AssistChip(onClick = { demo(ctx, NotifKind.WELLBEING); previewKind = AnimKind.LOOK_AROUND.ordinal; previewTick++ }, label = { Text("Bem-estar") })
                AssistChip(onClick = { IslandStateManager.askSearch("Ilha Dinâmica no Android", "Teste") }, label = { Text("Pesquisa") })
                AssistChip(onClick = {
                    scope.launch {
                        for (p in 0..100 step 4) {
                            DownloadState.update(DownloadInfo("demo", "arquivo-teste.zip", "Teste", p / 100f))
                            delay(250L)
                        }
                        DownloadState.clear("demo")
                    }
                }, label = { Text("Download") })
                AssistChip(onClick = { play(AnimKind.HAPPY) }, label = { Text("Senha certa") })
                AssistChip(onClick = { play(AnimKind.ANGRY) }, label = { Text("Senha errada") })
                AssistChip(onClick = { play(AnimKind.WINK_RIGHT) }, label = { Text("Desbloqueou") })
                AssistChip(onClick = { play(AnimKind.SURPRISED) }, label = { Text("Surpreso") })
                AssistChip(onClick = { play(AnimKind.DIZZY) }, label = { Text("Tonto") })
            }
        }

        SectionCard("Permissões") {
            PermissionRow("Sobrepor a outros apps", "Obrigatória: desenha a ilha no topo da tela.", perms.overlay) {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            }
            PermissionRow("Acesso às notificações", "Obrigatória: mensagens do WhatsApp e música tocando (Spotify/YouTube).", perms.listener) {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            PermissionRow("Agenda", "Lê o Google Agenda sincronizado no celular para avisar 10 min antes.", perms.calendar) {
                permLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
            if (Build.VERSION.SDK_INT >= 29) {
                PermissionRow("Atividade física", "Conta passos para saber quando você está parado há muito tempo.", perms.activity) {
                    permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                PermissionRow("Notificações do app", "Mostra o aviso discreto de que a ilha está ativa.", perms.postNotifications) {
                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            PermissionRow(
                "Acessibilidade",
                "Ative “Ilha Dinâmica” em Acessibilidade: olhos na tela bloqueada, pesquisa do texto selecionado e reações aos apps.",
                perms.accessibility
            ) { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            PermissionRow(
                "Reagir à senha",
                "Ativa o administrador do app só para sorrir quando acerta e ficar bravo quando erra a senha.",
                perms.admin
            ) { ctx.startActivity(IslandAdminReceiver.activationIntent(ctx)) }
            PermissionRow("Localização", "Clima da sua cidade e mini mapa durante a navegação.", perms.location) {
                multiLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
            PermissionRow("Ligações", "Saber quando o telefone está tocando (olhos assustados).", perms.phone) {
                permLauncher.launch(Manifest.permission.READ_PHONE_STATE)
            }
            PermissionRow("Sem restrição de bateria", "Evita que o sistema feche a ilha em segundo plano.", perms.battery) {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Notificações e apps", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Escolha de quais apps ver avisos (padrão: WhatsApp)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenNotifications) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                }
            }
        }

        SectionCard("Gestos") {
            Text("• Toque: abre/fecha a ilha", style = MaterialTheme.typography.bodyMedium)
            Text("• Deslize para baixo: expande • para cima: recolhe", style = MaterialTheme.typography.bodyMedium)
            Text("• Toque longo: falar com a IA (voz)", style = MaterialTheme.typography.bodyMedium)
            Text("• Incline o celular: os olhos acompanham", style = MaterialTheme.typography.bodyMedium)
            Text("• Selecione um texto e toque em “Perguntar à Ilha” para pesquisar com a IA", style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PermissionRow(title: String, subtitle: String, granted: Boolean, onGrant: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!granted) TextButton(onClick = onGrant) { Text("Ativar") }
    }
}
