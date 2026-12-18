package com.seupacote.dynamicisland.service

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.seupacote.dynamicisland.data.AppFilterMode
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

        // Filtro de apps escolhido na personalização
        when (settings.appFilterMode) {
            AppFilterMode.ALL -> if (sbn.packageName in settings.blockedApps) return
            AppFilterMode.SELECTED -> if (sbn.packageName !in settings.allowedApps) return
        }
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (settings.ignoreOngoing && (sbn.isOngoing || (n.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0)) return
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
        val icon = runCatching {
            pm.getApplicationIcon(sbn.packageName).toBitmap(96, 96).asImageBitmap()
        }.getOrNull()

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
            ),
            alert = !alertOnce
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        IslandStateManager.removeByKey(sbn.key)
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

    companion object {
        @Volatile
        var instance: IslandNotificationListener? = null
            private set

        /** Remove a notificação também da barra do sistema. */
        fun cancel(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }
    }
}
