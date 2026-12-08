package com.ngaair.client.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_search_history",
)

/** 版内帖子搜索关键词历史（本地，最多 20 条），不上传；不含版块搜索。 */
class SearchHistoryStore(context: Context) {
    private val dataStore = context.applicationContext.searchHistoryDataStore

    val keywords: Flow<List<String>> = dataStore.data.map { prefs ->
        decode(prefs[KEY_JSON].orEmpty())
    }

    suspend fun record(keyword: String) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        dataStore.edit { prefs ->
            val next = decode(prefs[KEY_JSON].orEmpty()).toMutableList()
            next.removeAll { it.equals(q, ignoreCase = true) }
            next.add(0, q)
            prefs[KEY_JSON] = encode(next.take(MAX))
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY_JSON) }
    }

    suspend fun remove(keyword: String) {
        dataStore.edit { prefs ->
            val next = decode(prefs[KEY_JSON].orEmpty())
                .filterNot { it.equals(keyword, ignoreCase = true) }
            prefs[KEY_JSON] = encode(next)
        }
    }

    private fun encode(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decode(raw: String): List<String> {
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

    companion object {
        private const val MAX = 20
        private val KEY_JSON = stringPreferencesKey("keywords_json")
    }
}
