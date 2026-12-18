package com.seupacote.dynamicisland.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.seupacote.dynamicisland.ui.screens.AgendaScreen
import com.seupacote.dynamicisland.ui.screens.AiScreen
import com.seupacote.dynamicisland.ui.screens.AlertsScreen
import com.seupacote.dynamicisland.ui.screens.EyesScreen
import com.seupacote.dynamicisland.ui.screens.FocusScreen
import com.seupacote.dynamicisland.ui.screens.HomeScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("inicio", "Início", Icons.Rounded.Home),
    AGENDA("agenda", "Agenda", Icons.Rounded.CalendarMonth),
    FOCUS("foco", "Foco", Icons.Rounded.Timer),
    EYES("olhos", "Olhos", Icons.Rounded.Visibility),
    AI("ia", "IA", Icons.Rounded.AutoAwesome),
}

/** Rotas antigas (botões da ilha de versões anteriores) apontam para as abas novas. */
private fun normalize(route: String): String = when (route) {
    "tarefas" -> "agenda"
    "estilo" -> "olhos"
    "alertas" -> "notificacoes"
    else -> route
}

@Composable
fun AppRoot(requestedTab: String?, onTabConsumed: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME.route) }
    var showAlerts by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            val r = normalize(requestedTab)
            if (r == "notificacoes") {
                showAlerts = true
            } else {
                Tab.entries.firstOrNull { it.route == r }?.let { tab = it.route; showAlerts = false }
            }
            onTabConsumed()
        }
    }

    BackHandler(enabled = showAlerts) { showAlerts = false }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t.route && !showAlerts,
                        onClick = { tab = t.route; showAlerts = false },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (showAlerts) {
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
                        IconButton(onClick = { showAlerts = false }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar")
                        }
                    }
                    AlertsScreen()
                }
            } else {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tabs"
                ) { route ->
                    when (route) {
                        Tab.AGENDA.route -> AgendaScreen()
                        Tab.FOCUS.route -> FocusScreen()
                        Tab.EYES.route -> EyesScreen(onOpenNotifications = { showAlerts = true })
                        Tab.AI.route -> AiScreen()
                        else -> HomeScreen(onOpenNotifications = { showAlerts = true })
                    }
                }
            }
        }
    }
}
