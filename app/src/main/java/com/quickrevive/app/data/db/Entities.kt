package com.quickrevive.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["msg_key"], unique = true),
        Index(value = ["deletion_key"], unique = true),
        Index(value = ["chat", "posted_at"]),
        Index(value = ["deleted", "deleted_at"]),
        Index(value = ["pending_since"]),
    ],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Chave de deduplicação ([com.quickrevive.app.domain.MessageKey]). */
    @ColumnInfo(name = "msg_key") val key: String,
    val chat: String,
    val sender: String,
    /** Texto original; null quando a mensagem foi apagada antes de ser capturada. */
    val text: String?,
    /** [com.quickrevive.app.domain.MessageKind] por nome. */
    val kind: String,
    @ColumnInfo(name = "is_group") val isGroup: Boolean,
    /** Horário da mensagem segundo o WhatsApp. */
    @ColumnInfo(name = "posted_at") val postedAt: Long,
    /** Quando o app guardou a mensagem (base da retenção). */
    @ColumnInfo(name = "captured_at") val capturedAt: Long,
    val deleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    /** Chave do aviso "apagada" que marcou esta mensagem; impede marcar duas mensagens pelo mesmo aviso. */
    @ColumnInfo(name = "deletion_key") val deletionKey: String? = null,
    /**
     * Quando a notificação desta mensagem sumiu sem aviso. O WhatsApp faz isso tanto ao apagar quanto
     * ao ler a conversa; a mensagem fica pendente até o serviço de acessibilidade ver a conversa.
     */
    @ColumnInfo(name = "pending_since") val pendingSince: Long? = null,
)

/** Linha da lista de conversas. */
data class ChatSummary(
    val chat: String,
    @ColumnInfo(name = "is_group") val isGroup: Boolean,
    @ColumnInfo(name = "last_at") val lastAt: Long,
    @ColumnInfo(name = "last_text") val lastText: String?,
    @ColumnInfo(name = "last_sender") val lastSender: String?,
    val total: Int,
    @ColumnInfo(name = "deleted_count") val deletedCount: Int,
)
