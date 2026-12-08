package com.ngaair.client.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ngaair.client.data.forum.Forum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

private val Context.recentForumDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_recent_forums",
)

/** 本机最近访问版块（最多 20）；隐藏开关只影响展示。 */
class RecentForumStore(context: Context) {
    private val dataStore = context.applicationContext.recentForumDataStore
    private val scope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    /** 构造时同步读盘，避免社区首帧 recent 空→有。 */
    private val _items = MutableStateFlow(
        runBlocking(Dispatchers.IO) {
            decode(dataStore.data.first()[KEY_JSON].orEmpty())
        },
    )
    val items: StateFlow<List<Forum>> = _items.asStateFlow()

    init {
        scope.launch {
            dataStore.data.map { prefs ->
                decode(prefs[KEY_JSON].orEmpty())
            }.collectLatest { list ->
                if (_items.value != list) {
                    _items.value = list
                }
            }
        }
    }

    suspend fun record(forum: Forum) {
        if (forum.key.isBlank()) return
        dataStore.edit { prefs ->
            val current = decode(prefs[KEY_JSON].orEmpty()).toMutableList()
            current.removeAll { it.key == forum.key }
            current.add(0, forum)
            prefs[KEY_JSON] = encode(current.take(MAX))
        }
    }

    suspend fun remove(key: String) {
        if (key.isBlank()) return
        dataStore.edit { prefs ->
            val next = decode(prefs[KEY_JSON].orEmpty()).filterNot { it.key == key }
            prefs[KEY_JSON] = encode(next)
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY_JSON) }
    }

    private fun encode(list: List<Forum>): String {
        val arr = JSONArray()
        list.forEach { f ->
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

    companion object {
        private val KEY_JSON = stringPreferencesKey("recent_forums_json")
        private const val MAX = 20
    }
}
