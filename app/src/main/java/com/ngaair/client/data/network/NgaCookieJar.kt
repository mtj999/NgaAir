package com.ngaair.client.data.network

import com.ngaair.client.data.NgaUrls
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * 内存 CookieJar：启动时从本地会话灌入，登录/退出时同步更新。
 * 只服务 NGA 相关请求，不持久化自身（持久化在 SessionStore）。
 */
class NgaCookieJar : CookieJar {
    private val byHost = ConcurrentHashMap<String, MutableMap<String, Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val bucket = byHost.getOrPut(url.host) { ConcurrentHashMap() }
        for (cookie in cookies) {
            if (shouldSkipGuestOverwrite(bucket, cookie)) continue
            bucket[cookie.name] = cookie
        }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val bucket = byHost[url.host] ?: return emptyList()
        val alive = bucket.values.filter { it.expiresAt >= now || it.persistent.not() }
        return alive.filter { it.matches(url) }
    }

    /** 用 Cookie 头字符串覆盖写入（登录成功后调用）。 */
    @Synchronized
    fun replaceFromHeader(cookieHeader: String, baseUrl: String = NgaUrls.COOKIE_URL) {
        clear()
        if (cookieHeader.isBlank()) return
        val url = baseUrl.toHttpUrl()
        val bucket = byHost.getOrPut(url.host) { ConcurrentHashMap() }
        for (part in cookieHeader.split(';')) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            val cookie = Cookie.parse(url, trimmed) ?: continue
            bucket[cookie.name] = cookie
        }
    }

    @Synchronized
    fun clear() {
        byHost.clear()
    }

    /** 读当前内存里某个 Cookie 值（未登录或已清则为 null）。 */
    @Synchronized
    fun getValue(name: String, host: String = NgaUrls.HOST): String? {
        val value = byHost[host]?.get(name)?.value ?: return null
        return value.takeIf { it.isNotBlank() }
    }

    /**
     * 服务端有时会下发 ngaPassportUid=guest…；
     * 若本地已有真实登录 uid/cid，不要被访客 Cookie 覆盖。
     */
    private fun shouldSkipGuestOverwrite(
        bucket: MutableMap<String, Cookie>,
        incoming: Cookie,
    ): Boolean {
        val name = incoming.name
        if (name != "ngaPassportUid" && name != "ngaPassportCid") return false
        val existing = bucket[name] ?: return false
        val existingValue = existing.value
        val incomingValue = incoming.value
        if (existingValue.isBlank()) return false
        val existingIsGuest = existingValue.startsWith("guest", ignoreCase = true)
        val incomingIsGuest = incomingValue.startsWith("guest", ignoreCase = true) ||
            incomingValue.isBlank()
        return !existingIsGuest && incomingIsGuest
    }
}
