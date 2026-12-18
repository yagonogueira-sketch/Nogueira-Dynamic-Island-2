package com.seupacote.dynamicisland.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.seupacote.dynamicisland.MainActivity
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Hospeda a ilha como sobreposição comum (TYPE_APPLICATION_OVERLAY).
 * Se o serviço de Acessibilidade estiver ativo, ele assume e este serviço se encerra
 * para não existirem duas ilhas na tela.
 */
class DynamicIslandService : Service() {

    private var controller: IslandWindowController? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        startAsForeground()

        if (!Settings.canDrawOverlays(this) || IslandStateManager.accessibilityHost.value) {
            stopSelf()
            return
        }

        controller = IslandWindowController(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY).also { it.attach() }

        scope.launch {
            IslandStateManager.accessibilityHost.filter { it }.first()
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Graph.settings.update { it.copy(enabled = false) }
            stopSelf()
            return START_NOT_STICKY
        }
        // Se a ilha não está na tela (ex.: a de Acessibilidade acabou de sair), mostra de novo
        if (controller?.isAttached != true && Settings.canDrawOverlays(this) && !IslandStateManager.accessibilityHost.value) {
            controller?.detach()
            controller = IslandWindowController(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY).also { it.attach() }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Ilha Dinâmica em execução", NotificationManager.IMPORTANCE_MIN).apply {
                    setShowBadge(false)
                    description = "Mantém a ilha ativa. Você pode ocultar este canal nas configurações."
                }
            )
        }
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, DynamicIslandService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Ilha Dinâmica ativa")
            .setContentText("Toque para personalizar")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openApp)
            .addAction(0, "Pausar", stop)
            .build()

        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
    }

    override fun onDestroy() {
        controller?.detach()
        controller = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "dynamic_island_channel"
        private const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "com.seupacote.dynamicisland.STOP"

        /** Liga a ilha usando o melhor host disponível. */
        fun start(context: Context) {
            if (IslandStateManager.accessibilityHost.value) return
            if (!Settings.canDrawOverlays(context)) return
            runCatching {
                androidx.core.content.ContextCompat.startForegroundService(
                    context, Intent(context, DynamicIslandService::class.java)
                )
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DynamicIslandService::class.java))
        }
    }
}
