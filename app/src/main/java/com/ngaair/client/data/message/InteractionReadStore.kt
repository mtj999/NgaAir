package com.ngaair.client.data.message

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.interactionReadDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_interaction_read",
)

/**
 * 互动提醒逐条已读（本地）。
 * 站点 get_all 会清服务端未读计数但不带逐条已读；本地对齐「点开一条消一条」。
 * [unreadHint]：进过消息页后服务端 if 常为 0，冷启动红点靠此提示。
 */
class InteractionReadStore(context: Context) {
    private val dataStore = context.applicationContext.interactionReadDataStore

    suspend fun applyUnread(
        uid: String,
        items: List<InteractionItem>,
        serverReplyUnread: Int,
    ): List<InteractionItem> {
        val id = uid.trim()
        if (id.isBlank() || items.isEmpty()) {
            setUnreadHint(id, false)
            return items.map { it.copy(unread = false) }
        }
        val readKey = readKey(id)
        val bootKey = bootKey(id)
        val prefs = dataStore.data.first()
        val booted = prefs[bootKey]?.contains("1") == true
        var readIds = prefs[readKey].orEmpty().toMutableSet()

        if (!booted) {
            // 首次：避免历史全粗；仅保留服务端计数对应的最新 N 条未读
            val n = serverReplyUnread.coerceAtLeast(0).coerceAtMost(items.size)
            val keepUnread = if (n <= 0) emptySet() else items.take(n).map { it.id }.toSet()
            readIds = items.map { it.id }.filterNot { it in keepUnread }.toMutableSet()
            dataStore.edit { edit ->
                edit[readKey] = readIds
                edit[bootKey] = setOf("1")
            }
        }

        val marked = items.map { item ->
            item.copy(unread = item.id !in readIds)
        }
        setUnreadHint(id, marked.any { it.unread })
        return marked
    }

    suspend fun markRead(uid: String, ids: Collection<String>) {
        val id = uid.trim()
        if (id.isBlank() || ids.isEmpty()) return
        dataStore.edit { prefs ->
            prefs[readKey(id)] = prefs[readKey(id)].orEmpty() + ids.filter { it.isNotBlank() }
            prefs[bootKey(id)] = setOf("1")
        }
    }

    /**
     * 点开一条后：若当前列表已无未读则清红点提示。
     * @param remainingUnread 调用方已知的剩余未读条数（不含刚点开的）。
     */
    suspend fun markReadAndRefreshHint(uid: String, ids: Collection<String>, remainingUnread: Int) {
        markRead(uid, ids)
        setUnreadHint(uid, remainingUnread > 0)
    }

    suspend fun markAllRead(uid: String, items: List<InteractionItem>) {
        markRead(uid, items.map { it.id })
        setUnreadHint(uid, false)
    }

    /** 冷启动红点：本地仍有未点开的互动。 */
    suspend fun unreadHint(uid: String): Boolean {
        val id = uid.trim()
        if (id.isBlank()) return false
        return dataStore.data.first()[hintKey(id)] == true
    }

    /** 是否已写过红点提示（用于升级后一次性种子）。 */
    suspend fun hasHintKey(uid: String): Boolean {
        val id = uid.trim()
        if (id.isBlank()) return false
        return dataStore.data.first().contains(hintKey(id))
    }

    suspend fun setUnreadHint(uid: String, hasUnread: Boolean) {
        val id = uid.trim()
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            prefs[hintKey(id)] = hasUnread
        }
    }

    suspend fun clearUid(uid: String) {
        val id = uid.trim()
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            prefs.remove(readKey(id))
            prefs.remove(bootKey(id))
            prefs.remove(hintKey(id))
        }
    }

    private fun readKey(uid: String) = stringSetPreferencesKey("read_$uid")
    private fun bootKey(uid: String) = stringSetPreferencesKey("boot_$uid")
    private fun hintKey(uid: String) = booleanPreferencesKey("hint_$uid")
}
