package com.seupacote.dynamicisland

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.service.DynamicIslandService
import com.seupacote.dynamicisland.ui.AppRoot
import com.seupacote.dynamicisland.ui.theme.IslandTheme

class MainActivity : ComponentActivity() {

    /** Aba pedida pela ilha (ex.: botão "IA" ou "Tarefas"). */
    private val requestedTab = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedTab.value = intent?.getStringExtra(EXTRA_TAB)
        setContent {
            IslandTheme {
                AppRoot(
                    requestedTab = requestedTab.value,
                    onTabConsumed = { requestedTab.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab.value = intent.getStringExtra(EXTRA_TAB)
    }

    override fun onResume() {
        super.onResume()
        if (Graph.settings.state.value.enabled && Settings.canDrawOverlays(this)) {
            DynamicIslandService.start(this)
        }
    }

    companion object {
        const val EXTRA_TAB = "tab"
    }
}
