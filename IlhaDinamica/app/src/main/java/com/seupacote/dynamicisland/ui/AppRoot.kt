package com.seupacote.dynamicisland.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.seupacote.dynamicisland.ui.screens.AiScreen
import com.seupacote.dynamicisland.ui.screens.AlertsScreen
import com.seupacote.dynamicisland.ui.screens.HomeScreen
import com.seupacote.dynamicisland.ui.screens.StyleScreen
import com.seupacote.dynamicisland.ui.screens.TasksScreen

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("inicio", "Início", Icons.Rounded.Home),
    STYLE("estilo", "Estilo", Icons.Rounded.Palette),
    ALERTS("alertas", "Alertas", Icons.Rounded.Notifications),
    TASKS("tarefas", "Tarefas", Icons.Rounded.Checklist),
    AI("ia", "IA", Icons.Rounded.AutoAwesome),
}

@Composable
fun AppRoot(requestedTab: String?, onTabConsumed: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME.route) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            Tab.entries.firstOrNull { it.route == requestedTab }?.let { tab = it.route }
            onTabConsumed()
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t.route,
                        onClick = { tab = t.route },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tabs"
            ) { route ->
                when (route) {
                    Tab.STYLE.route -> StyleScreen()
                    Tab.ALERTS.route -> AlertsScreen()
                    Tab.TASKS.route -> TasksScreen()
                    Tab.AI.route -> AiScreen()
                    else -> HomeScreen()
                }
            }
        }
    }
}
