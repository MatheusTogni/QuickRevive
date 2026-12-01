package com.quickrevive.app

import android.content.Context
import com.quickrevive.app.data.db.AppDatabase
import com.quickrevive.app.data.repo.MessageRepository
import com.quickrevive.app.data.repo.SettingsStore
import com.quickrevive.app.notify.DeletedAlertNotifier
import com.quickrevive.app.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/** Injeção de dependências manual: um único lugar cria e compartilha os serviços do app. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Escopo do processo, para tarefas que não devem morrer ao trocar de tela. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val settings = SettingsStore(appContext)
    val messages by lazy { MessageRepository(database) }
    val notifier = DeletedAlertNotifier(appContext)

    /** Se o serviço de captura está conectado agora (atualizado pelo próprio serviço). */
    val listenerConnected = MutableStateFlow(false)

    /** Conversa pedida por um toque na notificação de mensagem apagada. */
    val pendingOpenChat = MutableStateFlow<String?>(null)

    val updateManager by lazy { UpdateManager(appContext, settings, appScope) }

    /** Remove as mensagens comuns mais antigas que a retenção escolhida. */
    suspend fun applyRetention() {
        messages.applyRetention(settings.retentionDays.first())
    }

    /** Manutenção ao abrir o app ou religar o serviço: junta conversas duplicadas e aplica a retenção. */
    suspend fun maintenance() {
        runCatching { messages.repairNames() }
        runCatching { applyRetention() }
        runCatching { messages.expirePending() }
    }
}
