package com.seupacote.dynamicisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.seupacote.dynamicisland.data.Graph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Religa a ilha depois de reiniciar o celular ou atualizar o app. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        Graph.appScope.launch {
            // Espera o DataStore carregar as configurações salvas
            delay(400)
            if (Graph.settings.state.value.enabled) DynamicIslandService.start(context.applicationContext)
            pending.finish()
        }
    }
}
