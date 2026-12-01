package com.quickrevive.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.quickrevive.app.notify.DeletedAlertNotifier
import com.quickrevive.app.ui.navigation.QuickReviveRoot
import com.quickrevive.app.ui.theme.QuickReviveTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container: AppContainer get() = (application as QuickReviveApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            QuickReviveTheme {
                QuickReviveRoot()
            }
        }

        if (savedInstanceState == null) {
            readOpenChat(intent)
            // Toda vez que o app abre: verifica em segundo plano, sem travar a tela.
            // Se houver versão nova, aparece um aviso na parte de baixo (UpdatePrompt).
            container.updateManager.check()
            lifecycleScope.launch { runCatching { container.applyRetention() } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readOpenChat(intent)
    }

    override fun onResume() {
        super.onResume()
        // Volta da tela "instalar apps desconhecidos": libera a instalação se a permissão foi dada.
        container.updateManager.onReturnedFromSettings()
    }

    private fun readOpenChat(intent: Intent?) {
        if (intent == null) return
        val chat = intent.getStringExtra(DeletedAlertNotifier.EXTRA_OPEN_CHAT) ?: return
        intent.removeExtra(DeletedAlertNotifier.EXTRA_OPEN_CHAT)
        container.pendingOpenChat.value = chat
    }
}
