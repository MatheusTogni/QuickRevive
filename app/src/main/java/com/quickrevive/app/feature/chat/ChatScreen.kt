package com.quickrevive.app.feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.quickrevive.app.AppContainer
import com.quickrevive.app.data.db.MessageEntity
import com.quickrevive.app.ui.appViewModel
import com.quickrevive.app.ui.components.Avatar
import com.quickrevive.app.ui.components.EmptyState
import com.quickrevive.app.ui.components.MessageBubble
import com.quickrevive.app.ui.theme.QrColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(private val c: AppContainer, val chat: String) : ViewModel() {
    val messages: StateFlow<List<MessageEntity>?> = c.messages.messagesOf(chat)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val ignored: StateFlow<Boolean> = c.settings.ignoredChats.map { chat in it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setIgnored(value: Boolean) = viewModelScope.launch { c.settings.setChatIgnored(chat, value) }
    fun deleteChat() = viewModelScope.launch { c.messages.deleteChat(chat) }
}

@Composable
fun ChatScreen(chat: String, onBack: () -> Unit) {
    val vm = appViewModel { ChatViewModel(it, chat) }
    val messages by vm.messages.collectAsStateWithLifecycle()
    val ignored by vm.ignored.collectAsStateWithLifecycle()
    var onlyDeleted by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val list = messages
    val isGroup = list?.any { it.isGroup } == true
    val shown = list?.let { all -> if (onlyDeleted) all.filter { it.deleted } else all }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar", tint = QrColors.Text) }
            Avatar(chat, isGroup, size = 36)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(chat, style = MaterialTheme.typography.titleMedium, color = QrColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val deletedCount = list?.count { it.deleted } ?: 0
                Text(
                    buildString {
                        append("${list?.size ?: 0} guardadas")
                        if (deletedCount > 0) append(" · $deletedCount apagadas")
                        if (ignored) append(" · ignorada")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = QrColors.TextDim,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "Mais opções", tint = QrColors.Text) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (ignored) "Voltar a guardar esta conversa" else "Parar de guardar esta conversa") },
                        onClick = { menuOpen = false; vm.setIgnored(!ignored) },
                    )
                    DropdownMenuItem(
                        text = { Text("Apagar conversa do app", color = QrColors.Danger) },
                        onClick = { menuOpen = false; confirmDelete = true },
                    )
                }
            }
        }

        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !onlyDeleted,
                onClick = { onlyDeleted = false },
                label = { Text("Todas") },
                colors = chipColors(),
            )
            FilterChip(
                selected = onlyDeleted,
                onClick = { onlyDeleted = true },
                label = { Text("Só apagadas") },
                colors = chipColors(),
            )
        }

        when {
            shown == null -> Unit
            shown.isEmpty() -> EmptyState(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = if (onlyDeleted) "Nenhuma apagada nesta conversa" else "Conversa vazia",
                message = if (onlyDeleted) "Quando alguém apagar uma mensagem aqui, ela aparece em destaque." else "Nada guardado ainda.",
            )
            // A lista vem do banco da mais nova para a mais antiga; reverseLayout deixa a mais nova embaixo.
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                reverseLayout = true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.id }) { m -> MessageBubble(m, showSender = isGroup) }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Apagar \"$chat\"?") },
            text = { Text("Remove do Quick Revive todas as mensagens guardadas desta conversa, inclusive as apagadas. Não mexe no WhatsApp.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.deleteChat(); onBack() }) {
                    Text("Apagar", color = QrColors.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = QrColors.AccentDeep,
    selectedLabelColor = QrColors.Text,
    labelColor = QrColors.TextDim,
)
