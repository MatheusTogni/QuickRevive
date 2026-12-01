package com.quickrevive.app.feature.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.quickrevive.app.R
import com.quickrevive.app.capture.CaptureSetup
import com.quickrevive.app.capture.CaptureStatus
import com.quickrevive.app.ui.components.Notice
import com.quickrevive.app.ui.components.QrCard
import com.quickrevive.app.ui.theme.QrColors

/** Status das liberações, recalculado sempre que o usuário volta das telas do sistema. */
@Composable
fun rememberCaptureStatus(): CaptureStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(CaptureSetup.status(context)) }
    LifecycleResumeEffect(Unit) {
        status = CaptureSetup.status(context)
        onPauseOrDispose { }
    }
    return status
}

@Composable
fun OnboardingScreen(onSkip: () -> Unit) {
    val context = LocalContext.current
    val status = rememberCaptureStatus()
    var notifAsked by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifAsked = true }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Text("Quick Revive", style = MaterialTheme.typography.headlineMedium, color = QrColors.Accent)
        }
        Text(
            "Guarda as mensagens que chegam no WhatsApp para você ainda conseguir ler quando alguém apagar.",
            style = MaterialTheme.typography.bodyLarge,
            color = QrColors.TextDim,
        )

        if (!status.whatsappInstalled) {
            Notice("O WhatsApp não foi encontrado neste aparelho.", icon = Icons.Rounded.Warning, color = QrColors.Warning)
        }

        Step(
            number = 1,
            title = "Acesso às notificações",
            text = "É assim que o app lê as mensagens: pela notificação que o WhatsApp mostra. Na lista que abrir, ative o Quick Revive.",
            icon = Icons.Rounded.NotificationsActive,
            done = status.listenerEnabled,
            actionLabel = "Abrir acesso a notificações",
            onAction = { context.startActivity(CaptureSetup.listenerSettingsIntent()) },
        ) {
            if (CaptureSetup.needsRestrictedSettingsHint && !status.listenerEnabled) {
                Spacer(Modifier.height(8.dp))
                Notice(
                    "Se a opção aparecer cinza ou o Android disser \"configuração restrita\": abra Info do app, toque nos três pontinhos (⋮) no canto de cima e em \"Permitir configurações restritas\". Depois volte e tente de novo.",
                    icon = Icons.Rounded.Lock,
                    color = QrColors.Warning,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { context.startActivity(CaptureSetup.appDetailsIntent(context)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Abrir Info do app") }
            }
        }

        Step(
            number = 2,
            title = "Confirmar mensagens apagadas",
            text = "O WhatsApp não avisa quando alguém apaga uma mensagem: ele só some com a notificação, igual quando você lê a conversa. " +
                "Com esta opção, ao abrir a conversa no WhatsApp, o app vê se aparece \"Esta mensagem foi apagada\" e só então mostra a mensagem em Apagadas. " +
                "Na lista que abrir, toque em Quick Revive (pode estar em \"Apps instalados\" ou \"Serviços baixados\") e ative.",
            icon = Icons.Rounded.Visibility,
            done = status.screenServiceEnabled,
            actionLabel = "Abrir acessibilidade",
            onAction = { context.startActivity(CaptureSetup.accessibilitySettingsIntent()) },
        ) {
            if (CaptureSetup.needsRestrictedSettingsHint && !status.screenServiceEnabled) {
                Spacer(Modifier.height(8.dp))
                Notice(
                    "Se o Android disser \"configuração restrita\", faça o mesmo do passo 1: Info do app, três pontinhos (⋮), \"Permitir configurações restritas\".",
                    icon = Icons.Rounded.Lock,
                    color = QrColors.Warning,
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Step(
                number = 3,
                title = "Avisos de mensagem apagada",
                text = "Opcional. Permite que o app avise na hora quando alguém apagar uma mensagem.",
                icon = Icons.Rounded.Shield,
                done = status.notificationsAllowed,
                actionLabel = if (notifAsked) "Liberar nas configurações" else "Permitir avisos",
                onAction = {
                    if (notifAsked) context.startActivity(CaptureSetup.appDetailsIntent(context))
                    else notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            )
        }

        Step(
            number = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 4 else 3,
            title = "Rodar sem restrição de bateria",
            text = "Recomendado. Alguns celulares (Xiaomi, Samsung, Motorola) desligam apps em segundo plano e o app perde mensagens.",
            icon = Icons.Rounded.BatteryChargingFull,
            done = status.batteryUnrestricted,
            actionLabel = "Liberar bateria",
            onAction = {
                runCatching { context.startActivity(CaptureSetup.batteryIntent(context)) }
                    .onFailure { context.startActivity(CaptureSetup.appDetailsIntent(context)) }
            },
        )

        QrCard(title = "Como funciona", accent = QrColors.TextDim) {
            Text(
                "• Tudo fica só no seu celular: o app não tem conta nem servidor.\n" +
                    "• Só é guardado o que chega como notificação. Conversa aberta na tela, conversa silenciada ou notificações do WhatsApp desligadas não são capturadas.\n" +
                    "• Fotos, áudios e vídeos não são guardados, só o aviso de que foram enviados.\n" +
                    "• Uma mensagem só aparece em Apagadas depois que você abre a conversa no WhatsApp e o app vê o aviso de apagada.",
                style = MaterialTheme.typography.bodyMedium,
                color = QrColors.TextDim,
            )
        }

        TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (status.listenerEnabled) "Começar" else "Ver mensagens já guardadas")
        }
    }
}

@Composable
private fun Step(
    number: Int,
    title: String,
    text: String,
    icon: ImageVector,
    done: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    QrCard(
        title = "Passo $number",
        icon = icon,
        accent = if (done) QrColors.Positive else QrColors.Accent,
        trailing = {
            Icon(
                if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (done) "Feito" else "Pendente",
                tint = if (done) QrColors.Positive else QrColors.TextFaint,
                modifier = Modifier.size(20.dp),
            )
        },
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = QrColors.Text)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = QrColors.TextDim)
        if (!done) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = QrColors.Accent, contentColor = QrColors.OnAccent),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(actionLabel)
                }
            }
        }
        extra()
    }
}
