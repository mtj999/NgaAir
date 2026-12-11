package com.ngaair.client.data

import android.content.Context
import android.webkit.CookieManager
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.user.UserProfileApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

/**
 * 登录会话门面：读状态、写入 WebView 拿到的 Cookie、多账号切换、退出清理。
 * 展示昵称不从护照 Cookie 解码，登录后用 ucp 拉 username。
 */
class SessionRepository(context: Context) {
    private val store = SessionStore(context.applicationContext)
    private val profileApi = UserProfileApi()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 首值用空快照；[syncFromDisk] 在 Application IO 协程里读盘并对齐 StateFlow。
     * 主线程不再 runBlocking。
     */
    val session: StateFlow<SessionSnapshot> = store.session.stateIn(
        scope,
        SharingStarted.Eagerly,
        SessionSnapshot(),
    )
    val accounts: StateFlow<List<SessionSnapshot>> = store.accounts.stateIn(
        scope,
        SharingStarted.Eagerly,
        emptyList(),
    )

    /** 读盘并等到 StateFlow 已是盘上值（启动灌盘用）。 */
    suspend fun syncFromDisk(): SessionDiskSnapshot {
        val disk = store.snapshot()
        session.first {
            it.uid == disk.session.uid && it.cookieHeader == disk.session.cookieHeader
        }
        accounts.first { list ->
            list.map { it.uid } == disk.accounts.map { it.uid }
        }
        return disk
    }

    suspend fun restoreToHttp() {
        // 直接读盘，不依赖 StateFlow 是否已对齐
        val snap = store.snapshot().session
        if (snap.isLoggedIn) {
            NgaHttp.cookieJar.replaceFromHeader(snap.cookieHeader)
            // 旧版曾把 Cookie 编码名原样存进昵称；冷启动用 ucp 换成正式名
            if (snap.userName.isBlank() || snap.userName.contains('%')) {
                profileApi.fetchUserName(snap.uid)?.let { name ->
                    store.save(snap.copy(userName = name))
                }
            }
        } else {
            NgaHttp.cookieJar.clear()
        }
    }

    suspend fun saveFromWebCookies(cookieHeader: String): Boolean {
        val map = parseCookieHeader(cookieHeader)
        val uid = map["ngaPassportUid"].orEmpty()
        val cid = map["ngaPassportCid"].orEmpty()
        return saveFromUidToken(uid, cid)
    }

    /**
     * 官方登录页 `loginSuccess` 回传的 uid/token 落成本地会话。
     * [userNameHint] 有则先用，空再走 ucp 拉昵称。
     */
    suspend fun saveFromUidToken(
        uid: String,
        token: String,
        userNameHint: String = "",
    ): Boolean {
        if (uid.isBlank() || token.isBlank()) return false

        // 会话只保留 uid/cid；昵称不从 UrlencodedUname 解
        val kept = "ngaPassportUid=$uid; ngaPassportCid=$token"
        NgaHttp.cookieJar.replaceFromHeader(kept)
        injectWebViewCookies(kept)

        val userName = userNameHint.trim().ifBlank {
            profileApi.fetchUserName(uid).orEmpty()
        }

        store.save(
            SessionSnapshot(
                cookieHeader = kept,
                uid = uid,
                userName = userName,
            ),
        )
        runCatching {
            val app = com.ngaair.client.NgaAirApp.instance
            app.refreshBlocklist()
            app.scheduleAutoCheckIn()
        }
        return true
    }

    /** 切换到已保存账号。 */
    suspend fun switchAccount(uid: String): Boolean {
        val target = accounts.value.firstOrNull { it.uid == uid && it.isLoggedIn }
            ?: return false
        applySession(target)
        runCatching {
            val app = com.ngaair.client.NgaAirApp.instance
            app.refreshBlocklist()
            app.scheduleAutoCheckIn()
            // 切号只灌该账号本地收藏；要最新下拉刷新（更轻量）
            app.forumRepository.clearFavorites()
            app.forumRepository.ensureFavorites(target.uid, forceNetwork = false)
        }
        return true
    }

    /**
     * 退出当前账号：从列表移除；若还有其它账号则切过去，否则清空。
     */
    suspend fun logout() {
        val current = session.value
        val rest = accounts.value.filterNot { it.uid == current.uid }
        clearWebViewCookies()
        if (rest.isNotEmpty()) {
            val next = rest.first()
            store.replaceAccountsAndCurrent(rest, next)
            NgaHttp.cookieJar.replaceFromHeader(next.cookieHeader)
            injectWebViewCookies(next.cookieHeader)
            runCatching {
                val app = com.ngaair.client.NgaAirApp.instance
                app.refreshBlocklist()
                app.forumRepository.clearFavorites()
                app.forumRepository.ensureFavorites(next.uid, forceNetwork = false)
            }
        } else {
            store.clear()
            NgaHttp.cookieJar.clear()
            runCatching {
                com.ngaair.client.NgaAirApp.instance.blocklistStore.clear()
                com.ngaair.client.NgaAirApp.instance.forumRepository.clearFavorites()
            }
        }
    }

    private suspend fun applySession(snap: SessionSnapshot) {
        clearWebViewCookies()
        NgaHttp.cookieJar.replaceFromHeader(snap.cookieHeader)
        injectWebViewCookies(snap.cookieHeader)
        store.save(snap)
    }

    /** 再点「我的」时刷新展示昵称。 */
    suspend fun refreshProfileName() {
        val snap = session.value
        if (!snap.isLoggedIn) return
        profileApi.fetchUserName(snap.uid)?.let { name ->
            if (name.isNotBlank() && name != snap.userName) {
                store.save(snap.copy(userName = name))
            }
        }
    }

    companion object {
        fun parseCookieHeader(header: String): Map<String, String> {
            if (header.isBlank()) return emptyMap()
            return header.split(';')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) return@mapNotNull null
                    val name = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (name.isEmpty()) null else name to value
                }
                .toMap()
        }

        fun clearWebViewCookies() {
            val manager = CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        }

        fun injectWebViewCookies(cookieHeader: String, url: String = NgaUrls.COOKIE_URL) {
            val manager = CookieManager.getInstance()
            manager.setAcceptCookie(true)
            parseCookieHeader(cookieHeader).forEach { (name, value) ->
                manager.setCookie(url, "$name=$value")
            }
            manager.flush()
        }

        fun readWebCookieHeader(url: String = NgaUrls.COOKIE_URL): String {
            val manager = CookieManager.getInstance()
            return manager.getCookie(url).orEmpty()
        }

        fun looksLoggedIn(cookieHeader: String): Boolean {
            val map = parseCookieHeader(cookieHeader)
            return map["ngaPassportUid"].orEmpty().isNotBlank() &&
                map["ngaPassportCid"].orEmpty().isNotBlank()
        }
    }
}
