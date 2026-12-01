package com.quickrevive.app.data.repo

import com.quickrevive.app.capture.NotificationTextParser
import com.quickrevive.app.capture.ParsedMessage
import com.quickrevive.app.data.db.AppDatabase
import com.quickrevive.app.data.db.ChatSummary
import com.quickrevive.app.data.db.MessageEntity
import com.quickrevive.app.domain.Candidate
import com.quickrevive.app.domain.DeletionDetector
import com.quickrevive.app.domain.MessageKey
import com.quickrevive.app.domain.MediaPlaceholder
import com.quickrevive.app.domain.MessageKind
import com.quickrevive.app.domain.Names
import com.quickrevive.app.domain.PendingCandidate
import com.quickrevive.app.domain.ReplyNotice
import com.quickrevive.app.domain.RetentionPolicy
import com.quickrevive.app.domain.ScreenBubble
import com.quickrevive.app.domain.ScreenDeletionMatcher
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

    /** Conversas com mensagens esperando a tela do WhatsApp confirmar se foram apagadas. */
    val pendingChats: Flow<List<String>> = dao.pendingChats()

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

    /**
     * A notificação dessas mensagens sumiu sem aviso: pode ter sido exclusão ou leitura. Ficam
     * pendentes até o serviço de acessibilidade ver a conversa. Só marca as que já estão guardadas.
     */
    suspend fun markPending(messages: List<ParsedMessage>, now: Long = System.currentTimeMillis()): Int = lock.withLock {
        val keys = messages.map { MessageKey.of(it.chat, it.sender, it.timestamp, it.text) }
        if (keys.isEmpty()) 0 else dao.markPending(keys, now)
    }

    /**
     * Confere as pendentes de [chat] com os balões que estão na tela do WhatsApp. Marca como apagadas
     * as confirmadas e tira da espera as que continuam lá. Retorna as que foram marcadas agora.
     */
    suspend fun applyScreen(chat: String, bubbles: List<ScreenBubble>, now: Long = System.currentTimeMillis()): List<MessageEntity> = lock.withLock {
        val pending = dao.pendingOf(chat)
        if (pending.isEmpty()) return@withLock emptyList()
        val verdict = ScreenDeletionMatcher.match(pending.map { PendingCandidate(it.id, it.postedAt, it.text) }, bubbles)
        if (verdict.stillThere.isNotEmpty()) dao.clearPending(verdict.stillThere)
        val byId = pending.associateBy { it.id }
        verdict.confirmDeleted.mapNotNull { id ->
            val m = byId[id] ?: return@mapNotNull null
            val deletionKey = MessageKey.ofDeletion(m.chat, m.sender, m.postedAt)
            if (dao.deletionKeyExists(deletionKey)) {
                dao.clearPending(listOf(id))
                return@mapNotNull null
            }
            dao.markDeleted(id, now, deletionKey)
            dao.byId(id)
        }
    }

    /** Pendentes que ninguém confirmou depois da janela em que o WhatsApp deixa apagar para todos. */
    suspend fun expirePending(now: Long = System.currentTimeMillis()): Int =
        dao.expirePending(now - DeletionDetector.FALLBACK_WINDOW_MS)

    /**
     * Arruma mensagens guardadas com nomes "sujos" (caracteres invisíveis, contador no título) ou com
     * "↳ Você recebeu uma resposta" no lugar do remetente, e junta as conversas que ficaram separadas.
     * Não faz nada quando já está tudo certo, então pode rodar a cada abertura.
     */
    suspend fun repairNames() = lock.withLock {
        for (chat in dao.distinctChats()) {
            val clean = NotificationTextParser.cleanTitle(chat) ?: continue
            if (clean != chat) dao.renameChat(chat, clean)
        }
        for (sender in dao.distinctSenders()) {
            if (ReplyNotice.isReplyLabel(sender)) {
                for (m in dao.bySender(sender)) {
                    val text = m.text ?: continue
                    var (s, t) = ReplyNotice.fix(sender, text)
                    if (s == ReplyNotice.UNKNOWN && !m.isGroup) s = m.chat
                    dao.updateSenderAndText(m.id, s, t, MediaPlaceholder.kindOf(t).name)
                }
            } else {
                val clean = Names.clean(sender) ?: continue
                if (clean != sender) dao.renameSender(sender, clean)
            }
        }
        dao.deleteDuplicates()
    }

    suspend fun applyRetention(days: Int, now: Long = System.currentTimeMillis()): Int {
        val cutoff = RetentionPolicy.cutoff(now, days) ?: return 0
        return dao.deleteCommonOlderThan(cutoff)
    }

    suspend fun deleteMessage(id: Long) = dao.deleteById(id)
    suspend fun deleteChat(chat: String) = dao.deleteChat(chat)
    suspend fun deleteAll() = dao.deleteAll()
}
