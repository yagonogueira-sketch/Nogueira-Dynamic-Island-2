package com.seupacote.dynamicisland.service

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandPosition
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.FaceScanState
import com.seupacote.dynamicisland.data.HostAnchor
import com.seupacote.dynamicisland.data.IslandBackground
import com.seupacote.dynamicisland.data.IslandHost
import com.seupacote.dynamicisland.data.IslandMode
import com.seupacote.dynamicisland.ui.island.IslandRoot
import com.seupacote.dynamicisland.ui.island.IslandLayout
import com.seupacote.dynamicisland.ui.island.islandScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Hospeda a ComposeView da ilha numa janela do WindowManager.
 * É usado tanto pelo serviço de overlay comum quanto pelo serviço de Acessibilidade
 * (a única diferença é o tipo de janela).
 */
class IslandWindowController(
    private val context: Context,
    private val windowType: Int,
) : LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private var view: ComposeView? = null
    private val ambient = AmbientReactions(context)
    private val watchers = IslandWatchers(context)

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        windowType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Permite desenhar na área do recorte da câmera (notch / furo)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        title = "DynamicIsland"
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    IslandStateManager.setScreenLocked(true)
                    FaceScanState.set(false)
                }
                Intent.ACTION_SCREEN_ON -> {
                    val locked = keyguard.isKeyguardLocked
                    IslandStateManager.setScreenLocked(locked)
                    // Tela ligou bloqueada: o sistema costuma ler o rosto agora → olhos fixos e verdes
                    if (locked && Graph.settings.state.value.faceScanEyes) {
                        FaceScanState.set(true)
                        lifecycleScope.launch {
                            delay(3_500L)
                            FaceScanState.set(false)
                        }
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    FaceScanState.set(false)
                    IslandStateManager.setScreenLocked(false)
                    IslandStateManager.onUnlocked()
                    watchers.onUnlock()
                }
            }
        }
    }

    val isAttached: Boolean get() = view != null

    fun attach() {
        if (view != null || lifecycleRegistry.currentState == Lifecycle.State.DESTROYED) return

        // Garante uma única ilha na tela: a de Acessibilidade tem prioridade sobre a comum
        val other = active
        if (other != null && other !== this) {
            if (windowType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) other.detach() else return
        }
        active = this
        if (lifecycleRegistry.currentState == Lifecycle.State.INITIALIZED) {
            savedStateController.performRestore(null)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        Graph.settings.state.value.let { applyOffsets(it.position, it.offsetXDp, it.offsetYDp, it.belowStatusBar) }

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@IslandWindowController)
            setViewTreeSavedStateRegistryOwner(this@IslandWindowController)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent { IslandRoot() }
        }
        windowManager.addView(composeView, params)
        view = composeView

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        IslandStateManager.setScreenLocked(keyguard.isKeyguardLocked)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(context, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ambient.start()
        context.registerComponentCallbacks(configCallbacks)
        watchers.start(lifecycleScope)

        // Reposiciona a ilha ao vivo quando o usuário mexe nos ajustes de posição
        lifecycleScope.launch {
            Graph.settings.state
                .map { listOf(it.position, it.offsetXDp, it.offsetYDp, it.belowStatusBar) }
                .distinctUntilChanged()
                .collect {
                    if (fullscreen) return@collect // reposiciona ao fechar o card
                    val st = Graph.settings.state.value
                    applyOffsets(st.position, st.offsetXDp, st.offsetYDp, st.belowStatusBar)
                    view?.let { v -> runCatching { windowManager.updateViewLayout(v, params) } }
                }
        }

        // Card aberto: a janela ocupa a tela toda (abre suave e toque fora fecha).
        // Ao fechar, espera a animação terminar e volta a ser só do tamanho da ilha.
        lifecycleScope.launch {
            IslandStateManager.mode.collectLatest { m ->
                when (m) {
                    IslandMode.EXPANDED -> enterHost(HostMode.FULL)
                    // Aviso (mensagem, reunião, bem-estar, pesquisa, download...): a janela já cresce
                    // até o tamanho máximo do aviso antes de animar, então ele abre sem trancos
                    IslandMode.NOTIFICATION_PEEK -> if (host == HostMode.NONE) enterHost(HostMode.PEEK)
                    IslandMode.COLLAPSED -> if (host != HostMode.NONE) {
                        delay(520L)
                        exitFullscreen()
                    }
                }
            }
        }
    }

    /** NONE: janela do tamanho da ilha · PEEK: área fixa do aviso · FULL: tela toda (card aberto). */
    private enum class HostMode { NONE, PEEK, FULL }

    private var host = HostMode.NONE
    private val fullscreen: Boolean get() = host != HostMode.NONE
    private var savedFitInsets: Int? = null

    private fun enterHost(mode: HostMode) {
        val v = view ?: return
        if (host == mode) return
        val st = Graph.settings.state.value
        // Guarda onde a ilha está na tela (só quando a janela ainda é do tamanho da ilha)
        if (host == HostMode.NONE || IslandHost.anchor.value == null) {
            val loc = IntArray(2)
            v.getLocationOnScreen(loc)
            val align = when (st.position) {
                IslandPosition.LEFT -> -1
                IslandPosition.RIGHT -> 1
                IslandPosition.CENTER -> 0
            }
            IslandHost.set(HostAnchor(loc[0], loc[0] + v.width, loc[1], align))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                savedFitInsets = params.fitInsetsTypes
                params.fitInsetsTypes = 0
            }
        }
        val a = IslandHost.anchor.value ?: return
        host = mode
        params.gravity = Gravity.TOP or Gravity.START
        clearBlur()
        if (mode == HostMode.FULL) {
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.MATCH_PARENT
            params.x = 0
            params.y = 0
            applyBlur(st)
        } else {
            // Área fixa do aviso: largura do aviso e altura máxima dele
            val dm = context.resources.displayMetrics
            val density = dm.density
            val cfg = context.resources.configuration
            val scale = islandScale(st, cfg.smallestScreenWidthDp)
            val screenW = dm.widthPixels
            val margin = ((IslandLayout.OVERFLOW_DP + 6) * 2 * density).roundToInt()
            val peekW = minOf(st.peekWidthDp * scale * density, screenW - 24 * density).roundToInt() + margin
            val w = maxOf(peekW, a.right - a.left).coerceAtMost(screenW)
            val x = when (a.align) {
                -1 -> a.left
                1 -> a.right - w
                else -> (a.left + a.right) / 2 - w / 2
            }
            params.width = w
            params.height = ((IslandLayout.OVERFLOW_TOP_DP + IslandLayout.OVERFLOW_BOTTOM_DP + 230 * scale) * density).roundToInt()
            params.x = x.coerceIn(0, (screenW - w).coerceAtLeast(0))
            params.y = a.top.coerceAtLeast(0)
        }
        runCatching { windowManager.updateViewLayout(v, params) }
    }

    private fun clearBlur() {
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
        params.dimAmount = 0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            params.blurBehindRadius = 0
        }
    }

    /** Vidro: com o card aberto, o fundo fica desfocado na porcentagem escolhida (ou escurece, se o aparelho não desfocar). */
    private fun applyBlur(st: com.seupacote.dynamicisland.data.IslandSettings) {
        val pct = st.glassBlurPercent.coerceIn(0, 100)
        if (st.islandBackground == IslandBackground.SOLID || pct == 0) return
        val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
        if (canBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            params.blurBehindRadius = (pct * 1.5f * context.resources.displayMetrics.density / 2.6f).toInt().coerceAtLeast(1)
            params.dimAmount = 0.12f * pct / 100f
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
            params.dimAmount = 0.6f * pct / 100f
        }
    }

    private fun exitFullscreen() {
        if (!fullscreen) return
        host = HostMode.NONE
        params.width = WindowManager.LayoutParams.WRAP_CONTENT
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && savedFitInsets != null) {
            params.fitInsetsTypes = savedFitInsets!!
        }
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
        params.dimAmount = 0f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            params.blurBehindRadius = 0
        }
        val st = Graph.settings.state.value
        applyOffsets(st.position, st.offsetXDp, st.offsetYDp, st.belowStatusBar)
        IslandHost.set(null)
        view?.let { v -> runCatching { windowManager.updateViewLayout(v, params) } }
    }

    fun detach() {
        if (active === this) active = null
        if (fullscreen) { host = HostMode.NONE; IslandHost.set(null) }
        val v = view ?: return
        runCatching { context.unregisterReceiver(screenReceiver) }
        ambient.stop()
        runCatching { context.unregisterComponentCallbacks(configCallbacks) }
        watchers.stop()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        runCatching { windowManager.removeViewImmediate(v) }
        view = null
    }

    /** Distância horizontal entre o centro da tela e o furo/recorte da câmera (0 se não houver). */
    private fun cameraOffsetPx(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
        return runCatching {
            val metrics = windowManager.currentWindowMetrics
            val cutout = metrics.windowInsets.displayCutout ?: return 0
            val rect = cutout.boundingRectTop
            if (rect.isEmpty) return 0
            val screenCenter = metrics.bounds.width() / 2
            val offset = rect.centerX() - screenCenter
            // Recortes largos (notch) já ficam no centro; só ajusta furos pequenos fora do centro
            if (kotlin.math.abs(offset) < metrics.bounds.width() / 20) 0 else offset
        }.getOrDefault(0)
    }

    /** Reposiciona ao girar a tela, dobrar/desdobrar ou mudar o tamanho da fonte. */
    private val configCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            // Girou a tela com o card aberto: fecha o card e reposiciona
            if (fullscreen) {
                IslandStateManager.collapse()
                exitFullscreen()
                return
            }
            val st = Graph.settings.state.value
            applyOffsets(st.position, st.offsetXDp, st.offsetYDp, st.belowStatusBar)
            view?.let { v -> runCatching { windowManager.updateViewLayout(v, params) } }
        }

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
    }

    /** Altura da barra de status (relógio, câmera, bateria...). */
    private fun statusBarHeightPx(): Int {
        val fromInsets = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                windowManager.currentWindowMetrics.windowInsets
                    .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()).top
            }.getOrDefault(0)
        } else 0
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        val fromRes = if (id > 0) context.resources.getDimensionPixelSize(id) else 0
        return maxOf(fromInsets, fromRes)
    }

    /**
     * Posiciona a ilha no centro, no canto superior esquerdo ou no direito,
     * logo abaixo da barra de status (se ativado). Desconta a margem transparente
     * que deixa o personagem sair do círculo.
     */
    private fun applyOffsets(position: IslandPosition, xDp: Int, yDp: Int, belowStatusBar: Boolean) {
        val density = context.resources.displayMetrics.density
        val overflow = IslandLayout.OVERFLOW_DP
        when (position) {
            IslandPosition.CENTER -> {
                params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                // Em aparelhos com a câmera fora do centro, alinha a ilha com o furo da câmera
                params.x = (xDp * density).roundToInt() + cameraOffsetPx()
            }
            IslandPosition.LEFT -> {
                params.gravity = Gravity.TOP or Gravity.START
                params.x = ((SIDE_MARGIN_DP + xDp - overflow) * density).roundToInt()
            }
            IslandPosition.RIGHT -> {
                params.gravity = Gravity.TOP or Gravity.END
                params.x = ((SIDE_MARGIN_DP - xDp - overflow) * density).roundToInt()
            }
        }
        val top = if (belowStatusBar) statusBarHeightPx() else 0
        params.y = top + ((yDp - IslandLayout.OVERFLOW_TOP_DP) * density).roundToInt()
    }

    private companion object {
        const val SIDE_MARGIN_DP = 12

        /** A ilha que está na tela agora (no máximo uma). */
        @Volatile
        var active: IslandWindowController? = null
    }
}
