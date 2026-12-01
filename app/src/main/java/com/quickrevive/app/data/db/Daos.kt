package com.quickrevive.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    /** Retorna -1 quando a chave já existe (mensagem repetida da mesma notificação). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(message: MessageEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE deletion_key = :key)")
    suspend fun deletionKeyExists(key: String): Boolean

    @Query(
        """
        SELECT * FROM messages
        WHERE chat = :chat AND sender = :sender AND deleted = 0 AND posted_at >= :from
        ORDER BY posted_at DESC
        LIMIT 200
        """
    )
    suspend fun candidates(chat: String, sender: String, from: Long): List<MessageEntity>

    @Query("UPDATE messages SET deleted = 1, deleted_at = :at, deletion_key = :deletionKey, pending_since = NULL WHERE id = :id")
    suspend fun markDeleted(id: Long, at: Long, deletionKey: String)

    // ---- Pendentes: notificação sumiu, falta a tela do WhatsApp confirmar ----

    @Query("UPDATE messages SET pending_since = :at WHERE msg_key IN (:keys) AND deleted = 0 AND pending_since IS NULL")
    suspend fun markPending(keys: List<String>, at: Long): Int

    @Query("SELECT * FROM messages WHERE chat = :chat AND pending_since IS NOT NULL AND deleted = 0")
    suspend fun pendingOf(chat: String): List<MessageEntity>

    @Query("SELECT DISTINCT chat FROM messages WHERE pending_since IS NOT NULL AND deleted = 0")
    fun pendingChats(): Flow<List<String>>

    @Query("UPDATE messages SET pending_since = NULL WHERE id IN (:ids)")
    suspend fun clearPending(ids: List<Long>)

    @Query("UPDATE messages SET pending_since = NULL WHERE pending_since IS NOT NULL AND pending_since < :cutoff")
    suspend fun expirePending(cutoff: Long): Int

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun byId(id: Long): MessageEntity?

    @Query(
        """
        SELECT m.chat AS chat,
               MAX(m.is_group) AS is_group,
               MAX(m.posted_at) AS last_at,
               (SELECT l.text FROM messages l WHERE l.chat = m.chat ORDER BY l.posted_at DESC, l.id DESC LIMIT 1) AS last_text,
               (SELECT l.sender FROM messages l WHERE l.chat = m.chat ORDER BY l.posted_at DESC, l.id DESC LIMIT 1) AS last_sender,
               COUNT(*) AS total,
               SUM(m.deleted) AS deleted_count
        FROM messages m
        WHERE (:query = '' OR m.chat LIKE '%' || :query || '%' OR m.text LIKE '%' || :query || '%')
        GROUP BY m.chat
        ORDER BY last_at DESC
        """
    )
    fun chats(query: String): Flow<List<ChatSummary>>

    @Query("SELECT * FROM messages WHERE chat = :chat ORDER BY posted_at DESC, id DESC")
    fun messagesOf(chat: String): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM messages
        WHERE deleted = 1 AND (:query = '' OR chat LIKE '%' || :query || '%' OR sender LIKE '%' || :query || '%' OR text LIKE '%' || :query || '%')
        ORDER BY deleted_at DESC, id DESC
        """
    )
    fun deleted(query: String): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages")
    fun count(): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE deleted = 1")
    fun deletedCount(): Flow<Int>

    @Query("DELETE FROM messages WHERE deleted = 0 AND captured_at < :cutoff")
    suspend fun deleteCommonOlderThan(cutoff: Long): Int

    // ---- Reparo de nomes (mensagens guardadas antes da normalização) ----

    @Query("SELECT DISTINCT chat FROM messages")
    suspend fun distinctChats(): List<String>

    @Query("SELECT DISTINCT sender FROM messages")
    suspend fun distinctSenders(): List<String>

    @Query("UPDATE messages SET chat = :to WHERE chat = :from")
    suspend fun renameChat(from: String, to: String)

    @Query("UPDATE messages SET sender = :to WHERE sender = :from")
    suspend fun renameSender(from: String, to: String)

    @Query("SELECT * FROM messages WHERE sender = :sender")
    suspend fun bySender(sender: String): List<MessageEntity>

    @Query("UPDATE messages SET sender = :sender, text = :text, kind = :kind WHERE id = :id")
    suspend fun updateSenderAndText(id: Long, sender: String, text: String, kind: String)

    /**
     * Remove cópias da mesma mensagem (mesma conversa, remetente, horário e texto) que ficaram
     * em duplicidade depois de juntar nomes. Mantém a apagada, se houver, senão a mais antiga.
     */
    @Query(
        """
        DELETE FROM messages
        WHERE deleted = 0 AND EXISTS (
            SELECT 1 FROM messages o
            WHERE o.chat = messages.chat AND o.sender = messages.sender
              AND o.posted_at = messages.posted_at AND IFNULL(o.text, '') = IFNULL(messages.text, '')
              AND o.id <> messages.id AND (o.deleted = 1 OR o.id < messages.id)
        )
        """
    )
    suspend fun deleteDuplicates(): Int

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM messages WHERE chat = :chat")
    suspend fun deleteChat(chat: String)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}
