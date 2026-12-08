package com.ngaair.client.data

/** NGA 站点地址；首期固定 bbs.nga.cn。 */
object NgaUrls {
    const val HOST = "bbs.nga.cn"
    const val BASE = "https://$HOST/"

    /** 登录页：account.html 网页形态（不伪装官方 UA）。 */
    const val LOGIN = "${BASE}nuke/account.html?login&style=default"

    /** 版块目录（分类 / 分组 / 版块）。 */
    const val FORUM_CATEGORY = "${BASE}app_api.php?__lib=home&__act=category"

    /** nuke 接口入口（收藏等）。 */
    const val NUKE = "${BASE}nuke.php"

    /** App API（刮墙签到等）。 */
    const val APP_API = "${BASE}app_api.php"

    /** 版块关键词搜索（需登录）。 */
    const val FORUM = "${BASE}forum.php"

    /** 帖子列表。 */
    const val THREAD = "${BASE}thread.php"

    /** 帖子详情（楼层）。 */
    const val READ = "${BASE}read.php"

    /** 站点用户协议 / 隐私政策（官方 legal 页）。 */
    const val LEGAL_AGREEMENT = "${BASE}misc/legal/1/agreement.html"
    const val LEGAL_PRIVACY = "${BASE}misc/legal/1/privacy.html"

    /** 发帖 / 回帖。 */
    const val POST = "${BASE}post.php"

    /** 附件上传（默认图床；预取若带回 attach_url 则优先用那个）。 */
    const val ATTACH_UPLOAD = "https://img8.nga.cn/attach.php"

    /** 附件 / 图片 CDN 根。 */
    const val ATTACH_BASE = "https://img.nga.cn/attachments/"

    /** 站内表情 smile 图（ac39.png 等）。 */
    const val SMILE_BASE = "https://img4.nga.cn/ngabbs/post/smile/"

    /** 用于读写 Cookie 的站点根 URL。 */
    const val COOKIE_URL = BASE

    private val legacyImageHostSuffixes = listOf(".nga.178.com", ".ngacn.cc", ".ngabbs.com")

    /**
     * 旧图床域名（如 img.nga.178.com）DNS 已失效，同源路径改到 img.nga.cn / img4.nga.cn。
     * 相对路径先拼 [ATTACH_BASE] 再改写。
     */
    fun resolveAttachmentUrl(raw: String, attachBase: String = ATTACH_BASE): String? {
        val value = raw.trim().replace("&amp;", "&")
        if (value.isEmpty()) return null
        val absolute = when {
            value.startsWith("http://", ignoreCase = true) ||
                value.startsWith("https://", ignoreCase = true) -> value
            value.startsWith("//") -> "https:$value"
            value.startsWith("attachments/", ignoreCase = true) -> "https://img.nga.cn/$value"
            else -> {
                val clean = value.removePrefix("./").removePrefix("/")
                attachBase.trimEnd('/') + "/" + clean
            }
        }
        return rewriteLegacyImageHost(absolute)
    }

    /** 把仍写死的旧 CDN host 换成现网可解析域名。 */
    fun rewriteLegacyImageHost(url: String): String {
        val schemeSplit = url.indexOf("://")
        if (schemeSplit < 0) return url
        val afterScheme = schemeSplit + 3
        val pathStart = url.indexOf('/', afterScheme).let { if (it < 0) url.length else it }
        val host = url.substring(afterScheme, pathStart).lowercase()
        val legacy = legacyImageHostSuffixes.firstOrNull { host.endsWith(it) } ?: return url
        val prefix = host.removeSuffix(legacy)
        val isImgHost = prefix == "img" ||
            (prefix.startsWith("img") && prefix.length > 3 && prefix.drop(3).all { it.isDigit() })
        if (!isImgHost) return url
        val path = url.substring(pathStart)
        val newHost = if (path.startsWith("/ngabbs/", ignoreCase = true)) "img4.nga.cn" else "img.nga.cn"
        return "https://$newHost$path"
    }

    /**
     * 正文/列表默认小图：原图 URL 后加 `.thumb.jpg`（官方约 320 宽档）。
     * 仅 NGA 图床；外链原样。已是 thumb/medium、表情/头像路径不改。
     */
    fun toThumbJpg(fullUrl: String): String {
        if (!supportsNgaThumb(fullUrl)) return fullUrl
        if (fullUrl.contains(".thumb.", ignoreCase = true) ||
            fullUrl.contains(".medium.", ignoreCase = true)
        ) {
            return fullUrl
        }
        val q = fullUrl.indexOf('?')
        val base = if (q >= 0) fullUrl.substring(0, q) else fullUrl
        val query = if (q >= 0) fullUrl.substring(q) else ""
        return "$base.thumb.jpg$query"
    }

    /** 可否走 CDN `.thumb.jpg`（外链乱加会 404）。 */
    fun supportsNgaThumb(url: String): Boolean {
        val schemeSplit = url.indexOf("://")
        if (schemeSplit < 0) return false
        val afterScheme = schemeSplit + 3
        val pathStart = url.indexOf('/', afterScheme).let { if (it < 0) url.length else it }
        val host = url.substring(afterScheme, pathStart).lowercase()
        if (!host.endsWith("nga.cn")) return false
        val path = if (pathStart < url.length) url.substring(pathStart).lowercase() else ""
        // 表情 / 头像本身很小，不必也不一定有 thumb
        if (path.contains("/post/smile/") || path.contains("/avatars/")) return false
        return true
    }
}
