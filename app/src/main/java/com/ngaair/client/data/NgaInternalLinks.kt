package com.ngaair.client.data

import com.ngaair.client.data.topic.InlineLink
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * 把 NGA 站内网页链接解析成应用内跳转（帖 / 楼 / 用户）。
 * 例如 `https://ngabbs.com/read.php?tid=46945380` → [InlineLink.Tid]。
 */
object NgaInternalLinks {

    private val KNOWN_HOSTS = setOf(
        "bbs.nga.cn",
        "nga.cn",
        "www.nga.cn",
        "ngabbs.com",
        "www.ngabbs.com",
        "bbs.ngacn.cc",
        "nga.178.com",
        "www.nga.178.com",
    )

    fun toInlineLink(raw: String): InlineLink? {
        val url = toHttpUrl(raw) ?: return null
        if (!isNgaHost(url.host)) return null

        val path = url.encodedPath.lowercase()
        val tid = url.queryParameter("tid")?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
        val pid = url.queryParameter("pid")?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
        val page = url.queryParameter("page")?.toIntOrNull()?.takeIf { it > 0 }
        val uid = url.queryParameter("uid")?.trim()?.takeIf { it.isNotEmpty() && it != "0" }

        val func = url.queryParameter("__lib")?.trim().orEmpty().ifBlank {
            url.queryParameter("func")?.trim().orEmpty()
        }.lowercase()

        return when {
            path.contains("read.php") || path.endsWith("/read") -> when {
                !pid.isNullOrBlank() -> InlineLink.Pid(tid = tid, pid = pid, page = page)
                !tid.isNullOrBlank() -> InlineLink.Tid(tid)
                else -> null
            }
            // thread.php?tid= 偶发；常见是 fid 版块列表，无 tid 则不拦
            path.contains("thread.php") && !tid.isNullOrBlank() -> InlineLink.Tid(tid)
            // 私信：nuke.php?func=message#to=732501
            path.contains("nuke.php") && func == "message" -> {
                val to = parseMessageTo(url) ?: return null
                InlineLink.Pm(to = to)
            }
            path.contains("nuke.php") && !uid.isNullOrBlank() -> InlineLink.Uid(uid = uid)
            else -> null
        }
    }

    /** `#to=uid` / `?to=uid` / fragment 里的 to。 */
    private fun parseMessageTo(url: HttpUrl): String? {
        url.queryParameter("to")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val frag = url.fragment?.trim().orEmpty()
        if (frag.isEmpty()) return null
        // to=732501 或纯数字
        if (frag.startsWith("to=", ignoreCase = true)) {
            return frag.substringAfter('=').trim().takeIf { it.isNotEmpty() }
        }
        val m = Regex("""(?:^|[&?])to=([^&]+)""", RegexOption.IGNORE_CASE).find(frag)
        return m?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
            ?: frag.takeIf { it.all { c -> c.isDigit() } }
    }

    /** 规范化后若是站内链则返回对应 [InlineLink]，否则返回普通 [InlineLink.Url]。 */
    fun classifyUrl(raw: String, normalized: String = raw): InlineLink {
        return toInlineLink(normalized) ?: toInlineLink(raw) ?: InlineLink.Url(normalized)
    }

    /**
     * 外开浏览器前是否需要确认：非 NGA 已知域名。
     * 解析失败当外站处理。
     */
    fun needsExternalConfirm(raw: String): Boolean {
        val url = toHttpUrl(raw) ?: return true
        return !isNgaHost(url.host)
    }

    /** 展示用主机名；解析失败返回原文截断。 */
    fun displayHost(raw: String): String {
        val url = toHttpUrl(raw)
        return url?.host?.ifBlank { raw.trim().take(48) } ?: raw.trim().take(48)
    }

    private fun isNgaHost(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        if (h in KNOWN_HOSTS) return true
        if (h.endsWith(".nga.cn") || h.endsWith(".ngabbs.com")) return true
        return false
    }

    private fun toHttpUrl(raw: String): HttpUrl? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        val candidate = when {
            t.startsWith("http://", true) || t.startsWith("https://", true) -> t
            t.startsWith("//") -> "https:$t"
            t.startsWith("/") -> NgaUrls.BASE.trimEnd('/') + t
            t.contains("read.php", true) ||
                t.contains("thread.php", true) ||
                t.contains("nuke.php", true) -> "https://$t"
            else -> return null
        }
        return candidate.toHttpUrlOrNull()
    }
}
