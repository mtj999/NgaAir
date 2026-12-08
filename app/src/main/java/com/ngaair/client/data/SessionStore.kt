package com.ngaair.client.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_session",
)

/** 一次读盘：当前会话 + 账号列表（首帧种子）。 */
data class SessionDiskSnapshot(
    val session: SessionSnapshot,
    val accounts: List<SessionSnapshot>,
)

/**
 * 本地会话：当前账号 Cookie + 多账号列表。
 * 不上传、不备份到自建后端。
 */
class SessionStore(context: Context) {
    private val dataStore = context.applicationContext.sessionDataStore

    suspend fun snapshot(): SessionDiskSnapshot {
        val prefs = dataStore.data.first()
        val session = sessionFromPrefs(prefs)
        val accounts = accountsFromPrefs(prefs)
        return SessionDiskSnapshot(session = session, accounts = accounts)
    }

    val session: Flow<SessionSnapshot> = dataStore.data.map { prefs ->
        sessionFromPrefs(prefs)
    }

    val accounts: Flow<List<SessionSnapshot>> = dataStore.data.map { prefs ->
        accountsFromPrefs(prefs)
    }

    suspend fun save(snapshot: SessionSnapshot) {
        dataStore.edit { prefs ->
            prefs[KEY_COOKIE] = snapshot.cookieHeader
            prefs[KEY_UID] = snapshot.uid
            prefs[KEY_USER_NAME] = snapshot.userName
            val list = parseAccounts(prefs[KEY_ACCOUNTS].orEmpty())
                .filterNot { it.uid == snapshot.uid }
                .toMutableList()
            if (snapshot.isLoggedIn) {
                list.add(snapshot)
            }
            prefs[KEY_ACCOUNTS] = encodeAccounts(list)
        }
    }

    suspend fun replaceAccountsAndCurrent(
        accounts: List<SessionSnapshot>,
        current: SessionSnapshot?,
    ) {
        dataStore.edit { prefs ->
            val cleaned = accounts.filter { it.isLoggedIn }.distinctBy { it.uid }
            prefs[KEY_ACCOUNTS] = encodeAccounts(cleaned)
            if (current != null && current.isLoggedIn) {
                prefs[KEY_COOKIE] = current.cookieHeader
                prefs[KEY_UID] = current.uid
                prefs[KEY_USER_NAME] = current.userName
            } else {
                prefs.remove(KEY_COOKIE)
                prefs.remove(KEY_UID)
                prefs.remove(KEY_USER_NAME)
            }
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_COOKIE = stringPreferencesKey("cookie_header")
        private val KEY_UID = stringPreferencesKey("uid")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_ACCOUNTS = stringPreferencesKey("accounts_json")

        private fun sessionFromPrefs(prefs: Preferences): SessionSnapshot =
            SessionSnapshot(
                cookieHeader = prefs[KEY_COOKIE].orEmpty(),
                uid = prefs[KEY_UID].orEmpty(),
                userName = prefs[KEY_USER_NAME].orEmpty(),
            )

        private fun accountsFromPrefs(prefs: Preferences): List<SessionSnapshot> {
            val listed = parseAccounts(prefs[KEY_ACCOUNTS].orEmpty())
            if (listed.isNotEmpty()) return listed
            val snap = sessionFromPrefs(prefs)
            return if (snap.isLoggedIn) listOf(snap) else emptyList()
        }

        private fun encodeAccounts(list: List<SessionSnapshot>): String {
            val arr = JSONArray()
            list.forEach { snap ->
                arr.put(
                    JSONObject().apply {
                        put("cookie", snap.cookieHeader)
                        put("uid", snap.uid)
                        put("userName", snap.userName)
                    },
                )
            }
            return arr.toString()
        }

        private fun parseAccounts(raw: String): List<SessionSnapshot> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val snap = SessionSnapshot(
                            cookieHeader = obj.optString("cookie"),
                            uid = obj.optString("uid"),
                            userName = obj.optString("userName"),
                        )
                        if (snap.isLoggedIn) add(snap)
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

data class SessionSnapshot(
    val cookieHeader: String = "",
    val uid: String = "",
    val userName: String = "",
) {
    val isLoggedIn: Boolean
        get() = uid.isNotBlank() &&
            cookieHeader.contains("ngaPassportUid=") &&
            cookieHeader.contains("ngaPassportCid=")
}
