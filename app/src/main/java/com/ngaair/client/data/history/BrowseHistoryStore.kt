package com.ngaair.client.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ngaair.client.data.JsonListDataStore
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

private val Context.browseHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_browse_history",
)

data class BrowseHistoryItem(
    val tid: String,
    val title: String,
    val forumName: String = "",
    val authorName: String = "",
    val visitedAt: Long = System.currentTimeMillis(),
)

/** 本地浏览历史（最多 80 条），不上传。 */
class BrowseHistoryStore(context: Context) {
    private val list = JsonListDataStore(
        dataStore = context.applicationContext.browseHistoryDataStore,
        key = KEY_JSON,
        max = MAX,
        encode = ::encode,
        decode = ::decode,
    )

    val items: Flow<List<BrowseHistoryItem>> = list.flow

    suspend fun record(
        tid: String,
        title: String,
        forumName: String = "",
        authorName: String = "",
    ) {
        if (tid.isBlank()) return
        list.upsertFront(
            BrowseHistoryItem(
                tid = tid,
                title = title.ifBlank { "帖子 #$tid" },
                forumName = forumName,
                authorName = authorName,
                visitedAt = System.currentTimeMillis(),
            ),
        ) { a, b -> a.tid == b.tid }
    }

    suspend fun clear() {
        list.clear()
    }

    suspend fun remove(tid: String) {
        list.removeIf { it.tid == tid }
    }

    companion object {
        private const val MAX = 80
        private val KEY_JSON = stringPreferencesKey("history_json")

        private fun encode(items: List<BrowseHistoryItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("tid", item.tid)
                        .put("title", item.title)
                        .put("forumName", item.forumName)
                        .put("authorName", item.authorName)
                        .put("visitedAt", item.visitedAt),
                )
            }
            return arr.toString()
        }

        private fun decode(raw: String): List<BrowseHistoryItem> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val tid = obj.optString("tid").trim()
                        if (tid.isEmpty()) continue
                        add(
                            BrowseHistoryItem(
                                tid = tid,
                                title = obj.optString("title"),
                                forumName = obj.optString("forumName"),
                                authorName = obj.optString("authorName"),
                                visitedAt = obj.optLong("visitedAt", 0L),
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
