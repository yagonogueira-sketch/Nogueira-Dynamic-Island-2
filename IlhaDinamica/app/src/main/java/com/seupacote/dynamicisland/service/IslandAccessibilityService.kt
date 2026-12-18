package com.seupacote.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager

/**
 * Host opcional da ilha. Janelas TYPE_ACCESSIBILITY_OVERLAY ficam acima do bloqueio de tela,
 * o que permite a regra "com a tela bloqueada, aparece só quando chega notificação".
 * Não lê conteúdo de tela (canRetrieveWindowContent=false).
 */
class IslandAccessibilityService : AccessibilityService() {

    private var controller: IslandWindowController? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        IslandStateManager.setAccessibilityHost(true)
        DynamicIslandService.stop(this)
        controller = IslandWindowController(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY).also { it.attach() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Só usamos o nome do app que veio para a frente (nenhum conteúdo de tela é lido)
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            AmbientReactions.onAppOpened(event.packageName?.toString())
        }
    }
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        controller?.detach()
        controller = null
        IslandStateManager.setAccessibilityHost(false)
        // Volta para o modo overlay comum, se a ilha continuar ligada.
        if (Graph.settings.state.value.enabled) DynamicIslandService.start(applicationContext)
        super.onDestroy()
    }

    companion object {
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any {
                it.equals("${context.packageName}/${IslandAccessibilityService::class.java.name}", ignoreCase = true) ||
                    it.equals("${context.packageName}/.service.IslandAccessibilityService", ignoreCase = true)
            }
        }
    }
}
