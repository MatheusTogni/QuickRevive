package com.quickrevive.app.feature.chats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.quickrevive.app.AppContainer
import com.quickrevive.app.data.db.ChatSummary
import com.quickrevive.app.domain.Formatters
import com.quickrevive.app.ui.appViewModel
import com.quickrevive.app.ui.components.Avatar
import com.quickrevive.app.feature.onboarding.rememberCaptureStatus
import com.quickrevive.app.ui.components.EmptyState
import com.quickrevive.app.ui.components.Notice
import com.quickrevive.app.ui.components.QrCard
import com.quickrevive.app.ui.components.ScreenHeader
import com.quickrevive.app.ui.components.SearchField
import com.quickrevive.app.ui.components.Tag
import com.quickrevive.app.ui.theme.QrColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class ChatsViewModel(c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    val chats: StateFlow<List<ChatSummary>?> = query
        .flatMapLatest { c.messages.chats(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun ChatsScreen(onOpenChat: (String) -> Unit, onOpenSetup: () -> Unit) {
    val vm = appViewModel { ChatsViewModel(it) }
    val status = rememberCaptureStatus()
    val chats by vm.chats.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        item {
            ScreenHeader(title = "Conversas", subtitle = "Tudo o que o app guardou do WhatsApp")
            Spacer(Modifier.height(10.dp))
            if (!status.listenerEnabled) {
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
                Spacer(Modifier.height(10.dp))
            }
            SearchField(query, onChange = { vm.query.value = it }, placeholder = "Buscar conversa ou mensagem")
            Spacer(Modifier.height(8.dp))
        }
        val list = chats
        when {
            list == null -> Unit
            list.isEmpty() -> item {
                EmptyState(
                    icon = Icons.Rounded.Forum,
                    title = if (query.isBlank()) "Nenhuma conversa guardada" else "Nada encontrado",
                    message = if (query.isBlank()) {
                        "As mensagens aparecem aqui conforme chegam notificações do WhatsApp."
                    } else "Tente outro nome ou trecho da mensagem.",
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
            else -> items(list, key = { it.chat }) { chat ->
                ChatRow(chat, onClick = { onOpenChat(chat.chat) })
                HorizontalDivider(color = QrColors.Outline.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun ChatRow(chat: ChatSummary, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(chat.chat, chat.isGroup)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                chat.chat,
                style = MaterialTheme.typography.titleMedium,
                color = QrColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val last = chat.lastText
            val preview = when {
                last == null -> "Mensagem apagada"
                chat.isGroup && chat.lastSender != null -> "${chat.lastSender}: $last"
                else -> last
            }
            Text(
                preview,
                style = MaterialTheme.typography.bodyMedium,
                color = QrColors.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(Formatters.listStamp(chat.lastAt), style = MaterialTheme.typography.labelSmall, color = QrColors.TextFaint)
            if (chat.deletedCount > 0) {
                Tag(if (chat.deletedCount == 1) "1 apagada" else "${chat.deletedCount} apagadas", QrColors.Revived)
            }
        }
    }
}
