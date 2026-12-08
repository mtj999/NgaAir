package com.ngaair.client.data.user

/**
 * 把用户信息里的头像字段还原成可加载地址。
 * 规则与站点网页一致：短码 `.a/`、站内 face 文件名、http(s) 直链。
 */
object AvatarUrls {
    private val shortCode = Regex(
        """\.a/(\d+)_(\d+)\.(jpg|jpeg|png|gif|webp)(\?\d+)?""",
        RegexOption.IGNORE_CASE,
    )
    private val faceFile = Regex("""^[\w.\-]+\.(jpg|jpeg|png|gif|webp)$""", RegexOption.IGNORE_CASE)

    fun resolve(raw: String, uid: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return ""

        shortCode.find(value)?.let { m ->
            val avatarUid = m.groupValues[1]
            val index = m.groupValues[2]
            val ext = m.groupValues[3].lowercase()
            val query = m.groupValues[4]
            val path = uid2path(avatarUid).ifBlank { uid2path(uid) }
            if (path.isBlank()) return ""
            return "https://img.nga.cn/avatars/2002/$path/${avatarUid}_$index.$ext$query"
        }

        // 有的字段是 JSON 字符串，里头嵌了短码或 URL
        if (value.startsWith("{") || value.startsWith("[")) {
            shortCode.find(value)?.let { return resolve(it.value, uid) }
            Regex("""https?://[^\s"']+""", RegexOption.IGNORE_CASE).find(value)?.let { m ->
                val url = m.value
                if (url.contains("nga.cn") || url.contains("178.com")) return url
            }
        }

        if (value.startsWith("http://", true) || value.startsWith("https://", true)) {
            return if (value.contains("nga.cn") || value.contains("178.com")) value else ""
        }

        return if (faceFile.matches(value)) {
            "https://img4.nga.cn/ngabbs/face/$value"
        } else {
            ""
        }
    }

    /** uid → 16 进制 9 位，每 3 位一组倒序。 */
    private fun uid2path(uid: String): String {
        val id = uid.toLongOrNull() ?: return ""
        if (id <= 0L) return ""
        val hex = id.toString(16).padStart(9, '0').takeLast(9)
        if (hex.length < 9) return ""
        return "${hex.substring(6, 9)}/${hex.substring(3, 6)}/${hex.substring(0, 3)}"
    }
}
