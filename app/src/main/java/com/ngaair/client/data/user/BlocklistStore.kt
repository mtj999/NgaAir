package com.ngaair.client.data.user

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.blocklistDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_blocklist",
)

/** 本地缓存屏蔽 uid，便于帖内快速过滤；以服务端 get/set_block_word 为准同步。 */
class BlocklistStore(context: Context) {
    private val dataStore = context.applicationContext.blocklistDataStore

    val blockedUids: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_UIDS].orEmpty()
    }

    suspend fun replaceAll(uids: Set<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_UIDS] = uids.filter { it.isNotBlank() }.toSet()
        }
    }

    suspend fun add(uid: String) {
        if (uid.isBlank()) return
        dataStore.edit { prefs ->
            prefs[KEY_UIDS] = prefs[KEY_UIDS].orEmpty() + uid
        }
    }

    suspend fun remove(uid: String) {
        if (uid.isBlank()) return
        dataStore.edit { prefs ->
            prefs[KEY_UIDS] = prefs[KEY_UIDS].orEmpty() - uid
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(KEY_UIDS) }
    }

    companion object {
        private val KEY_UIDS = stringSetPreferencesKey("blocked_uids")
    }
}
