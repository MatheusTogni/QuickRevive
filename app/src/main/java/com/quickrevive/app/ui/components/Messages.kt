package com.quickrevive.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quickrevive.app.data.db.MessageEntity
import com.quickrevive.app.domain.Formatters
import com.quickrevive.app.domain.MessageKind
import com.quickrevive.app.ui.theme.QrColors
import kotlin.math.absoluteValue

private val avatarColors = listOf(
    Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFF34D399), Color(0xFFFBBF24),
    Color(0xFFF472B6), Color(0xFF60A5FA), Color(0xFFFB923C), Color(0xFF2DD4BF),
)

/** Círculo com a inicial do contato (ou ícone de grupo), em cor estável por nome. */
@Composable
fun Avatar(name: String, isGroup: Boolean, modifier: Modifier = Modifier, size: Int = 44) {
    val color = avatarColors[name.hashCode().absoluteValue % avatarColors.size]
    Box(
        modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isGroup) {
            Icon(Icons.Rounded.Groups, null, tint = color, modifier = Modifier.size((size * 0.5f).dp))
        } else {
            Text(
                name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
                color = color,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** Texto da mensagem, com itálico para mídia e aviso para as que não deu tempo de guardar. */
@Composable
fun MessageText(message: MessageEntity, color: Color = QrColors.Text) {
    val kind = MessageKind.from(message.kind)
    val text = message.text
    when {
        kind == MessageKind.UNKNOWN || text == null -> Text(
            "Apagada antes de ser guardada (conversa aberta, silenciada ou sem notificação).",
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = FontStyle.Italic,
            color = QrColors.TextFaint,
        )
        kind == MessageKind.MEDIA -> Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontStyle = FontStyle.Italic,
            color = QrColors.TextDim,
        )
        else -> SelectionContainer {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
        }
    }
}

/** Balão de uma conversa. As apagadas ganham borda e etiqueta de destaque. */
@Composable
fun MessageBubble(message: MessageEntity, showSender: Boolean, modifier: Modifier = Modifier) {
    val deleted = message.deleted
    val deletedAt = message.deletedAt
    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    Column(
        modifier
            .widthIn(max = 320.dp)
            .clip(shape)
            .background(if (deleted) QrColors.Revived.copy(alpha = 0.10f) else QrColors.SurfaceHigh)
            .border(1.dp, if (deleted) QrColors.Revived.copy(alpha = 0.7f) else QrColors.Outline, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (showSender) {
            Text(message.sender, style = MaterialTheme.typography.labelLarge, color = QrColors.Accent)
            Spacer(Modifier.height(2.dp))
        }
        MessageText(message)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (deleted) Tag("apagada", QrColors.Revived)
            Text(
                if (deleted && deletedAt != null) {
                    "${Formatters.time(message.postedAt)} · apagada ${Formatters.relative(deletedAt)}"
                } else Formatters.time(message.postedAt),
                style = MaterialTheme.typography.labelSmall,
                color = QrColors.TextFaint,
            )
        }
    }
}

/** Cartão do feed de apagadas. */
@Composable
fun DeletedMessageCard(message: MessageEntity, onOpenChat: () -> Unit, modifier: Modifier = Modifier) {
    QrCard(modifier = modifier, accent = QrColors.Revived, onClick = onOpenChat) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(message.sender, isGroup = false, size = 36)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(message.sender, style = MaterialTheme.typography.titleMedium, color = QrColors.Text)
                if (message.isGroup) {
                    Text("em ${message.chat}", style = MaterialTheme.typography.bodySmall, color = QrColors.TextDim)
                }
            }
            Text(
                message.deletedAt?.let { Formatters.relative(it) } ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = QrColors.Revived,
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(10.dp))
        MessageText(message)
        Spacer(Modifier.height(6.dp))
        Text(
            "Enviada ${Formatters.relative(message.postedAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = QrColors.TextFaint,
            fontWeight = FontWeight.Normal,
        )
    }
}
