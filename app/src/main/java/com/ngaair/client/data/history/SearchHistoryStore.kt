package com.ngaair.client.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ngaair.client.data.JsonListDataStore
import kotlinx.coroutines.flow.Flow

private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_search_history",
)

/** 版内帖子搜索关键词历史（本地，最多 20 条），不上传；不含版块搜索。 */
class SearchHistoryStore(context: Context) {
    private val list = JsonListDataStore(
        dataStore = context.applicationContext.searchHistoryDataStore,
        key = KEY_JSON,
        max = MAX,
        encode = { JsonListDataStore.encodeStrings(it) },
        decode = { JsonListDataStore.decodeStrings(it) },
    )

    val keywords: Flow<List<String>> = list.flow

    suspend fun record(keyword: String) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        list.upsertFront(q) { a, b -> a.equals(b, ignoreCase = true) }
    }

    suspend fun clear() {
        list.clear()
    }

    suspend fun remove(keyword: String) {
        list.removeIf { it.equals(keyword, ignoreCase = true) }
    }

    companion object {
        private const val MAX = 20
        private val KEY_JSON = stringPreferencesKey("keywords_json")
    }
}
