package com.seupacote.dynamicisland.service

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager

/**
 * Administrador do app usado APENAS para saber se a senha da tela de bloqueio
 * foi digitada certa ou errada (política "watch-login"). Não controla nada no aparelho.
 */
class IslandAdminReceiver : DeviceAdminReceiver() {

    override fun onPasswordFailed(context: Context, intent: Intent, user: UserHandle) {
        if (Graph.settings.state.value.passwordReactions) IslandStateManager.onPasswordFailed()
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent, user: UserHandle) {
        if (Graph.settings.state.value.passwordReactions) IslandStateManager.onPasswordSucceeded()
    }

    companion object {
        fun component(context: Context) = ComponentName(context, IslandAdminReceiver::class.java)

        fun isActive(context: Context): Boolean {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            return dpm.isAdminActive(component(context))
        }

        /** Intent que abre a tela do sistema para ativar o administrador. */
        fun activationIntent(context: Context): Intent =
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
                .putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Usado só para os olhos reagirem à senha: sorrir quando você acerta e ficar bravo quando erra."
                )
    }
}
