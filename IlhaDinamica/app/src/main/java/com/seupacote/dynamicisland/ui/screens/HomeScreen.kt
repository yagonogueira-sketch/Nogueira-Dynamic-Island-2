package com.seupacote.dynamicisland.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seupacote.dynamicisland.characters.CUSTOM_CHARACTER_ID
import com.seupacote.dynamicisland.characters.CharacterAvatar
import com.seupacote.dynamicisland.characters.Characters
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.service.DynamicIslandService
import com.seupacote.dynamicisland.service.IslandAccessibilityService

private data class Perms(
    val overlay: Boolean,
    val listener: Boolean,
    val postNotifications: Boolean,
    val accessibility: Boolean,
    val battery: Boolean,
)

private fun readPerms(ctx: Context): Perms {
    val pm = ctx.getSystemService(PowerManager::class.java)
    return Perms(
        overlay = Settings.canDrawOverlays(ctx),
        listener = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName),
        postNotifications = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED,
        accessibility = IslandAccessibilityService.isEnabled(ctx),
        battery = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true,
    )
}

private val demoLines = listOf(
    "Ei! Chegou uma mensagem nova pra você.",
    "Lembrete: beber água também é uma missão!",
    "Sua party está esperando no grupo 🎮",
    "Novo episódio disponível hoje à noite!",
    "Reunião em 10 minutos, prepare-se!",
)

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val settings by Graph.settings.state.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val perms = remember(refresh) { readPerms(ctx) }
    var previewTick by remember { mutableIntStateOf(0) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    val name = if (settings.characterId == CUSTOM_CHARACTER_ID) settings.customCharacterName
    else Characters.byId(settings.characterId).name

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        ScreenHeader("Ilha Dinâmica", "Suas notificações com personalidade")

        // Cartão principal com prévia do personagem
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(Color(settings.islandColor)),
                    contentAlignment = Alignment.Center
                ) {
                    CharacterAvatar(settings, 56.dp, previewTick)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (settings.enabled) "Ilha ligada" else "Ilha desligada",
                        color = if (settings.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        previewTick++
                        IslandStateManager.onNewNotification(
                            IslandNotification(
                                key = "demo-${System.currentTimeMillis()}",
                                packageName = ctx.packageName,
                                appName = "Ilha Dinâmica",
                                title = "Ana",
                                text = demoLines.random(),
                                postedAt = System.currentTimeMillis(),
                                isDemo = true,
                            )
                        )
                    }
                ) {
                    Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Testar")
                }
                OutlinedButton(modifier = Modifier.weight(1f), onClick = { IslandStateManager.expand() }) {
                    Icon(Icons.Rounded.UnfoldMore, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Expandir")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {
                        IslandStateManager.onNewNotification(
                            IslandNotification(
                                key = "demo-group-${System.currentTimeMillis()}",
                                packageName = ctx.packageName,
                                appName = "WhatsApp (teste)",
                                title = "Galera: Ana",
                                text = "Bora marcar o cinema no sábado? 🍿",
                                postedAt = System.currentTimeMillis(),
                                isDemo = true,
                                isGroup = true,
                                displayName = "Ana • Galera",
                            )
                        )
                    },
                    label = { Text("Grupo") },
                    leadingIcon = { Icon(Icons.Rounded.Groups, null, Modifier.size(16.dp)) }
                )
                AssistChip(onClick = { IslandStateManager.react(AnimKind.SURPRISED) }, label = { Text("Surpreso") })
                AssistChip(onClick = { IslandStateManager.react(AnimKind.ANGRY) }, label = { Text("Bravo") })
            }
        }

        SectionCard("Permissões") {
            PermissionRow(
                "Sobrepor a outros apps", "Obrigatória: desenha a ilha no topo da tela.", perms.overlay
            ) {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            }
            PermissionRow(
                "Acesso às notificações", "Obrigatória: a ilha recebe as mensagens de todos os apps.", perms.listener
            ) {
                ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            if (Build.VERSION.SDK_INT >= 33) {
                PermissionRow(
                    "Notificações do app", "Mostra o aviso discreto de que a ilha está ativa.", perms.postNotifications
                ) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            PermissionRow(
                "Modo tela bloqueada (opcional)",
                "Ative “Ilha Dinâmica (tela bloqueada)” em Acessibilidade para a ilha aparecer sobre o bloqueio quando chegar notificação.",
                perms.accessibility
            ) {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            PermissionRow(
                "Sem restrição de bateria (recomendado)",
                "Evita que o sistema feche a ilha em segundo plano.",
                perms.battery
            ) {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }

        SectionCard("Gestos") {
            Text("• Toque: abre/fecha a ilha", style = MaterialTheme.typography.bodyMedium)
            Text("• Deslize para baixo: expande", style = MaterialTheme.typography.bodyMedium)
            Text("• Deslize para cima: recolhe", style = MaterialTheme.typography.bodyMedium)
            Text("• Toque longo: abre as configurações de estilo", style = MaterialTheme.typography.bodyMedium)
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
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!granted) TextButton(onClick = onGrant) { Text("Ativar") }
    }
}
