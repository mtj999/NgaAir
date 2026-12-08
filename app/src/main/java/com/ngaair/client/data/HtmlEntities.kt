package com.ngaair.client.data

/**
 * NGA 正文/标题实体还原。
 * 站点常见双重编码（如 &amp;#8226; → &#8226; → •），固定解两轮再合并 UTF-16 代理对。
 */
object HtmlEntities {

    private val named = mapOf(
        "lt" to "<",
        "gt" to ">",
        "amp" to "&",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to "\u00A0",
        "ensp" to "\u2002",
        "emsp" to "\u2003",
        "thinsp" to "\u2009",
        "bull" to "•",
        "middot" to "·",
        "mdash" to "—",
        "ndash" to "–",
        "hellip" to "…",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
    )

    private val entity = Regex(
        """&(?:#x([0-9a-fA-F]+)|#(\d+)|([a-zA-Z][a-zA-Z0-9]+));""",
    )

    fun decode(text: String): String {
        if (text.isEmpty() || text.indexOf('&') < 0) return text
        val once = decodeEntities(text)
        val twice = decodeEntities(once)
        return decodeSurrogateEntityPairs(twice)
    }

    private fun decodeEntities(text: String): String {
        if (text.indexOf('&') < 0) return text
        return entity.replace(text) { m ->
            val hex = m.groupValues[1]
            val dec = m.groupValues[2]
            val name = m.groupValues[3]
            when {
                hex.isNotEmpty() -> codePointToString(hex.toIntOrNull(16)) ?: m.value
                dec.isNotEmpty() -> codePointToString(dec.toIntOrNull()) ?: m.value
                name.isNotEmpty() -> named[name.lowercase()] ?: m.value
                else -> m.value
            }
        }
    }

    /** 合法标量码位才落字；代理区留给 [decodeSurrogateEntityPairs]。 */
    private fun codePointToString(cp: Int?): String? {
        if (cp == null || cp <= 0 || cp > 0x10FFFF) return null
        if (cp in 0xD800..0xDFFF) return null
        return String(Character.toChars(cp))
    }

    /**
     * 连续十进制实体若构成 UTF-16 代理对（表情常见），合并成一个字符。
     * 例：&#55357;&#56836; → 😄
     */
    private fun decodeSurrogateEntityPairs(text: String): String {
        if (text.indexOf("&#") < 0) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val high = parseDecimalEntity(text, i)
            if (high != null && high.value in 0xD800..0xDBFF) {
                val low = parseDecimalEntity(text, high.end)
                if (low != null && low.value in 0xDC00..0xDFFF) {
                    val cp = 0x10000 + ((high.value - 0xD800) shl 10) + (low.value - 0xDC00)
                    out.appendCodePoint(cp)
                    i = low.end
                    continue
                }
            }
            out.append(text[i])
            i++
        }
        return out.toString()
    }

    private data class DecimalEntity(val value: Int, val end: Int)

    private fun parseDecimalEntity(text: String, start: Int): DecimalEntity? {
        if (start + 3 > text.length) return null
        if (text[start] != '&' || text[start + 1] != '#') return null
        var i = start + 2
        var value = 0
        var hasDigit = false
        while (i < text.length) {
            val c = text[i]
            when (c) {
                in '0'..'9' -> {
                    hasDigit = true
                    value = value * 10 + (c - '0')
                    if (value > 0x10FFFF) return null
                    i++
                }
                ';' -> return if (hasDigit) DecimalEntity(value, i + 1) else null
                else -> return null
            }
        }
        return null
    }
}
