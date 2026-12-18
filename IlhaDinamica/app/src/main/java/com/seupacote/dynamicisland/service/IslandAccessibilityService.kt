package com.seupacote.dynamicisland.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager

/**
 * Host opcional da ilha. Janelas TYPE_ACCESSIBILITY_OVERLAY ficam acima do bloqueio de tela.
 * Também percebe:
 *  - qual app está aberto (reações e proteção do modo foco)
 *  - o texto que você SELECIONA, para perguntar se quer pesquisar com a IA
 * Nenhum outro conteúdo da tela é lido.
 */
class IslandAccessibilityService : AccessibilityService() {

    private var controller: IslandWindowController? = null
    private val handler = Handler(Looper.getMainLooper())
    private var pendingSearch: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        IslandStateManager.setAccessibilityHost(true)
        DynamicIslandService.stop(this)
        controller = IslandWindowController(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY).also { it.attach() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> AmbientReactions.onAppOpened(this, event.packageName?.toString())
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> onSelection(event)
        }
    }

    /** Texto selecionado: espera você terminar de ajustar a seleção e pergunta na ilha. */
    private fun onSelection(event: AccessibilityEvent) {
        pendingSearch?.let { handler.removeCallbacks(it) }
        pendingSearch = null
        if (!Graph.settings.state.value.selectionSearch) return
        if (event.isPassword) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val from = event.fromIndex
        val to = event.toIndex
        if (from < 0 || to <= from) return

        @Suppress("DEPRECATION")
        val full = event.text?.joinToString("")?.takeIf { it.isNotEmpty() }
            ?: runCatching { event.source?.text?.toString() }.getOrNull()
            ?: return
        if (to > full.length) return
        val selected = full.substring(from, to).trim()
        if (selected.length < 2) return

        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
        val task = Runnable { IslandStateManager.askSearch(selected, label) }
        pendingSearch = task
        handler.postDelayed(task, 900L)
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
