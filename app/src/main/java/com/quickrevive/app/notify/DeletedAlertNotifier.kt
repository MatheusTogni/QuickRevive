package com.quickrevive.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.quickrevive.app.MainActivity
import com.quickrevive.app.R
import com.quickrevive.app.data.db.MessageEntity

/** Notificação própria do app: "Fulano apagou uma mensagem". */
class DeletedAlertNotifier(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "deleted_alerts"
        const val EXTRA_OPEN_CHAT = "open_chat"
    }

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Mensagens apagadas",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Avisa quando alguém apaga uma mensagem no WhatsApp" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notifyDeleted(message: MessageEntity) {
        if (!canNotify()) return
        val who = if (message.isGroup) "${message.sender} em ${message.chat}" else message.sender
        val body = message.text ?: "Apagou antes de a mensagem ser guardada."

        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_CHAT, message.chat)
        val pending = PendingIntent.getActivity(
            context,
            message.chat.hashCode(),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_revive)
            .setContentTitle("$who apagou uma mensagem")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(message.id.toInt(), notification)
        } catch (_: SecurityException) {
            // Permissão revogada entre a checagem e o envio.
        }
    }
}
