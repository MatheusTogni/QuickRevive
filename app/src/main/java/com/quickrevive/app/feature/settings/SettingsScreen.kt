package com.quickrevive.app.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.quickrevive.app.AppContainer
import com.quickrevive.app.capture.CaptureSetup
import com.quickrevive.app.domain.RetentionPolicy
import com.quickrevive.app.feature.onboarding.rememberCaptureStatus
import com.quickrevive.app.ui.appViewModel
import com.quickrevive.app.ui.components.InfoRow
import com.quickrevive.app.ui.components.Notice
import com.quickrevive.app.ui.components.QrCard
import com.quickrevive.app.ui.components.ScreenHeader
import com.quickrevive.app.ui.components.StatusDot
import com.quickrevive.app.ui.theme.QrColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val alerts = c.settings.deletedAlerts.state(true)
    val retention = c.settings.retentionDays.state(RetentionPolicy.DEFAULT_DAYS)
    val ignored = c.settings.ignoredChats.state(emptySet())
    val total = c.messages.count.state(0)
    val deletedTotal = c.messages.deletedCount.state(0)
    val connected = c.listenerConnected

    val installedVersion: String = c.updateManager.installedVersionName
    val installedCode: Long = c.updateManager.installedVersionCode

    fun setAlerts(value: Boolean) = viewModelScope.launch { c.settings.setDeletedAlerts(value) }
    fun setRetention(days: Int) = viewModelScope.launch {
        c.settings.setRetentionDays(days)
        c.applyRetention()
    }
    fun unignore(chat: String) = viewModelScope.launch { c.settings.setChatIgnored(chat, false) }
    fun deleteAll() = viewModelScope.launch { c.messages.deleteAll() }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onOpenSetup: () -> Unit) {
    val vm = appViewModel { SettingsViewModel(it) }
    val context = LocalContext.current
    val status = rememberCaptureStatus()
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val retention by vm.retention.collectAsStateWithLifecycle()
    val ignored by vm.ignored.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    val deletedTotal by vm.deletedTotal.collectAsStateWithLifecycle()
    val connected by vm.connected.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader(title = "Ajustes") }

        item {
            QrCard(title = "Captura", icon = Icons.Rounded.Sensors) {
                val (color, label) = when {
                    !status.listenerEnabled -> QrColors.Danger to "Desligada"
                    connected -> QrColors.Positive to "Ativa"
                    else -> QrColors.Warning to "Liberada, aguardando o Android ligar o serviço"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(color, pulsing = status.listenerEnabled && connected)
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.titleMedium, color = color)
                }
                Spacer(Modifier.height(8.dp))
                InfoRow("Acesso às notificações", if (status.listenerEnabled) "liberado" else "bloqueado")
                InfoRow("Confirmar apagadas (acessibilidade)", if (status.screenServiceEnabled) "ligado" else "desligado")
                InfoRow("Bateria sem restrição", if (status.batteryUnrestricted) "sim" else "não")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    InfoRow("Permissão de avisos", if (status.notificationsAllowed) "liberada" else "bloqueada")
                }
                if (!status.listenerEnabled || !status.screenServiceEnabled || !status.batteryUnrestricted) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenSetup, modifier = Modifier.fillMaxWidth()) { Text("Abrir passo a passo") }
                } else {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { context.startActivity(CaptureSetup.listenerSettingsIntent()) }) {
                        Text("Gerenciar acesso às notificações")
                    }
                }
            }
        }

        item {
            QrCard(title = "Avisos", icon = Icons.Rounded.NotificationsActive) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Avisar quando alguém apagar uma mensagem",
                        style = MaterialTheme.typography.bodyLarge,
                        color = QrColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = alerts,
                        onCheckedChange = { on ->
                            vm.setAlerts(on)
                            if (on && !status.notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = QrColors.Accent, checkedThumbColor = QrColors.OnAccent),
                    )
                }
            }
        }

        item {
            QrCard(title = "Guardar mensagens por", icon = Icons.Rounded.History) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RetentionPolicy.OPTIONS.forEach { days ->
                        FilterChip(
                            selected = retention == days,
                            onClick = { vm.setRetention(days) },
                            label = { Text(RetentionPolicy.label(days)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = QrColors.AccentDeep,
                                selectedLabelColor = QrColors.Text,
                                labelColor = QrColors.TextDim,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Notice("Vale para as mensagens comuns. As apagadas ficam guardadas até você limpar.")
            }
        }

        item {
            QrCard(title = "Conversas ignoradas", icon = Icons.Rounded.Block) {
                if (ignored.isEmpty()) {
                    Notice("Nenhuma. Para parar de guardar uma conversa, abra-a e use o menu (⋮).")
                } else {
                    ignored.sorted().forEach { chat ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                chat,
                                style = MaterialTheme.typography.bodyLarge,
                                color = QrColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { vm.unignore(chat) }) {
                                Icon(Icons.Rounded.Close, "Voltar a guardar $chat", tint = QrColors.TextDim)
                            }
                        }
                    }
                }
            }
        }

        item {
            QrCard(title = "Dados", icon = Icons.Rounded.DeleteForever, accent = QrColors.Danger) {
                InfoRow("Mensagens guardadas", total.toString())
                InfoRow("Apagadas recuperadas", deletedTotal.toString())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth(), enabled = total > 0) {
                    Text("Apagar tudo do Quick Revive", color = if (total > 0) QrColors.Danger else QrColors.TextFaint)
                }
            }
        }

        item {
            QrCard(title = "Sobre", icon = Icons.Rounded.Info, accent = QrColors.TextDim) {
                InfoRow("Versão", "${vm.installedVersion} (${vm.installedCode})")
                Notice("Novas versões são procuradas sozinhas toda vez que o app abre.")
                Spacer(Modifier.height(10.dp))
                Text(
                    "As mensagens ficam só neste celular, sem conta e sem servidor. A única conexão com a internet é a verificação de atualizações no GitHub.\n\n" +
                        "Só é guardado o que chega como notificação do WhatsApp: conversa aberta na tela, conversa silenciada ou notificações desligadas não são capturadas. Fotos, áudios e vídeos não são guardados.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = QrColors.TextDim,
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Apagar tudo?") },
            text = { Text("Remove todas as mensagens guardadas, inclusive as apagadas recuperadas. Não dá para desfazer.") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.deleteAll() }) { Text("Apagar tudo", color = QrColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } },
        )
    }
}
