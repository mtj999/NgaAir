package com.ngaair.client.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

/**
 * Preferences DataStore 上「JSON 数组列表」共用读写：
 * 置顶插入 / 按条件删除 / 清空 / Flow 观察。
 * 各业务 Store 只负责编解码与对外 API。
 */
class JsonListDataStore<T>(
    private val dataStore: DataStore<Preferences>,
    private val key: Preferences.Key<String>,
    private val max: Int,
    private val encode: (List<T>) -> String,
    private val decode: (String) -> List<T>,
) {
    val flow: Flow<List<T>> = dataStore.data.map { prefs ->
        decode(prefs[key].orEmpty())
    }

    suspend fun snapshot(): List<T> =
        decode(dataStore.data.first()[key].orEmpty())

    suspend fun upsertFront(item: T, same: (existing: T, incoming: T) -> Boolean) {
        dataStore.edit { prefs ->
            val next = decode(prefs[key].orEmpty()).toMutableList()
            next.removeAll { same(it, item) }
            next.add(0, item)
            prefs[key] = encode(next.take(max))
        }
    }

    suspend fun removeIf(predicate: (T) -> Boolean) {
        dataStore.edit { prefs ->
            val next = decode(prefs[key].orEmpty()).filterNot(predicate)
            prefs[key] = encode(next)
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(key) }
    }

    companion object {
        fun encodeStrings(list: List<String>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            return arr.toString()
        }

        fun decodeStrings(raw: String): List<String> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotEmpty()) add(s)
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
