package com.ngaair.client.data

/**
 * HTML `<br>` / `<br/>` / `<br …>` → 一个 `\n`。
 * 顺带走后面紧跟的一个字面 `\r?\n`（源里常见 `<br/>\n`），避免 1br→2n。
 * 无 br 则原样返回（contentRaw 往往已是转码结果）。
 */
object HtmlBreaks {

    private val brTag = Regex("""<br\b[^>]*>\r?\n?""", RegexOption.IGNORE_CASE)

    fun brToNewlines(text: String): String {
        if (text.isEmpty() || !text.contains("<br", ignoreCase = true)) return text
        return brTag.replace(text, "\n")
    }
}
