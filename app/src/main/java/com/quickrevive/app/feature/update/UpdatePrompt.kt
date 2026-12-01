package com.quickrevive.app.feature.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quickrevive.app.domain.Formatters
import com.quickrevive.app.ui.appContainer
import com.quickrevive.app.ui.theme.QrColors
import com.quickrevive.app.update.UpdateState

/**
 * Aviso de atualização na parte de baixo da tela. A verificação roda em segundo plano ao abrir o app;
 * nada aparece enquanto ela acontece, nem se falhar (sem internet etc.). Só aparece quando há versão nova.
 */
@Composable
fun UpdatePrompt(modifier: Modifier = Modifier) {
    val manager = appContainer().updateManager
    val state by manager.state.collectAsStateWithLifecycle()
    val dismissed by manager.bannerDismissed.collectAsStateWithLifecycle()

    // Erro só interessa depois que o usuário pediu para atualizar (tem info); falha na verificação fica em silêncio.
    val visible = !dismissed && when (val s = state) {
        is UpdateState.Available, is UpdateState.Downloading, is UpdateState.ReadyToInstall,
        is UpdateState.NeedsPermission, is UpdateState.Installing -> true
        is UpdateState.Error -> s.info != null
        else -> false
    }
    // Guarda o último estado visível para a animação de saída não piscar vazia.
    val lastVisible = remember { arrayOf<UpdateState>(UpdateState.Idle) }
    if (visible) lastVisible[0] = state
    val shown = lastVisible[0]

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .shadow(12.dp, shape)
                .clip(shape)
                .background(QrColors.SurfaceHigh)
                .border(1.dp, QrColors.Accent.copy(alpha = 0.6f), shape)
                .padding(16.dp),
        ) {
            when (val s = shown) {
                is UpdateState.Available -> {
                    Header("Nova versão ${s.info.versionName} disponível")
                    if (s.info.releaseNotes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            s.info.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = QrColors.TextDim,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Quer atualizar agora?", style = MaterialTheme.typography.bodyMedium, color = QrColors.Text)
                    Actions(
                        primary = "Atualizar",
                        onPrimary = manager::downloadAndInstall,
                        secondary = "Depois",
                        onSecondary = manager::dismissBanner,
                    )
                }
                is UpdateState.Downloading -> {
                    Header("Baixando atualização ${s.info.versionName}")
                    Spacer(Modifier.height(8.dp))
                    val total = s.total
                    if (total != null && total > 0) {
                        LinearProgressIndicator(
                            progress = { (s.downloaded.toFloat() / total).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = QrColors.Accent,
                            trackColor = QrColors.Surface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${Formatters.bytes(s.downloaded)} de ${Formatters.bytes(total)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = QrColors.TextDim,
                        )
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = QrColors.Accent, trackColor = QrColors.Surface)
                    }
                    Text(
                        "Pode continuar usando o app; o instalador abre quando terminar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = QrColors.TextFaint,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Actions(
                        primary = null,
                        onPrimary = {},
                        secondary = "Cancelar",
                        onSecondary = {
                            manager.cancelDownload()
                            manager.dismissBanner()
                        },
                    )
                }
                is UpdateState.NeedsPermission -> {
                    Header("Falta uma autorização")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Permita que o Quick Revive instale atualizações (\"Permitir desta fonte\") e volte para o app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = QrColors.TextDim,
                    )
                    Actions("Abrir autorização", manager::install, "Depois", manager::dismissBanner)
                }
                is UpdateState.ReadyToInstall, is UpdateState.Installing -> {
                    Header("Atualização pronta para instalar")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Confirme na tela do Android. Suas mensagens guardadas continuam lá.",
                        style = MaterialTheme.typography.bodySmall,
                        color = QrColors.TextDim,
                    )
                    Actions("Instalar", manager::install, "Depois", manager::dismissBanner)
                }
                is UpdateState.Error -> {
                    Header("Não deu para atualizar", warning = true)
                    Spacer(Modifier.height(4.dp))
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = QrColors.TextDim)
                    Actions(
                        primary = "Tentar de novo",
                        onPrimary = { if (s.file != null) manager.install() else manager.downloadAndInstall() },
                        secondary = "Depois",
                        onSecondary = manager::dismissBanner,
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun Header(text: String, warning: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (warning) Icons.Rounded.Warning else Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = if (warning) QrColors.Warning else QrColors.Accent,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = QrColors.Text)
    }
}

@Composable
private fun Actions(primary: String?, onPrimary: () -> Unit, secondary: String, onSecondary: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        TextButton(onClick = onSecondary) { Text(secondary, color = QrColors.TextDim) }
        if (primary != null) {
            Button(
                onClick = onPrimary,
                colors = ButtonDefaults.buttonColors(containerColor = QrColors.Accent, contentColor = QrColors.OnAccent),
            ) { Text(primary) }
        }
    }
}
