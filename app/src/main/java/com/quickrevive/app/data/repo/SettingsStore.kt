package com.quickrevive.app.data.repo

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.quickrevive.app.domain.RetentionPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Preferências do app. As mensagens ficam no Room, não aqui. */
class SettingsStore(private val context: Context) {
    private object Keys {
        val lastUpdateCheck = longPreferencesKey("last_update_check")
        val deletedAlerts = booleanPreferencesKey("deleted_alerts")
        val retentionDays = intPreferencesKey("retention_days")
        val ignoredChats = stringSetPreferencesKey("ignored_chats")
    }

    val lastUpdateCheck: Flow<Long> = context.dataStore.data.map { it[Keys.lastUpdateCheck] ?: 0L }
    val deletedAlerts: Flow<Boolean> = context.dataStore.data.map { it[Keys.deletedAlerts] ?: true }
    val retentionDays: Flow<Int> = context.dataStore.data.map { it[Keys.retentionDays] ?: RetentionPolicy.DEFAULT_DAYS }
    val ignoredChats: Flow<Set<String>> = context.dataStore.data.map { it[Keys.ignoredChats] ?: emptySet() }

    suspend fun setLastUpdateCheck(value: Long) = context.dataStore.edit { it[Keys.lastUpdateCheck] = value }
    suspend fun setDeletedAlerts(value: Boolean) = context.dataStore.edit { it[Keys.deletedAlerts] = value }
    suspend fun setRetentionDays(value: Int) = context.dataStore.edit { it[Keys.retentionDays] = value }

    suspend fun setChatIgnored(chat: String, ignored: Boolean) = context.dataStore.edit {
        val current = it[Keys.ignoredChats] ?: emptySet()
        it[Keys.ignoredChats] = if (ignored) current + chat else current - chat
    }
}
