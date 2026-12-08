package com.ngaair.client.data.topic

import com.ngaair.client.data.HtmlBreaks
import com.ngaair.client.data.HtmlEntities

/**
 * 正文进扫描前的预处理。固定要求 §1.10：清单冻结，默认不加全文 Regex 趟。
 *
 * **冻结清单（`applyForParse`，顺序勿改）**：
 * 1. `HtmlEntities.decode` — 双重实体 + 代理对
 * 2. `expandReplyMetaKeepLinks` — Reply to 头保留 pid/名/时间，直接写中文「回复」+`@名`
 * 3. `ensureAtOnPostByUid` — 引用头 `Post by [uid]名` 补 `@`（Reply to 已在上步注入；
 *    扫描层无法区分「头里的 uid」与正文 @，须预处理）
 * 4. 剩余 `Post by` →「引用」（仅引用块头）；残留 `Reply to` →「回复」
 * 5. `HtmlBreaks.brToNewlines` — 1br=1n
 * 6. 剥真 HTML 标签（勿用过宽 `<…>`，会误吃 Lua）
 * 7. 错序 `[/quote][/code]` → `[/code][/quote]`
 * 8. `===标题===` → `[h]标题[/h]`（加粗小标题、去掉等号；可外包样式如 `[b]======标题======[/b]`）；
 *    纯 `===`/`======` 行丢掉（含 `[u]======[/u]`；须整行匹配，禁半截吞带字行）
 *
 * 极少数必须新增：写入上表并说明「为何不能进单次扫描」，且 O(n)+语料。
 */
object PostContentPreprocess {

    private val replyMeta = Regex(
        """\[b]\s*Reply to\s*\[pid=[^\]]*].*?\[/pid]\s*Post by\s*\[uid=[^\]]*](.*?)\[/uid]\s*\([^)]*\)\s*\[/b]""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    /** 正文用：保留 pid/名/时间，勿收成「回复 名：」（会丢查看与时间）。 */
    private val replyMetaKeep = Regex(
        """\[b]\s*Reply\s+to\s*\[pid=([^\]]+)]\s*Reply\s*\[/pid]\s*Post\s+by\s*\[uid=([^\]]*)]([^\[\]]*?)\[/uid]\s*(?:\(([^)]*)\))?\s*:?\s*\[/b]""",
        RegexOption.IGNORE_CASE,
    )
    /**
     * 引用/回复头：`Post by [uid=…]名[/uid]` 且名不以 `@` 开头 → 插入 `@`。
     * 已带 `@`（含 Reply to expand）不重复。
     */
    private val postByUidNeedAt = Regex(
        """(?i)Post\s+by\s+(\[uid=[^\]]*])(?!@)([^\[\]]+?)(\[/uid])""",
    )
    private val postByPlain = Regex("""(?i)\bPost\s+by\b""")
    private val replyToPlain = Regex("""(?i)\bReply\s+to\b""")
    /** 只剥真 HTML；禁止 `\<[^>]+\>`，会误吃 Lua 的 `<= … >`。 */
    private val htmlTag = Regex("""</?[a-zA-Z][^>]*>""")
    /**
     * 独占一行的纯 ===/======：整行去掉。
     * 行首行尾可包样式开闭（如 `[u]======[/u]`）。须落到行尾，避免半截吞 `[b]======标题…`。
     */
    private val hrEqualsLine = Regex(
        """(?m)^[ \t]*(?:\[[a-zA-Z][\w]*(?:=[^\]\r\n]*)?])*={3,}(?:\[/[a-zA-Z][\w]*])*[ \t]*(?:\r?\n|$)""",
    )
    /**
     * `===标题===` → 只留标题（可外包样式开闭）。
     * g1=开标签串，g2=标题，g3=闭标签串。
     */
    private val hrEqualsWrap = Regex(
        """(?m)^[ \t]*((?:\[[a-zA-Z][\w]*(?:=[^\]\r\n]*)?])*)={3,}[ \t]*(.+?)[ \t]*={3,}((?:\[/[a-zA-Z][\w]*])*)[ \t]*$""",
    )
    private val crossedQuoteCodeClose =
        Regex("""\[/quote](\s*)\[/code]""", RegexOption.IGNORE_CASE)

    /** 进 `parseBlocks` 之前的全文预处理；清单见文件头。 */
    fun applyForParse(raw: String): String {
        var text = HtmlEntities.decode(raw)
        text = expandReplyMetaKeepLinks(text)
        text = ensureAtOnPostByUid(text)
        // Reply to 已在 expand 写成「回复」；此处剩余 Post by 来自引用块 →「引用」
        text = postByPlain.replace(text, "引用")
        text = replyToPlain.replace(text, "回复")
        text = HtmlBreaks.brToNewlines(text)
        text = htmlTag.replace(text, "")
        text = crossedQuoteCodeClose.replace(text, "[/code]$1[/quote]")
        text = hrEqualsWrap.replace(text) { m ->
            val opens = m.groupValues[1]
            val title = m.groupValues[2].trim()
            val closes = m.groupValues[3]
            when {
                title.isEmpty() || title.all { it == '=' } -> ""
                else -> "[h]$opens$title$closes[/h]"
            }
        }
        return text
    }

    /** `Post by [uid]名[/uid]` → 名前置 `@`（已有则跳过）。 */
    private fun ensureAtOnPostByUid(text: String): String {
        if (text.isEmpty()) return text
        return postByUidNeedAt.replace(text) { m ->
            val open = m.groupValues[1]
            val name = m.groupValues[2].trim()
            val close = m.groupValues[3]
            if (name.isEmpty()) m.value else "Post by $open@$name$close"
        }
    }

    /**
     * 列表摘要：`[b]Reply to … Post by [uid]名[/uid] (时间)[/b]` →「回复 名：」。
     * 不在 `applyForParse` 清单内（列表摘要专用）。
     */
    fun rewriteReplyMeta(text: String): String {
        if (text.isEmpty()) return text
        return replyMeta.replace(text) { m ->
            val name = m.groupValues.getOrNull(1)?.trim().orEmpty()
            if (name.isBlank()) "回复：" else "回复 $name："
        }
    }

    /**
     * 发帖编辑器预填：去掉 Reply to 关联头。
     * 不在 `applyForParse` 清单内（编辑器专用）。
     */
    fun stripEditorReplyMeta(text: String): String {
        if (text.isEmpty()) return text
        var out = replyMetaKeep.replace(text, "")
        out = replyMeta.replace(out, "")
        return out.trimStart()
    }

    /** 纯 `===` 行丢掉；`===标题===` 只留标题。扫描 flush 时复用。 */
    fun stripEqualsDecor(s: String): String {
        val unwrapped = hrEqualsWrap.replace(s) { m ->
            val opens = m.groupValues[1]
            val title = m.groupValues[2].trim()
            val closes = m.groupValues[3]
            if (title.isEmpty() || title.all { it == '=' }) "" else "$opens$title$closes"
        }
        return hrEqualsLine.replace(unwrapped, "")
    }

    /**
     * Reply to → 与引用头同结构，但中文标成「回复」（勿写 Post by，
     * 否则下一步会把引用/回复都收成「引用」）。
     */
    private fun expandReplyMetaKeepLinks(text: String): String {
        if (text.isEmpty()) return text
        return replyMetaKeep.replace(text) { m ->
            val pidAttr = m.groupValues[1].trim()
            val uid = m.groupValues[2].trim()
            val name = m.groupValues[3].trim()
            val date = m.groupValues[4].trim()
            buildString {
                append("[pid=").append(pidAttr).append("]Reply[/pid] ")
                append("回复 [uid=").append(uid).append("]@").append(name).append("[/uid]")
                if (date.isNotEmpty()) append(" (").append(date).append(")")
                append(":")
            }
        }
    }
}
