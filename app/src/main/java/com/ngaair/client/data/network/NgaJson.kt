package com.ngaair.client.data.network

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.Charset

/** 处理 NGA nuke/app 返回的伪 JSON（可能带 JS 前缀、GBK、脏转义）。 */
object NgaJson {
    private val STORE_MARKER = "window.script_muti_get_var_store"
    private val GBK: Charset = Charset.forName("GBK")

    /**
     * 按字节解码正文。
     * thread.php 等常为 GBK，但 `{` / `"encode":"gbk"` 仍是 ASCII，
     * 不能仅凭「像 JSON」就当 UTF-8，否则中文标题会乱码。
     */
    fun decodeBytes(bytes: ByteArray, contentTypeCharset: String? = null): String {
        if (bytes.isEmpty()) return ""
        contentTypeCharset?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
            runCatching { Charset.forName(name) }.getOrNull()?.let { cs ->
                return String(bytes, cs)
            }
        }

        val utf8 = String(bytes, Charsets.UTF_8)
        if (shouldPreferGbk(utf8)) {
            return String(bytes, GBK)
        }
        if (looksLikePayload(utf8)) return utf8
        return String(bytes, GBK)
    }

    fun extractObjectText(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        val marker = trimmed.indexOf(STORE_MARKER)
        if (marker >= 0) {
            val eq = trimmed.indexOf('=', marker + STORE_MARKER.length)
            if (eq >= 0) {
                return trimmed.substring(eq + 1).trim().trimEnd(';')
            }
        }
        val brace = trimmed.indexOf('{')
        return if (brace >= 0) trimmed.substring(brace) else trimmed
    }

    fun parseObject(raw: String): JSONObject {
        val text = softenNgaJson(extractObjectText(raw))
        if (text.isBlank()) return JSONObject()
        return try {
            JSONObject(text)
        } catch (first: JSONException) {
            // 紧凑 JSON 常有未加引号的数字键：{ 9: 123, 0:1 }
            val quoted = quoteBareNumericKeys(text)
            try {
                JSONObject(quoted)
            } catch (_: JSONException) {
                try {
                    JSONObject(repairTruncatedJson(quoted))
                } catch (_: JSONException) {
                    throw first
                }
            }
        }
    }

    /**
     * 把解析异常收成短文案：保留「Unterminated string at character N」这类摘要 + 响应长度；
     * 不把 org.json 后缀里整段 JSON 糊到界面。
     */
    fun shortParseError(error: Throwable, raw: String = ""): String {
        val root = generateSequence(error) { it.cause }.last()
        val type = root.javaClass.simpleName.ifBlank { "Error" }
        val detail = briefExceptionDetail(root.message)
        val hints = mutableListOf<String>()
        if (raw.isNotBlank() && looksTruncatedPayload(raw)) {
            hints += "响应可能被截断"
            hints += "长度${raw.length}"
        }
        return buildString {
            append("帖子解析失败（")
            append(type)
            if (detail != null) {
                append(": ")
                append(detail)
            }
            hints.forEach { hint ->
                append("; ")
                append(hint)
            }
            append("）")
        }
    }

    /**
     * org.json 常见：`Unterminated string at character 12345 of {"data":...`
     * 只留 of 之前的原因，丢掉后面的 JSON 原文。
     */
    private fun briefExceptionDetail(message: String?): String? {
        val oneLine = message.orEmpty()
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return null
        val ofIdx = oneLine.indexOf(" of ")
        val core = if (ofIdx > 0) oneLine.substring(0, ofIdx).trimEnd() else oneLine
        if (core.isEmpty()) return null
        if (!looksLikePayloadDump(core)) {
            return if (core.length > 120) core.take(120) + "…" else core
        }
        val m = Regex(
            """(?i)((?:Unterminated string|End of input|Missing value|Expected [^o]+?)(?:\s+at character\s+\d+)?)""",
        ).find(oneLine)
        return m?.groupValues?.getOrNull(1)?.trim()
    }

    private fun looksLikePayloadDump(text: String): Boolean {
        return text.contains("{\"data\"") ||
            text.contains(STORE_MARKER) ||
            (text.length > 80 && text.count { it == '{' } >= 2)
    }

    /** 粗测：字符串未闭合或括号不平衡，常见于网关截断。 */
    fun looksTruncatedPayload(raw: String): Boolean {
        val text = extractObjectText(raw)
        if (text.isBlank()) return false
        var brace = 0
        var bracket = 0
        var inString = false
        var escaped = false
        for (c in text) {
            if (inString) {
                if (escaped) {
                    escaped = false
                    continue
                }
                when (c) {
                    '\\' -> escaped = true
                    '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> brace++
                '}' -> brace--
                '[' -> bracket++
                ']' -> bracket--
            }
        }
        return inString || brace > 0 || bracket > 0
    }

    /**
     * 字符串字面量里的裸控制字符（尤其是 Tab）在严格 JSON 里非法；
     * 站点用户备注等字段常直接塞 Tab，这里转成合法转义。
     */
    fun sanitizeControlCharsInStrings(response: String): String {
        val out = StringBuilder(response.length + 16)
        var inString = false
        var escaped = false
        var changed = false
        for (c in response) {
            if (!inString) {
                if (c == '"') inString = true
                out.append(c)
                continue
            }
            if (escaped) {
                escaped = false
                out.append(c)
                continue
            }
            when (c) {
                '\\' -> {
                    escaped = true
                    out.append(c)
                }
                '"' -> {
                    inString = false
                    out.append(c)
                }
                '\b' -> {
                    changed = true
                    out.append("\\b")
                }
                '\t' -> {
                    changed = true
                    out.append("\\t")
                }
                '\n' -> {
                    changed = true
                    out.append("\\n")
                }
                '\u000C' -> {
                    changed = true
                    out.append("\\f")
                }
                '\r' -> {
                    changed = true
                    out.append("\\r")
                }
                else -> {
                    if (c.code in 0..0x1F) {
                        changed = true
                        out.append("\\u").append("%04x".format(c.code))
                    } else {
                        out.append(c)
                    }
                }
            }
        }
        return if (changed) out.toString() else response
    }

    private fun softenNgaJson(raw: String): String {
        val text = raw
            .replace("/*\$js\$*/", "")
            .replace(Regex("\"content\":\\+(\\d+),"), "\"content\":\"+$1\",")
            .replace(Regex("\"subject\":\\+(\\d+),"), "\"subject\":\"+$1\",")
            .replace(Regex("\"content\":(0\\d+),"), "\"content\":\"$1\",")
            .replace(Regex("\"subject\":(0\\d+),"), "\"subject\":\"$1\",")
            .replace(Regex("\"author\":(0\\d+),"), "\"author\":\"$1\",")
        return sanitizeControlCharsInStrings(text)
    }

    /** 与常见客户端一致：把 `{ 9:` / `, 0:` 补成带引号的键。 */
    private fun quoteBareNumericKeys(raw: String): String {
        // 不用 "$1" 替换串，避免 Kotlin 字符串模板/引擎差异
        return BARE_NUMERIC_KEY.replace(raw) { m ->
            m.groupValues[1] + "\"" + m.groupValues[2] + "\"" + m.groupValues[3]
        }
    }

    private val BARE_NUMERIC_KEY = Regex("""([{\[,]\s*)(\d+)(:)""")

    /** 截断体：补上未闭合的引号，并补齐对象/数组括号。 */
    private fun repairTruncatedJson(raw: String): String {
        val out = StringBuilder(raw.trimEnd())
        var inString = false
        var escaped = false
        var brace = 0
        var bracket = 0
        for (c in out) {
            if (!inString) {
                when (c) {
                    '"' -> inString = true
                    '{' -> brace++
                    '}' -> brace--
                    '[' -> bracket++
                    ']' -> bracket--
                }
                continue
            }
            if (escaped) {
                escaped = false
                continue
            }
            when (c) {
                '\\' -> escaped = true
                '"' -> inString = false
            }
        }
        if (inString) out.append('"')
        while (out.isNotEmpty() && (out.last() == ',' || out.last() == ':' || out.last().isWhitespace())) {
            out.deleteCharAt(out.length - 1)
        }
        repeat(bracket.coerceAtLeast(0)) { out.append(']') }
        repeat(brace.coerceAtLeast(0)) { out.append('}') }
        return out.toString()
    }

    fun firstErrorMessage(root: JSONObject): String? {
        if (!root.has("error") || root.isNull("error")) return null
        val err = root.opt("error") ?: return null
        when (err) {
            is String -> return err.takeIf { it.isNotBlank() }
            is JSONArray -> {
                for (i in 0 until err.length()) {
                    err.optString(i).takeIf { it.isNotBlank() }?.let { return it }
                }
            }
            is JSONObject -> {
                err.optString("0").takeIf { it.isNotBlank() }?.let { return it }
                err.optString("msg").takeIf { it.isNotBlank() }?.let { return it }
                err.optString("info").takeIf { it.isNotBlank() }?.let { return it }
                val keys = err.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = err.optString(k)
                    if (v.isNotBlank() && k != "code") return v
                }
            }
        }
        return null
    }

    private fun shouldPreferGbk(utf8Probe: String): Boolean {
        if (utf8Probe.contains('\uFFFD')) return true
        val encode = Regex(""""encode"\s*:\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(utf8Probe)
            ?.groupValues
            ?.getOrNull(1)
            ?.lowercase()
        return encode == "gbk" || encode == "gb2312"
    }

    private fun looksLikePayload(text: String): Boolean {
        return text.contains('{') || text.contains(STORE_MARKER)
    }
}
