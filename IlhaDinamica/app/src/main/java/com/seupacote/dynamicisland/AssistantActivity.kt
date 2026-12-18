package com.seupacote.dynamicisland

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.seupacote.dynamicisland.ui.screens.AssistantPanel
import com.seupacote.dynamicisland.ui.theme.IslandTheme

/** Janelinha para conversar com a IA direto da ilha (texto ou voz). */
class AssistantActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val voice = intent.getBooleanExtra(EXTRA_VOICE, false) && savedInstanceState == null
        // Texto selecionado: vem da ilha (EXTRA_QUERY) ou do menu de seleção de texto do Android
        val query = if (savedInstanceState != null) null else
            intent.getStringExtra(EXTRA_QUERY)
                ?: intent.getCharSequenceExtra(android.content.Intent.EXTRA_PROCESS_TEXT)?.toString()

        setContent {
            IslandTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        AssistantPanel(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(16.dp)
                                .heightIn(max = 520.dp),
                            compact = true,
                            autoVoice = voice && query == null,
                            autoSearch = query,
                            onClose = { finish() }
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_VOICE = "voice"
        const val EXTRA_QUERY = "query"
    }
}
