package com.ngaair.client.data.network

/**
 * NGA 短错误页（HTTP 常为 403，头 `X-NGA-CONTENT-TYPE: short-message`）
 * 用注释包住文案：`<!--msginfostart-->…<!--msginfoend-->`。
 */
object NgaHtmlMessage {
    private val MSG_INFO = Regex(
        """<!--\s*msginfostart\s*-->([\s\S]*?)<!--\s*msginfoend\s*-->""",
        RegexOption.IGNORE_CASE,
    )
    private val TAG = Regex("""<[^>]+>""")

    /** 取首条非空错误说明；无标记则 null。 */
    fun firstErrorInfo(html: String): String? {
        if (html.isBlank()) return null
        if (!html.contains("msginfostart", ignoreCase = true)) return null
        for (match in MSG_INFO.findAll(html)) {
            val text = stripTags(match.groupValues[1]).trim()
            if (text.isNotEmpty()) return text
        }
        return null
    }

    private fun stripTags(raw: String): String =
        TAG.replace(raw, " ")
            .replace("&nbsp;", " ")
            .replace("&gt;", ">")
            .replace("&lt;", "<")
            .replace("&amp;", "&")
            .replace(Regex("""\s+"""), " ")
}
