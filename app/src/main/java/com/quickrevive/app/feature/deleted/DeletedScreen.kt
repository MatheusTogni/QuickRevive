package com.quickrevive.app.feature.deleted

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.quickrevive.app.AppContainer
import com.quickrevive.app.data.db.MessageEntity
import com.quickrevive.app.feature.onboarding.rememberCaptureStatus
import com.quickrevive.app.ui.appViewModel
import com.quickrevive.app.ui.components.DeletedMessageCard
import com.quickrevive.app.ui.components.EmptyState
import com.quickrevive.app.ui.components.Notice
import com.quickrevive.app.ui.components.QrCard
import com.quickrevive.app.ui.components.ScreenHeader
import com.quickrevive.app.ui.components.SearchField
import com.quickrevive.app.ui.theme.QrColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class DeletedViewModel(c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    val items: StateFlow<List<MessageEntity>?> = query
        .flatMapLatest { c.messages.deleted(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun DeletedScreen(onOpenChat: (String) -> Unit, onOpenSetup: () -> Unit) {
    val vm = appViewModel { DeletedViewModel(it) }
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val status = rememberCaptureStatus()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = "Apagadas",
                subtitle = items?.let { if (it.size == 1) "1 mensagem recuperada" else "${it.size} mensagens recuperadas" },
            )
        }
        if (!status.listenerEnabled) {
            item {
                QrCard(
                    title = "Captura desligada",
                    icon = Icons.Rounded.NotificationsOff,
                    accent = QrColors.Warning,
                    onClick = onOpenSetup,
                ) {
                    Notice(
                        "O acesso às notificações está desligado, então nenhuma mensagem nova está sendo guardada. Toque para ligar.",
                        color = QrColors.Warning,
                    )
                }
            }
        }
        if (status.listenerEnabled && !status.screenServiceEnabled) {
            item {
                QrCard(
                    title = "Confirmação de apagadas desligada",
                    icon = Icons.Rounded.VisibilityOff,
                    accent = QrColors.Warning,
                    onClick = onOpenSetup,
                ) {
                    Notice(
                        "O WhatsApp só some com a notificação quando alguém apaga uma mensagem. Para elas aparecerem aqui, ative a confirmação pela acessibilidade. Toque para ver o passo a passo.",
                        color = QrColors.Warning,
                    )
                }
            }
        }
        item { SearchField(query, onChange = { vm.query.value = it }, placeholder = "Buscar por nome ou texto") }

        val list = items
        when {
            list == null -> Unit
            list.isEmpty() -> item {
                EmptyState(
                    icon = Icons.Rounded.AutoDelete,
                    title = if (query.isBlank()) "Nenhuma mensagem apagada ainda" else "Nada encontrado",
                    message = if (query.isBlank()) {
                        "Quando alguém apagar uma mensagem que o app já tinha guardado, ela aparece aqui depois que você abrir a conversa no WhatsApp."
                    } else "Tente outro nome ou trecho da mensagem.",
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                )
            }
            else -> items(list, key = { it.id }) { m ->
                DeletedMessageCard(m, onOpenChat = { onOpenChat(m.chat) })
            }
        }
    }
}
