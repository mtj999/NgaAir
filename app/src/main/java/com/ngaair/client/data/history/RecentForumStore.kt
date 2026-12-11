package com.ngaair.client.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ngaair.client.data.JsonListDataStore
import com.ngaair.client.data.forum.Forum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val Context.recentForumDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_recent_forums",
)

/** 本机最近访问版块（最多 20）；隐藏开关只影响展示。 */
class RecentForumStore(context: Context) {
    private val list = JsonListDataStore(
        dataStore = context.applicationContext.recentForumDataStore,
        key = KEY_JSON,
        max = MAX,
        encode = ::encode,
        decode = ::decode,
    )
    private val scope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    /** 首值空列表；启动时 [hydrateFromDisk] 在进首页前灌好。 */
    private val _items = MutableStateFlow<List<Forum>>(emptyList())
    val items: StateFlow<List<Forum>> = _items.asStateFlow()

    init {
        scope.launch {
            list.flow.collectLatest { next ->
                if (_items.value != next) {
                    _items.value = next
                }
            }
        }
    }

    /** Application IO 灌盘：对齐 StateFlow 后再亮社区页。 */
    suspend fun hydrateFromDisk() {
        _items.value = list.snapshot()
    }

    suspend fun record(forum: Forum) {
        if (forum.key.isBlank()) return
        list.upsertFront(forum) { a, b -> a.key == b.key }
    }

    suspend fun remove(key: String) {
        if (key.isBlank()) return
        list.removeIf { it.key == key }
    }

    suspend fun clear() {
        list.clear()
    }

    companion object {
        private val KEY_JSON = stringPreferencesKey("recent_forums_json")
        private const val MAX = 20

        private fun encode(items: List<Forum>): String {
            val arr = JSONArray()
            items.forEach { f ->
                arr.put(
                    JSONObject()
                        .put("fid", f.fid.orEmpty())
                        .put("stid", f.stid.orEmpty())
                        .put("name", f.name)
                        .put("info", f.info)
                        .put("iconUrl", f.iconUrl.orEmpty()),
                )
            }
            return arr.toString()
        }

        private fun decode(raw: String): List<Forum> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val fid = o.optString("fid").trim().takeIf { it.isNotEmpty() }
                        val stid = o.optString("stid").trim().takeIf { it.isNotEmpty() && it != "0" }
                        val name = o.optString("name").trim()
                        if (name.isEmpty() && fid == null && stid == null) continue
                        add(
                            Forum(
                                fid = fid,
                                stid = stid,
                                name = name.ifBlank { "版块" },
                                info = o.optString("info").orEmpty(),
                                iconUrl = o.optString("iconUrl").trim().takeIf { it.isNotEmpty() },
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
