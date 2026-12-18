package com.seupacote.dynamicisland.service

import android.app.ActivityOptions
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.seupacote.dynamicisland.AssistantActivity
import com.seupacote.dynamicisland.MainActivity
import com.seupacote.dynamicisland.QuickReplyActivity
import com.seupacote.dynamicisland.data.CalendarRepository
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.NotifKind
import com.seupacote.dynamicisland.data.IslandStateManager

/** Ações disparadas a partir da ilha. */
object NotificationActions {

    private fun bgStartOptions(): Bundle? =
        if (Build.VERSION.SDK_INT >= 34) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
        } else null

    /** Abre o app/conversa que gerou a notificação. */
    fun open(context: Context, n: IslandNotification) {
        if (n.kind == NotifKind.CALENDAR && n.eventId != null) {
            CalendarRepository.openEvent(context, n.eventId, n.eventBegin)
            IslandStateManager.removeByKey(n.key)
            IslandStateManager.collapse()
            return
        }
        if (n.packageName == context.packageName) {
            // Avisos do próprio app (foco, bem-estar, tarefas): abre a aba certa
            openMain(
                context,
                when (n.kind) {
                    NotifKind.FOCUS, NotifKind.WELLBEING -> "foco"
                    NotifKind.TASK, NotifKind.CALENDAR -> "agenda"
                    else -> "inicio"
                }
            )
            IslandStateManager.removeByKey(n.key)
            return
        }
        val pi = n.contentIntent
        if (pi != null) {
            runCatching { pi.send(context, 0, null, null, null, null, bgStartOptions()) }
                .onFailure { launchApp(context, n.packageName) }
        } else {
            launchApp(context, n.packageName)
        }
        IslandStateManager.removeByKey(n.key)
        IslandStateManager.collapse()
    }

    private fun launchApp(context: Context, pkg: String) {
        context.packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(it) }
        }
    }

    /** Entra na reunião (Meet, Zoom, Teams). */
    fun joinMeeting(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        IslandStateManager.collapse()
    }

    /** Envia uma resposta usando o RemoteInput da notificação (WhatsApp, Telegram, SMS...). */
    fun sendReply(context: Context, n: IslandNotification, message: String): Boolean {
        val action = n.replyAction ?: return false
        val inputs = action.remoteInputs ?: return false
        val results = Bundle().apply { inputs.forEach { putCharSequence(it.resultKey, message) } }
        val fillIn = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        RemoteInput.addResultsToIntent(inputs, fillIn, results)
        return runCatching {
            action.actionIntent.send(context, 0, fillIn, null, null, null, bgStartOptions())
            true
        }.getOrDefault(false)
    }

    fun openQuickReply(context: Context, n: IslandNotification) {
        context.startActivity(
            Intent(context, QuickReplyActivity::class.java)
                .putExtra(QuickReplyActivity.EXTRA_KEY, n.key)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        IslandStateManager.collapse()
    }

    /** Abre a conversa com a IA por cima de tudo ([voice] = já começa ouvindo). */
    fun openAssistant(context: Context, voice: Boolean) {
        context.startActivity(
            Intent(context, AssistantActivity::class.java)
                .putExtra(AssistantActivity.EXTRA_VOICE, voice)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        IslandStateManager.collapse()
    }

    /** Pesquisa com a IA o texto selecionado (ou uma pergunta pronta, como "sobre esta música"). */
    fun searchWithAi(context: Context, text: String) {
        context.startActivity(
            Intent(context, AssistantActivity::class.java)
                .putExtra(AssistantActivity.EXTRA_QUERY, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        IslandStateManager.removeByKey("search")
        IslandStateManager.collapse()
    }

    fun openMain(context: Context, tab: String) {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_TAB, tab)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        IslandStateManager.collapse()
    }
}
