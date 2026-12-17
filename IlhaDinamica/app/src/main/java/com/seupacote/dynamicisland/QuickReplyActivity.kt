package com.seupacote.dynamicisland

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.seupacote.dynamicisland.ai.AiClient
import com.seupacote.dynamicisland.characters.Characters
import com.seupacote.dynamicisland.data.ChatMessage
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.service.NotificationActions
import com.seupacote.dynamicisland.ui.theme.IslandTheme
import kotlinx.coroutines.launch

/** Caixa de resposta rápida aberta pela ilha, com sugestão de resposta por IA. */
class QuickReplyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val key = intent.getStringExtra(EXTRA_KEY)
        val notification = IslandStateManager.active.value.firstOrNull { it.key == key }
            ?: IslandStateManager.history.value.firstOrNull { it.key == key }
        if (notification == null || notification.replyAction == null) {
            Toast.makeText(this, "Esta notificação não aceita resposta rápida.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setContent {
            IslandTheme {
                QuickReplySheet(
                    n = notification,
                    onSend = { text ->
                        val ok = NotificationActions.sendReply(this, notification, text)
                        Toast.makeText(this, if (ok) "Resposta enviada" else "Não foi possível enviar", Toast.LENGTH_SHORT).show()
                        if (ok) IslandStateManager.removeByKey(notification.key)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_KEY = "notification_key"
    }
}

@Composable
private fun QuickReplySheet(n: IslandNotification, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.navigationBarsPadding().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    n.appIcon?.let {
                        Image(it, null, Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(10.dp))
                    }
                    Column {
                        Text(n.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                        Text(n.appName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (n.text.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(n.text, style = MaterialTheme.typography.bodyMedium, maxLines = 6)
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text("Escreva sua resposta…") },
                    shape = RoundedCornerShape(18.dp),
                    maxLines = 5,
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = !loading,
                        onClick = {
                            loading = true; error = null
                            scope.launch {
                                val s = Graph.settings.state.value
                                val prompt = "Recebi esta mensagem de \"${n.title}\" pelo ${n.appName}: \"${n.text}\". " +
                                    "Sugira UMA resposta curta e natural que eu possa enviar. Responda só com o texto da resposta, sem aspas."
                                AiClient.chat(s, Characters.personaFor(s), listOf(ChatMessage(true, prompt)))
                                    .onSuccess { text = it.trim().trim('"') }
                                    .onFailure { error = it.message }
                                loading = false
                            }
                        }
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sugerir com IA")
                    }
                    Button(onClick = { onSend(text.trim()) }, enabled = text.isNotBlank()) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enviar")
                    }
                }
            }
        }
    }
}
