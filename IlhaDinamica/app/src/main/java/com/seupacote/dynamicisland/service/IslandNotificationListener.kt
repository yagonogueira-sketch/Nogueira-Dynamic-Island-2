package com.seupacote.dynamicisland.service

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.seupacote.dynamicisland.data.AlarmState
import com.seupacote.dynamicisland.data.AppFilterMode
import com.seupacote.dynamicisland.data.CallState
import com.seupacote.dynamicisland.data.NavInfo
import com.seupacote.dynamicisland.data.NavState
import com.seupacote.dynamicisland.data.DownloadInfo
import com.seupacote.dynamicisland.data.DownloadState
import com.seupacote.dynamicisland.data.NotifKind
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandStateManager

/** Escuta TODAS as notificações do sistema e as envia para a ilha (respeitando os filtros). */
class IslandNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        MediaWatcher.start(this)
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        MediaWatcher.stop()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        MediaWatcher.stop()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val settings = Graph.settings.state.value
        val n = sbn.notification

        // Ligação tocando, alarme tocando e navegação (Waze / Google Maps)
        if (handleSpecial(sbn, settings)) return

        // Downloads (qualquer app): a borda da ilha acompanha a porcentagem
        if (settings.downloadProgress && trackDownload(sbn)) return

        // Relógio do celular (alarme tocando, timer, cronômetro): sempre aparece, se ativado
        val isClock = settings.clockAlerts && (
            sbn.packageName in CLOCK_APPS ||
                n.category == Notification.CATEGORY_ALARM ||
                n.category == "stopwatch" || n.category == "reminder" && sbn.packageName.contains("clock")
            )

        // Filtro de apps escolhido na personalização
        if (!isClock) {
            when (settings.appFilterMode) {
                AppFilterMode.ALL -> if (sbn.packageName in settings.blockedApps) return
                AppFilterMode.SELECTED -> if (sbn.packageName !in settings.allowedApps) return
            }
        } else if (sbn.packageName in settings.blockedApps) return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (!isClock && settings.ignoreOngoing && (sbn.isOngoing || (n.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0)) return
        if (n.category == Notification.CATEGORY_TRANSPORT || n.category == Notification.CATEGORY_PROGRESS) {
            if (settings.ignoreOngoing) return
        }
        if (settings.ignoreSilent && isSilent(sbn)) return

        val extras = n.extras
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG))?.toString()?.trim().orEmpty()
        val text = (lastMessagingText(n)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val pm = packageManager
        val appName = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)
        // Ícones guardados em cache: não decodifica de novo a cada notificação
        val icon = iconCache.getOrPut(sbn.packageName) {
            runCatching { pm.getApplicationIcon(sbn.packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }

        val replyAction = n.actions?.firstOrNull { action ->
            action.remoteInputs?.any { it.allowFreeFormInput } == true
        }

        Graph.settings.rememberApp(sbn.packageName, appName)

        // Nome do contato (ou "Remetente • Grupo" em grupos)
        val group = isWhatsAppGroup(sbn.packageName, n, title)
        val displayName = if (group) {
            val groupName = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            val sender = lastMessageSender(n)
            listOfNotNull(sender, groupName).joinToString(" • ").ifBlank { title.ifEmpty { appName } }
        } else {
            title.ifEmpty { appName }
        }

        val alertOnce = (n.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0 &&
            IslandStateManager.active.value.any { it.key == sbn.key }

        IslandStateManager.onNewNotification(
            IslandNotification(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = appName,
                title = title.ifEmpty { appName },
                text = text,
                postedAt = sbn.postTime,
                appIcon = icon,
                contentIntent = n.contentIntent,
                replyAction = replyAction,
                isGroup = group,
                displayName = displayName,
                kind = if (isClock) NotifKind.CLOCK else NotifKind.MESSAGE,
            ),
            alert = !alertOnce
        )
    }

    /** Trata ligações, alarmes e navegação. Retorna true se a notificação já foi usada. */
    private fun handleSpecial(sbn: StatusBarNotification, settings: com.seupacote.dynamicisland.data.IslandSettings): Boolean {
        val n = sbn.notification
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        // Ligação: tocando (assustado) ou já atendida (encerra o susto)
        if (n.category == Notification.CATEGORY_CALL) {
            if (!settings.callReactions) return false
            val callType = extras.getInt("android.callType", 0) // 1 = chamada recebida
            val incoming = callType == 1 || (callType == 0 && n.fullScreenIntent != null)
            if (incoming) CallState.ring(sbn.key, title.ifEmpty { null }) else CallState.end(sbn.key)
            return true
        }

        // Alarme tocando: a ilha vibra (o aviso do relógio continua aparecendo normalmente)
        if (n.category == Notification.CATEGORY_ALARM && n.fullScreenIntent != null && settings.clockAlerts) {
            AlarmState.ring(sbn.key, title.ifEmpty { null })
        }

        // Navegação em rota: distância, instrução e seta da manobra
        if (settings.navigationEnabled && sbn.packageName in NAV_APPS &&
            (sbn.isOngoing || n.category == "navigation")
        ) {
            val sub = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
            val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
            val arrow = runCatching {
                (n.getLargeIcon()?.loadDrawable(this))?.toBitmap(96, 96)?.asImageBitmap()
            }.getOrNull()
            val appName = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
            }.getOrDefault("GPS")
            // Google Maps: título = distância ("200 m"), texto = instrução. Waze às vezes inverte.
            val titleIsDistance = Regex("""^\d+([.,]\d+)?\s*(m|km|ft|mi)\b""", RegexOption.IGNORE_CASE).containsMatchIn(title)
            val distance = if (titleIsDistance) title else Regex("""\d+([.,]\d+)?\s*(m|km)\b""").find(text)?.value ?: ""
            val instruction = when {
                titleIsDistance -> text.ifEmpty { big }
                else -> title.ifEmpty { text }
            }
            if (instruction.isNotEmpty() || distance.isNotEmpty()) {
                NavState.update(NavInfo(sbn.key, sbn.packageName, appName, distance, instruction, sub, arrow, n.contentIntent))
            }
            return true
        }
        return false
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        CallState.end(sbn.key)
        AlarmState.stop(sbn.key)
        NavState.clear(sbn.key)
        IslandStateManager.removeByKey(sbn.key)
        val d = DownloadState.info.value
        if (d != null && d.key == sbn.key) {
            DownloadState.clear(sbn.key)
            if (d.fraction >= 0.9f) downloadDone(d.title, d.appName)
        }
    }

    /** Notificação com barra de progresso de download? Atualiza a ilha e retorna true. */
    private fun trackDownload(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        val extras = n.extras
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (max <= 0 && !indeterminate) {
            // Terminou (a notificação perdeu a barra)
            val d = DownloadState.info.value
            if (d != null && d.key == sbn.key) {
                DownloadState.clear(sbn.key)
                downloadDone(d.title, d.appName)
            }
            return false
        }
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "").trim()
        val text = (extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: "").trim()
        val words = (title + " " + text).lowercase()
        val looksLikeDownload = n.category == Notification.CATEGORY_PROGRESS ||
            sbn.packageName in DOWNLOAD_APPS ||
            listOf("download", "baixando", "transferindo", "instalando", "atualizando", "%").any { it in words }
        if (!looksLikeDownload) return false

        val appName = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)
        val fraction = if (indeterminate || max <= 0) -1f else (progress.toFloat() / max).coerceIn(0f, 1f)
        DownloadState.update(DownloadInfo(sbn.key, title.ifBlank { appName }, appName, fraction))
        if (fraction >= 1f) {
            DownloadState.clear(sbn.key)
            downloadDone(title.ifBlank { appName }, appName)
        }
        return true
    }

    private var lastDoneKey: String? = null

    private fun downloadDone(title: String, appName: String) {
        val key = "download:$title"
        if (key == lastDoneKey) return
        lastDoneKey = key
        IslandStateManager.onNewNotification(
            IslandNotification(
                key = key, packageName = packageName, appName = appName,
                title = "Download concluído", text = title, postedAt = System.currentTimeMillis(),
                kind = NotifKind.DOWNLOAD,
            )
        )
    }

    private fun isSilent(sbn: StatusBarNotification): Boolean {
        val ranking = Ranking()
        return currentRanking?.getRanking(sbn.key, ranking) == true &&
            ranking.importance < NotificationManager.IMPORTANCE_DEFAULT
    }

    /** Detecta mensagens de grupos do WhatsApp (e WhatsApp Business). */
    private fun isWhatsAppGroup(pkg: String, n: Notification, title: String): Boolean {
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return false
        val extras = n.extras
        if (Build.VERSION.SDK_INT >= 28 && extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) return true
        if (!extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).isNullOrBlank()) return true
        // Formato antigo: "Nome do grupo: Remetente" ou "Remetente @ Nome do grupo"
        return title.contains(": ") || title.contains(" @ ")
    }

    /** Quem mandou a última mensagem (MessagingStyle). */
    private fun lastMessageSender(n: Notification): String? {
        val messages: Array<Parcelable>? = if (Build.VERSION.SDK_INT >= 33) {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION")
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        val last = messages?.lastOrNull() as? android.os.Bundle ?: return null
        last.getCharSequence("sender")?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
        if (Build.VERSION.SDK_INT >= 28) {
            val person: android.app.Person? = if (Build.VERSION.SDK_INT >= 33) {
                last.getParcelable("sender_person", android.app.Person::class.java)
            } else {
                @Suppress("DEPRECATION")
                last.getParcelable("sender_person") as? android.app.Person
            }
            return person?.name?.toString()
        }
        return null
    }

    /** Em apps de chat (MessagingStyle), pega o texto da última mensagem. */
    private fun lastMessagingText(n: Notification): CharSequence? {
        val messages: Array<Parcelable>? = if (Build.VERSION.SDK_INT >= 33) {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION")
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        val last = messages?.lastOrNull() as? android.os.Bundle ?: return null
        return last.getCharSequence("text")
    }

    private val iconCache = HashMap<String, androidx.compose.ui.graphics.ImageBitmap?>()

    companion object {
        /** Apps de relógio mais comuns (Google, Samsung, Xiaomi, Motorola, OnePlus...). */
        /** Apps de GPS em rota. */
        val NAV_APPS = setOf("com.google.android.apps.maps", "com.waze", "com.google.android.apps.mapslite", "com.here.app.maps")

        val CLOCK_APPS = setOf(
            "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
            "com.miui.clock", "com.android.alarmclock", "com.motorola.timeweatherwidget",
            "com.oneplus.deskclock", "com.coloros.alarmclock", "com.oplus.alarmclock",
            "com.huawei.deskclock", "com.hihonor.deskclock", "com.lge.clock", "com.asus.deskclock",
        )

        private val DOWNLOAD_APPS = setOf(
            "com.android.providers.downloads", "com.android.vending", "com.android.chrome",
            "com.google.android.apps.docs", "org.telegram.messenger", "com.brave.browser",
            "org.mozilla.firefox", "com.sec.android.app.sbrowser", "com.microsoft.emmx",
        )

        @Volatile
        var instance: IslandNotificationListener? = null
            private set

        /** Remove a notificação também da barra do sistema. */
        fun cancel(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }
    }
}
