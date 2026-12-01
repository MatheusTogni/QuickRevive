package com.quickrevive.app.data.repo

import com.quickrevive.app.capture.ParsedMessage
import com.quickrevive.app.data.db.AppDatabase
import com.quickrevive.app.data.db.ChatSummary
import com.quickrevive.app.data.db.MessageEntity
import com.quickrevive.app.domain.Candidate
import com.quickrevive.app.domain.DeletionDetector
import com.quickrevive.app.domain.MessageKey
import com.quickrevive.app.domain.MessageKind
import com.quickrevive.app.domain.RetentionPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Resultado de um aviso "mensagem apagada". */
sealed interface DeletionResult {
    /** A original foi encontrada e marcada. */
    data class Recovered(val message: MessageEntity) : DeletionResult
    /** Apagada antes de ser capturada: guardamos só o registro de que existiu. */
    data class Unknown(val message: MessageEntity) : DeletionResult
    /** Aviso repetido (o WhatsApp reenvia a notificação); nada a fazer. */
    data object AlreadyHandled : DeletionResult
}

class MessageRepository(db: AppDatabase) {
    private val dao = db.messages()

    /** As notificações chegam em rajadas; processar uma de cada vez evita marcar a mesma mensagem duas vezes. */
    private val lock = Mutex()

    fun chats(query: String): Flow<List<ChatSummary>> = dao.chats(query.trim())
    fun messagesOf(chat: String): Flow<List<MessageEntity>> = dao.messagesOf(chat)
    fun deleted(query: String): Flow<List<MessageEntity>> = dao.deleted(query.trim())
    val count: Flow<Int> = dao.count()
    val deletedCount: Flow<Int> = dao.deletedCount()

    /** Guarda a mensagem; retorna false se ela já estava guardada. */
    suspend fun save(m: ParsedMessage, now: Long = System.currentTimeMillis()): Boolean = lock.withLock {
        dao.insert(
            MessageEntity(
                key = MessageKey.of(m.chat, m.sender, m.timestamp, m.text),
                chat = m.chat,
                sender = m.sender,
                text = m.text,
                kind = m.kind.name,
                isGroup = m.isGroup,
                postedAt = m.timestamp,
                capturedAt = now,
            )
        ) != -1L
    }

    /** Trata o aviso "Esta mensagem foi apagada" que chegou no lugar de [m]. */
    suspend fun handleDeletion(m: ParsedMessage, now: Long = System.currentTimeMillis()): DeletionResult = lock.withLock {
        val deletionKey = MessageKey.ofDeletion(m.chat, m.sender, m.timestamp)
        if (dao.deletionKeyExists(deletionKey)) return@withLock DeletionResult.AlreadyHandled

        val candidates = dao.candidates(m.chat, m.sender, m.timestamp - DeletionDetector.FALLBACK_WINDOW_MS)
        val target = DeletionDetector.pickTarget(candidates.map { Candidate(it.id, it.postedAt) }, m.timestamp)
        if (target != null) {
            dao.markDeleted(target.id, now, deletionKey)
            val updated = dao.byId(target.id) ?: return@withLock DeletionResult.AlreadyHandled
            return@withLock DeletionResult.Recovered(updated)
        }

        val placeholder = MessageEntity(
            key = deletionKey,
            chat = m.chat,
            sender = m.sender,
            text = null,
            kind = MessageKind.UNKNOWN.name,
            isGroup = m.isGroup,
            postedAt = m.timestamp,
            capturedAt = now,
            deleted = true,
            deletedAt = now,
            deletionKey = deletionKey,
        )
        val id = dao.insert(placeholder)
        if (id == -1L) DeletionResult.AlreadyHandled else DeletionResult.Unknown(placeholder.copy(id = id))
    }

    suspend fun applyRetention(days: Int, now: Long = System.currentTimeMillis()): Int {
        val cutoff = RetentionPolicy.cutoff(now, days) ?: return 0
        return dao.deleteCommonOlderThan(cutoff)
    }

    suspend fun deleteMessage(id: Long) = dao.deleteById(id)
    suspend fun deleteChat(chat: String) = dao.deleteChat(chat)
    suspend fun deleteAll() = dao.deleteAll()
}
