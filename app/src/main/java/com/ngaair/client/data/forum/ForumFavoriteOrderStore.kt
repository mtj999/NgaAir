package com.ngaair.client.data.forum

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import org.json.JSONArray

private val Context.forumFavoriteOrderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_forum_favorite_order",
)

/**
 * 版块收藏的本机顺序（按账号 uid）。
 * 与 NGA 同步的是收藏集合；顺序只存本机。
 */
class ForumFavoriteOrderStore(context: Context) {
    private val dataStore = context.applicationContext.forumFavoriteOrderDataStore

    /**
     * 拉网后校正顺序：优先 [preferredLocal]（当前内存/缓存序），否则读盘；
     * 已有项保留相对序，新项追加，已删去掉。
     */
    suspend fun reconcile(
        uid: String,
        serverKeys: List<String>,
        preferredLocal: List<String> = emptyList(),
    ): List<String> {
        val id = uid.trim()
        if (id.isBlank()) return serverKeys
        var result = serverKeys
        dataStore.edit { prefs ->
            val key = keyFor(id)
            val local = preferredLocal.takeIf { it.isNotEmpty() }
                ?: decode(prefs[key].orEmpty())
            val serverSet = serverKeys.toSet()
            val kept = local.filter { it in serverSet }
            val keptSet = kept.toSet()
            val added = serverKeys.filter { it !in keptSet }
            result = kept + added
            prefs[key] = encode(result)
        }
        return result
    }

    /** 与收藏缓存列表对齐时整表写入。 */
    suspend fun replace(uid: String, keys: List<String>) {
        val id = uid.trim()
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            prefs[keyFor(id)] = encode(keys.filter { it.isNotBlank() })
        }
    }

    fun sort(orderKeys: List<String>, forums: List<Forum>): List<Forum> {
        if (forums.isEmpty()) return forums
        if (orderKeys.isEmpty()) return forums
        val byKey = forums.associateBy { it.key }
        val ordered = orderKeys.mapNotNull { byKey[it] }
        if (ordered.size == forums.size) return ordered
        val seen = orderKeys.toSet()
        return ordered + forums.filter { it.key !in seen }
    }

    private fun keyFor(uid: String) = stringPreferencesKey("order_$uid")

    private fun encode(keys: List<String>): String {
        val arr = JSONArray()
        keys.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decode(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val k = arr.optString(i).trim()
                    if (k.isNotEmpty()) add(k)
                }
            }
        }.getOrDefault(emptyList())
    }
}
