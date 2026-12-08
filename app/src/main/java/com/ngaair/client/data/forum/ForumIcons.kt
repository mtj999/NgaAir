package com.ngaair.client.data.forum

/** NGA 官方版块图标 CDN（与站点 app 同源路径）。 */
object ForumIcons {
    const val DEFAULT_BASE = "https://img4.nga.cn/ngabbs/nga_classic/f/app/"

    fun normalizeBase(raw: String?): String {
        val base = raw?.trim().orEmpty()
        if (base.isBlank()) return DEFAULT_BASE
        val https = if (base.startsWith("http://")) {
            "https://" + base.removePrefix("http://")
        } else {
            base
        }
        return if (https.endsWith("/")) https else "$https/"
    }

    fun url(iconId: String?, base: String = DEFAULT_BASE): String? {
        val id = iconId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return "${normalizeBase(base)}$id.png"
    }

    /** 无自定义图标时用官方 0.png 占位。 */
    fun urlOrPlaceholder(iconId: String?, base: String = DEFAULT_BASE): String {
        return url(iconId, base) ?: url("0", base)!!
    }

    fun placeholderUrl(base: String = DEFAULT_BASE): String = url("0", base)!!

    /** 优先 icon 字段，其次 id / fid / stid。 */
    fun resolveIconId(icon: String?, id: String?, fid: String?, stid: String?): String? {
        return icon?.takeIf { it.isNotBlank() }
            ?: id?.takeIf { it.isNotBlank() }
            ?: fid?.takeIf { it.isNotBlank() }
            ?: stid?.takeIf { it.isNotBlank() && it != "0" }
    }
}
