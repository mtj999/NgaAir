package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaInternalLinks
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.editor.StickerCatalog

/**
 * 把楼层 / 私信 content 拆成可读分段。
 *
 * 维护细则见固定要求 §1.10。
 *
 * **流水线**：入口预处理见 [PostContentPreprocess] 冻结清单；本文件单次扫描；Compose 只画。
 * **不丢字**：见 [UbbTagPolicy] — Unknown 字面露出；解析失败当字留下；仅 Peel 表可剥壳。
 * **回归**：先补 `post_corpus` must/must-not（红）再改本解析（绿）；无语料不改行为。
 */
object PostContentParser {

    /** 引用再套引用时不再加灰框，改为摊平，避免剥光内层样式。 */
    private const val NEST_FLATTEN_DEPTH = 3
    /** 极深嵌套才剥标签，防止病态帖炸栈。 */
    private const val NEST_HARD_STRIP_DEPTH = 12

    private val emojiTag = Regex("""\[s:(ac|a2|ng|pst|dt|pg):([^\]]+)]""", RegexOption.IGNORE_CASE)
    /** 旧式 `[s:42]` 数字表情。 */
    private val emojiNumeric = Regex("""\[s:(\d+)]""", RegexOption.IGNORE_CASE)
    private val openTag = Regex(
        """\[([a-zA-Z][\w]*)(?:=([^\]]*))?]|\[([a-zA-Z][\w]*)\s+([^\]]*)]""",
        RegexOption.IGNORE_CASE,
    )
    /** 孤闭合：块级残留跳过；行内闭合须进 pending，交给 parseInline 配对。 */
    private val orphanCloseTag = Regex("""\[/([a-zA-Z][\w]*)]""", RegexOption.IGNORE_CASE)
    private val inlineCloseKeep = setOf(
        "b", "i", "u", "del", "color", "size", "font",
        "url", "tid", "pid", "uid", "at", "title", "sup", "sub", "attach",
    )

    private data class Style(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val colorName: String? = null,
        val relativeSize: Float = 1f,
        val link: InlineLink? = null,
        val align: String? = null,
    )

    fun parse(raw: String, attachBase: String = NgaUrls.ATTACH_BASE): List<ContentBlock> {
        if (raw.isBlank()) return emptyList()
        val text = PostContentPreprocess.applyForParse(raw)
        return parseBlocks(text, attachBase, depth = 0, listDepth = 0)
    }

    /** 列表摘要收短 Reply 头；委托预处理模块。 */
    fun rewriteReplyMeta(text: String): String =
        PostContentPreprocess.rewriteReplyMeta(text)

    /** 发帖编辑器去掉 Reply to 关联头；委托预处理模块。 */
    fun stripEditorReplyMeta(text: String): String =
        PostContentPreprocess.stripEditorReplyMeta(text)

    private fun parseBlocks(
        text: String,
        attachBase: String,
        depth: Int,
        listDepth: Int,
    ): List<ContentBlock> {
        if (text.isEmpty()) return emptyList()
        val blocks = mutableListOf<ContentBlock>()
        var i = 0
        val pending = StringBuilder()

        /**
         * 冲出 pending：段内 `\n` 保留；块间纯空白丢弃；
         * 首尾 ≥2 个 `\n` 只垫一块 `\n\n`（一行空即可）；`===…===` 装饰已在 mid 内剥掉。
         */
        fun flushText() {
            if (pending.isEmpty()) return
            var s = pending.toString()
            pending.clear()
            if (s.isEmpty() || s.all { it.isWhitespace() }) return
            val leadCount = s.takeWhile { it == '\n' }.length
            if (leadCount > 0) s = s.drop(leadCount)
            if (leadCount >= 2) blocks += ContentBlock.Text("\n\n")
            val trailCount = s.takeLastWhile { it == '\n' }.length
            val mid = if (trailCount > 0) s.dropLast(trailCount) else s
            val body = PostContentPreprocess.stripEqualsDecor(mid)
            if (body.isNotBlank()) {
                val spans = parseInline(body, Style(), attachBase)
                if (spans.isNotEmpty()) blocks += ContentBlock.Text(spans)
            }
            if (trailCount >= 2) blocks += ContentBlock.Text("\n\n")
        }

        while (i < text.length) {
            if (text[i] != '[') {
                pending.append(text[i])
                i++
                continue
            }
            // 表情留给 parseInline 做成行内，与前后文字同一行
            val emoji = emojiTag.find(text, i)
            if (emoji != null && emoji.range.first == i) {
                pending.append(emoji.value)
                i = emoji.range.last + 1
                continue
            }
            val emojiNum = emojiNumeric.find(text, i)
            if (emojiNum != null && emojiNum.range.first == i) {
                pending.append(emojiNum.value)
                i = emojiNum.range.last + 1
                continue
            }
            val open = openTag.find(text, i)
            if (open == null || open.range.first != i) {
                // 孤闭合：[/code] 等块级残留跳过；[/url]/[/b] 等行内进 pending
                val orphan = orphanCloseTag.find(text, i)
                if (orphan != null && orphan.range.first == i) {
                    val name = orphan.groupValues[1].lowercase()
                    if (name in inlineCloseKeep) {
                        pending.append(orphan.value)
                    }
                    i = orphan.range.last + 1
                    continue
                }
                pending.append(text[i])
                i++
                continue
            }
            val tag = (open.groupValues[1].ifBlank { open.groupValues[3] }).lowercase()
            val attr = open.groupValues[2].ifBlank { open.groupValues[4] }.trim()
            val afterOpen = open.range.last + 1

            when (tag) {
                "img" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "img")
                    if (close == null) {
                        // 失败留字：无闭合则开标签进正文
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val body = text.substring(afterOpen, close.tagStart).trim()
                        val url = resolveMediaUrl(body, attachBase)
                        if (url != null) {
                            blocks += ContentBlock.Image(url)
                        } else {
                            // 解析不出 URL：整段当字留下
                            pending.append(open.value).append(body).append("[/img]")
                            flushText()
                        }
                        i = close.afterEnd
                    }
                }
                // [album=标题] 多行相对路径 → 标题字 + 多张 Image（复用现有点图浏览）
                "album" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "album")
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val body = text.substring(afterOpen, close.tagStart)
                        val paths = body.split(Regex("""\s+"""))
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        val urls = paths.mapNotNull { resolveMediaUrl(it, attachBase) }
                        if (urls.isEmpty()) {
                            pending.append(open.value).append(body).append("[/album]")
                            flushText()
                        } else {
                            val title = attr.trim()
                            if (title.isNotEmpty()) {
                                blocks += ContentBlock.Text(title)
                            }
                            for (url in urls) {
                                blocks += ContentBlock.Image(url)
                            }
                        }
                        i = close.afterEnd
                    }
                }
                "flash" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "flash")
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val body = text.substring(afterOpen, close.tagStart).trim()
                        val isVideo = attr.contains("video", ignoreCase = true) ||
                            body.contains(".mp4", ignoreCase = true)
                        if (isVideo) {
                            val url = resolveMediaUrl(body, attachBase)
                            if (url != null) {
                                blocks += ContentBlock.Video(url)
                            } else {
                                pending.append(open.value).append(body).append("[/flash]")
                                flushText()
                            }
                        }
                        // 非 video 的 flash：按既有语义吞媒体壳（语料禁露出 mp4 路径）
                        i = close.afterEnd
                    }
                }
                "quote" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "quote")
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val inner = text.substring(afterOpen, close.tagStart)
                        val source = extractQuoteSource(inner)
                        // 过深不再套引用壳，但仍解析（勿 stripTags，否则折叠里颜色/粗体/删除线被剥光）
                        val child = parseNestedBlocks(inner, attachBase, depth, listDepth)
                        if (child.isNotEmpty()) {
                            if (depth >= NEST_FLATTEN_DEPTH) {
                                blocks += child
                            } else {
                                blocks += ContentBlock.Quote(
                                    blocks = child,
                                    sourcePid = source?.pid,
                                    sourceTid = source?.tid,
                                    sourcePage = source?.page,
                                )
                            }
                        }
                        i = close.afterEnd
                    }
                }
                "table" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "table")
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val inner = text.substring(afterOpen, close.tagStart)
                        val table = parseTable(inner, attachBase, depth, listDepth)
                        if (table != null) blocks += table
                        i = close.afterEnd
                    }
                }
                "collapse" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "collapse")
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val title = attr.ifBlank { "折叠内容" }
                        val inner = text.substring(afterOpen, close.tagStart)
                        // 折叠壳始终保留；内层过深仍解析样式，不 stripTags
                        val child = parseNestedBlocks(inner, attachBase, depth, listDepth)
                        blocks += ContentBlock.Collapse(title = title, blocks = child)
                        i = close.afterEnd
                    }
                }
                "code" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "code")
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val body = text.substring(afterOpen, close.tagStart)
                        if (body.isNotBlank()) blocks += ContentBlock.Code(body.trim())
                        i = close.afterEnd
                    }
                }
                "list" -> {
                    flushText()
                    val close = findClose(text, afterOpen, "list")
                    val rest = if (close == null) text.substring(afterOpen) else null
                    // [/list] 写在外层闭合之后时，本层找不到闭合；只要有 [*] 就收到当前容器末尾
                    if (close == null && (rest == null || !rest.contains("[*]"))) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val inner = if (close != null) {
                            text.substring(afterOpen, close.tagStart)
                        } else {
                            rest.orEmpty()
                        }
                        val ordered = attr.equals("1", ignoreCase = true) ||
                            attr.equals("a", ignoreCase = true) ||
                            attr.equals("i", ignoreCase = true)
                        val items = splitListItems(inner).map { item ->
                            parseNestedBlocks(item, attachBase, depth, listDepth + 1)
                        }.filter { it.isNotEmpty() }
                        if (items.isNotEmpty()) {
                            blocks += ContentBlock.ListBlock(
                                ordered = ordered,
                                items = items,
                                markerDepth = listDepth,
                            )
                        }
                        i = close?.afterEnd ?: text.length
                    }
                }
                "hr" -> {
                    flushText()
                    blocks += ContentBlock.Divider()
                    val close = findClose(text, afterOpen, tag)
                    i = close?.afterEnd ?: afterOpen
                }
                // 标题：网页 [h] 加粗；空 [h][/h] 本 App 不显示分割线，直接跳过
                "h", "headline" -> {
                    flushText()
                    val close = findClose(text, afterOpen, tag)
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val inner = text.substring(afterOpen, close.tagStart)
                        if (inner.isNotBlank()) {
                            val child = mapInlineSpans(parseBlocks(inner, attachBase, depth + 1, listDepth)) {
                                it.copy(bold = true)
                            }
                            if (child.isNotEmpty()) {
                                blocks += ContentBlock.Headline(child)
                            }
                        }
                        i = close.afterEnd
                    }
                }
                // 对齐是块容器：保留 center/left/right，内含 [img] 等须整段解析
                "align", "l", "r" -> {
                    flushText()
                    val close = findClose(text, afterOpen, tag)
                    if (close == null) {
                        pending.append(open.value)
                        i = afterOpen
                    } else {
                        val inner = text.substring(afterOpen, close.tagStart)
                        val child = parseBlocks(inner, attachBase, depth + 1, listDepth)
                        if (child.isNotEmpty()) {
                            blocks += ContentBlock.Aligned(
                                align = resolveContentAlign(tag, attr),
                                blocks = child,
                            )
                        }
                        i = close.afterEnd
                    }
                }
                // size/b/color/font 包住块标签时必须整段解析，否则闭合标签会漏成字。
                // font 不改字型，只去掉壳。
                "b", "color", "size", "font" -> {
                    val close = findClose(text, afterOpen, tag)
                    val inner = close?.let { text.substring(afterOpen, it.tagStart) }
                    if (close != null && inner != null && containsBlockUbb(inner)) {
                        flushText()
                        // 样式包块不是容器嵌套，不占 depth，否则 quote/size/color/list 会把内层标签剥掉
                        val child = parseBlocks(inner, attachBase, depth, listDepth)
                        val styled = when (tag) {
                            "b" -> mapInlineSpans(child) { it.copy(bold = true) }
                            // 外层 color 不染已是链接的 span；[url] 内自带 color 已写在 colorName 上
                            "color" -> mapInlineSpans(child) { span ->
                                when {
                                    span.link != null -> span
                                    span.colorName.isNullOrBlank() ->
                                        span.copy(colorName = attr.ifBlank { null })
                                    else -> span
                                }
                            }
                            "font" -> child
                            else -> {
                                val scale = parseSize(attr, 1f)
                                mapInlineSpans(child) { it.copy(relativeSize = it.relativeSize * scale) }
                            }
                        }
                        if (styled.isNotEmpty()) blocks += styled
                        i = close.afterEnd
                    } else {
                        pending.append(open.value)
                        i = afterOpen
                    }
                }
                // [url] 包住 [img] 等块时，不能把开标签留在行内，否则 [/url] 会漏成字
                "url" -> {
                    val close = findClose(text, afterOpen, tag)
                    val inner = close?.let { text.substring(afterOpen, it.tagStart) }
                    if (close != null && inner != null && containsBlockUbb(inner)) {
                        flushText()
                        val child = parseBlocks(inner, attachBase, depth + 1, listDepth)
                        val rawUrl = attr.ifBlank { stripTags(inner).trim() }
                        val link = NgaInternalLinks.classifyUrl(rawUrl, normalizeUrl(rawUrl))
                        val linked = mapInlineSpans(child) { span ->
                            // 已有内层 color 的 colorName 保留；无链才挂 url
                            if (span.link != null) span else span.copy(link = link, underline = true)
                        }
                        if (linked.isNotEmpty()) blocks += linked
                        i = close.afterEnd
                    } else {
                        pending.append(open.value)
                        i = afterOpen
                    }
                }
                "i", "u", "del",
                "tid", "pid", "uid", "at", "title", "sup", "sub", "attach",
                -> {
                    // 行内：整段交给 inline 解析，避免在块级截断（attach 不单独成行）
                    pending.append(open.value)
                    i = afterOpen
                }
                else -> {
                    when (UbbTagPolicy.kind(tag)) {
                        UbbTagKind.Peel -> {
                            // 故意剥壳（如 randomblock）；须有语料 mustNotContain
                            val close = findClose(text, afterOpen, tag)
                            if (close != null) {
                                flushText()
                                val inner = text.substring(afterOpen, close.tagStart)
                                if (inner.isNotBlank()) {
                                    if (depth >= 4) {
                                        pending.append(stripTags(inner))
                                        flushText()
                                    } else {
                                        blocks += parseBlocks(inner, attachBase, depth + 1, listDepth)
                                    }
                                }
                                i = close.afterEnd
                            } else {
                                i = afterOpen
                            }
                        }
                        UbbTagKind.Unknown -> {
                            // 字面露出开/闭标签；内层继续解析
                            val close = findClose(text, afterOpen, tag)
                            if (close != null) {
                                flushText()
                                pending.append(open.value)
                                flushText()
                                val inner = text.substring(afterOpen, close.tagStart)
                                if (inner.isNotBlank()) {
                                    if (depth >= 4) {
                                        pending.append(stripTags(inner))
                                        flushText()
                                    } else {
                                        blocks += parseBlocks(inner, attachBase, depth + 1, listDepth)
                                    }
                                }
                                pending.append(text, close.tagStart, close.afterEnd)
                                flushText()
                                i = close.afterEnd
                            } else {
                                pending.append(open.value)
                                i = afterOpen
                            }
                        }
                        UbbTagKind.Handle -> {
                            // when 未覆盖的 Handle：失败留字
                            pending.append(open.value)
                            i = afterOpen
                        }
                    }
                }
            }
        }
        flushText()
        return blocks
    }

    private data class ClosePos(val tagStart: Int, val contentStart: Int, val afterEnd: Int)

    private fun findClose(text: String, from: Int, tag: String): ClosePos? {
        val needle = "[/$tag]"
        var depth = 1
        var i = from
        val openNeedle = "[$tag"
        while (i < text.length) {
            val nextClose = text.indexOf(needle, i, ignoreCase = true)
            if (nextClose < 0) return null
            val nextOpen = text.indexOf(openNeedle, i, ignoreCase = true)
            if (nextOpen in 0 until nextClose) {
                // 确认是开标签而非 [/tag]
                val after = nextOpen + openNeedle.length
                if (after < text.length) {
                    val c = text[after]
                    if (c == ']' || c == '=' || c.isWhitespace()) {
                        depth++
                        i = after
                        continue
                    }
                }
            }
            depth--
            if (depth == 0) {
                return ClosePos(
                    tagStart = nextClose,
                    contentStart = from,
                    afterEnd = nextClose + needle.length,
                )
            }
            i = nextClose + needle.length
        }
        return null
    }

    /**
     * 只切本层 `[*]`；嵌套 `[list]…[/list]` 内的 `[*]` 不动，
     * 否则内层被拆碎，外层 `[/list]` 会漏成正文。
     */
    private fun splitListItems(inner: String): List<String> {
        if (inner.isEmpty()) return emptyList()
        val items = mutableListOf<String>()
        val current = StringBuilder()
        var listDepth = 0
        var i = 0
        while (i < inner.length) {
            if (inner[i] == '[') {
                if (inner.regionMatches(i, "[/list]", 0, 7, ignoreCase = true)) {
                    if (listDepth > 0) listDepth--
                    current.append(inner, i, i + 7)
                    i += 7
                    continue
                }
                if (inner.regionMatches(i, "[list", 0, 5, ignoreCase = true)) {
                    val after = i + 5
                    if (after < inner.length) {
                        val c = inner[after]
                        if (c == ']' || c == '=' || c.isWhitespace()) {
                            val end = inner.indexOf(']', after)
                            if (end >= 0) {
                                listDepth++
                                current.append(inner, i, end + 1)
                                i = end + 1
                                continue
                            }
                        }
                    }
                }
                if (listDepth == 0 && i + 3 <= inner.length &&
                    inner[i + 1] == '*' && inner[i + 2] == ']'
                ) {
                    val chunk = current.toString().trim()
                    if (chunk.isNotEmpty()) items += chunk
                    current.clear()
                    i += 3
                    continue
                }
            }
            current.append(inner[i])
            i++
        }
        val last = current.toString().trim()
        if (last.isNotEmpty()) items += last
        return items
    }

    private val blockUbbProbe = Regex(
        """\[(?:h|headline|quote|collapse|list|table|img|flash|album|hr|align|l|r)(?:=|[\]\s])""",
        RegexOption.IGNORE_CASE,
    )

    private fun containsBlockUbb(inner: String): Boolean = blockUbbProbe.containsMatchIn(inner)

    private fun mapInlineSpans(
        blocks: List<ContentBlock>,
        transform: (InlineSpan) -> InlineSpan,
    ): List<ContentBlock> = blocks.map { block ->
        when (block) {
            is ContentBlock.Text -> ContentBlock.Text(block.spans.map(transform))
            is ContentBlock.Quote -> block.copy(
                blocks = mapInlineSpans(block.blocks, transform),
            )
            is ContentBlock.Collapse -> block.copy(
                blocks = mapInlineSpans(block.blocks, transform),
            )
            is ContentBlock.Aligned -> block.copy(
                blocks = mapInlineSpans(block.blocks, transform),
            )
            is ContentBlock.Headline -> block.copy(
                blocks = mapInlineSpans(block.blocks, transform),
            )
            is ContentBlock.ListBlock -> block.copy(
                items = block.items.map { mapInlineSpans(it, transform) },
            )
            is ContentBlock.Table -> block.copy(
                rows = block.rows.map { row ->
                    row.map { cell ->
                        cell.copy(blocks = mapInlineSpans(cell.blocks, transform))
                    }
                },
            )
            else -> block
        }
    }

    private fun styledSpan(text: String, base: Style): InlineSpan = InlineSpan(
        text = text,
        bold = base.bold,
        italic = base.italic,
        underline = base.underline,
        strike = base.strike,
        colorName = base.colorName,
        relativeSize = base.relativeSize,
        link = base.link,
    )

    private fun parseInline(
        raw: String,
        base: Style,
        attachBase: String,
    ): List<InlineSpan> {
        if (raw.isEmpty()) return emptyList()
        val out = mutableListOf<InlineSpan>()
        var i = 0
        val buf = StringBuilder()

        fun flush() {
            if (buf.isEmpty()) return
            out += InlineSpan(
                text = buf.toString(),
                bold = base.bold,
                italic = base.italic,
                underline = base.underline,
                strike = base.strike,
                colorName = base.colorName,
                relativeSize = base.relativeSize,
                link = base.link,
            )
            buf.clear()
        }

        while (i < raw.length) {
            if (raw[i] != '[') {
                buf.append(raw[i])
                i++
                continue
            }
            val emoji = emojiTag.find(raw, i)
            if (emoji != null && emoji.range.first == i) {
                flush()
                val url = StickerCatalog.resolveUrl(emoji.groupValues[1], emoji.groupValues[2])
                if (url != null) {
                    out += InlineSpan(
                        text = "\uFFFC",
                        relativeSize = base.relativeSize,
                        link = InlineLink.Sticker(url),
                    )
                } else {
                    buf.append(emoji.value)
                }
                i = emoji.range.last + 1
                continue
            }
            val emojiNum = emojiNumeric.find(raw, i)
            if (emojiNum != null && emojiNum.range.first == i) {
                flush()
                val idx = emojiNum.groupValues[1].toIntOrNull()
                val url = idx?.let { StickerCatalog.resolveNumeric(it) }
                if (url != null) {
                    out += InlineSpan(
                        text = "\uFFFC",
                        relativeSize = base.relativeSize,
                        link = InlineLink.Sticker(url),
                    )
                } else {
                    buf.append(emojiNum.value)
                }
                i = emojiNum.range.last + 1
                continue
            }
            val open = openTag.find(raw, i)
            if (open == null || open.range.first != i) {
                // 孤闭合：标签字丢掉，正文已在前面留下
                val orphan = orphanCloseTag.find(raw, i)
                if (orphan != null && orphan.range.first == i &&
                    orphan.groupValues[1].lowercase() in inlineCloseKeep
                ) {
                    i = orphan.range.last + 1
                    continue
                }
                buf.append(raw[i])
                i++
                continue
            }
            val tag = (open.groupValues[1].ifBlank { open.groupValues[3] }).lowercase()
            val attr = open.groupValues[2].ifBlank { open.groupValues[4] }.trim()
            val afterOpen = open.range.last + 1

            val close = findClose(raw, afterOpen, tag)
            if (close == null) {
                // 无闭合：样式标签吃到段尾；其它开标签留字（不丢）
                if (tag == "color" || tag == "b" || tag == "size" || tag == "font" ||
                    tag == "i" || tag == "u" || tag == "del" || tag == "title"
                ) {
                    flush()
                    val rest = raw.substring(afterOpen)
                    val nextStyle = when (tag) {
                        "b", "title" -> base.copy(bold = true)
                        "i" -> base.copy(italic = true)
                        "u" -> base.copy(underline = true)
                        // 官网 [del] 不继承外层颜色，只留删除线（内层再开 color 仍可上色）
                        "del" -> base.copy(strike = true, colorName = null)
                        "color" -> base.copy(colorName = attr.ifBlank { null })
                        "size" -> base.copy(relativeSize = parseSize(attr, base.relativeSize))
                        else -> base
                    }
                    out += parseInline(rest, nextStyle, attachBase)
                    break
                }
                buf.append(open.value)
                i = afterOpen
                continue
            }
            val inner = raw.substring(afterOpen, close.tagStart)
            flush()
            when (UbbTagPolicy.kind(tag)) {
                UbbTagKind.Peel -> {
                    out += parseInline(inner, base, attachBase)
                }
                UbbTagKind.Unknown -> {
                    out += styledSpan(open.value, base)
                    out += parseInline(inner, base, attachBase)
                    out += styledSpan(raw.substring(close.tagStart, close.afterEnd), base)
                }
                UbbTagKind.Handle -> {
                    if (tag == "attach") {
                        val path = attr.ifBlank { stripTags(inner).trim() }
                        val url = resolveMediaUrl(path, attachBase)
                        if (url != null) {
                            val image = looksLikeImagePath(path)
                            out += InlineSpan(
                                text = if (image) "查看图片" else "查看附件",
                                relativeSize = base.relativeSize,
                                link = InlineLink.Attach(url = url, isImage = image),
                            )
                        } else {
                            out += styledSpan(open.value + inner + "[/attach]", base)
                        }
                    } else if (tag == "pid" && stripTags(inner).trim().equals("Reply", ignoreCase = true)) {
                        val parts = attr.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val sourcePid = parts.firstOrNull().orEmpty()
                        val sourceTid = parts.getOrNull(1)?.takeIf { it.isNotBlank() && it != "0" }
                        out += InlineSpan(
                            text = "查看",
                            bold = base.bold,
                            italic = base.italic,
                            underline = true,
                            strike = base.strike,
                            colorName = null,
                            relativeSize = base.relativeSize,
                            link = InlineLink.ViewReply(
                                sourcePid = sourcePid,
                                sourceTid = sourceTid,
                            ),
                        )
                    } else {
                        val nextStyle = when (tag) {
                            "b", "title" -> base.copy(bold = true)
                            "i" -> base.copy(italic = true)
                            "u" -> base.copy(underline = true)
                            "del" -> base.copy(strike = true, colorName = null)
                            "color" -> base.copy(colorName = attr.ifBlank { null })
                            "size" -> base.copy(relativeSize = parseSize(attr, base.relativeSize))
                            "font" -> base
                            "url" -> {
                                val url = attr.ifBlank { stripTags(inner).trim() }
                                val normalized = normalizeUrl(url)
                                val link = NgaInternalLinks.classifyUrl(url, normalized)
                                // 外层 color 不染链；链内再开 color 会重新写入 colorName
                                base.copy(link = link, underline = true, colorName = null)
                            }
                            "tid" -> {
                                val tid = attr.ifBlank { stripTags(inner).trim() }
                                base.copy(
                                    link = InlineLink.Tid(tid),
                                    underline = true,
                                    colorName = null,
                                )
                            }
                            "pid" -> {
                                val parts = attr.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                                val pid = parts.firstOrNull().orEmpty().ifBlank { stripTags(inner).trim() }
                                val tid = parts.getOrNull(1)
                                val page = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 }
                                base.copy(
                                    link = InlineLink.Pid(tid = tid, pid = pid, page = page),
                                    underline = true,
                                    colorName = null,
                                )
                            }
                            "uid" -> {
                                val uid = attr.ifBlank { stripTags(inner).trim() }
                                val name = stripTags(inner).trim()
                                base.copy(
                                    link = InlineLink.Uid(uid = uid, name = name),
                                    underline = true,
                                    colorName = null,
                                )
                            }
                            "at" -> {
                                val name = attr.ifBlank { stripTags(inner).trim() }
                                base.copy(
                                    link = InlineLink.Uid(uid = "", name = name),
                                    underline = true,
                                    colorName = null,
                                )
                            }
                            "align", "l", "r", "sup", "sub" -> base
                            else -> base
                        }
                        out += parseInline(inner, nextStyle, attachBase)
                    }
                }
            }
            i = close.afterEnd
        }
        flush()
        return separateAdjacentLinks(out.filter { it.text.isNotEmpty() })
    }

    /** 两链紧贴（如 Curse[/url][url]178）中间插空格，避免看成一条。不加括号。 */
    private fun separateAdjacentLinks(spans: List<InlineSpan>): List<InlineSpan> {
        if (spans.size < 2) return spans
        val out = ArrayList<InlineSpan>(spans.size + 2)
        for (i in spans.indices) {
            if (i > 0 && spans[i - 1].link != null && spans[i].link != null) {
                out += InlineSpan(" ")
            }
            out += spans[i]
        }
        return out
    }

    /** `[align=center|left|right]`；无参 `[l]`/`[r]` 分别左/右。 */
    private fun resolveContentAlign(tag: String, attr: String): ContentAlign {
        when (tag.lowercase()) {
            "l" -> return ContentAlign.Left
            "r" -> return ContentAlign.Right
        }
        return when (attr.trim().lowercase()) {
            "center", "middle" -> ContentAlign.Center
            "right" -> ContentAlign.Right
            else -> ContentAlign.Left
        }
    }

    private fun parseSize(raw: String, fallback: Float): Float {
        val t = raw.trim().lowercase()
        if (t.isEmpty()) return fallback
        val pct = Regex("""(\d+(?:\.\d+)?)\s*%""").find(t)
        if (pct != null) {
            val v = pct.groupValues[1].toFloatOrNull() ?: return fallback
            return (v / 100f).coerceIn(0.7f, 2.2f)
        }
        val num = Regex("""(\d+(?:\.\d+)?)""").find(t)?.groupValues?.get(1)?.toFloatOrNull()
        return when {
            num == null -> fallback
            num <= 10f -> (num / 3f).coerceIn(0.7f, 2.2f) // NGA 常用 1–7 档
            else -> (num / 100f).coerceIn(0.7f, 2.2f)
        }
    }

    private fun normalizeUrl(raw: String): String {
        val u = raw.trim()
        if (u.isEmpty()) return u
        return when {
            u.startsWith("http://", true) || u.startsWith("https://", true) -> u
            u.startsWith("//") -> "https:$u"
            u.startsWith("/") -> NgaUrls.BASE.trimEnd('/') + u
            else -> "https://$u"
        }
    }

    private fun stripTags(raw: String): String = genericTagReplace(raw)

    /** 嵌套子块：优先继续解析；过深摊平壳；极深才 stripTags。 */
    private fun parseNestedBlocks(
        inner: String,
        attachBase: String,
        depth: Int,
        listDepth: Int,
    ): List<ContentBlock> {
        if (inner.isEmpty()) return emptyList()
        if (depth >= NEST_HARD_STRIP_DEPTH) {
            val plain = stripTags(inner)
            return if (plain.isBlank()) emptyList() else listOf(ContentBlock.Text(plain))
        }
        return parseBlocks(inner, attachBase, depth + 1, listDepth)
    }

    private val genericTag = Regex("""\[/?[a-zA-Z][\w]*(?:=[^\]]*)?(?:\s[^\]]*)?]""")

    private fun genericTagReplace(raw: String): String = genericTag.replace(raw, "")

    private fun resolveMediaUrl(path: String, attachBase: String): String? =
        NgaUrls.resolveAttachmentUrl(path, attachBase)

    private fun looksLikeImagePath(path: String): Boolean {
        val name = path.substringAfterLast('/').substringBefore('?').lowercase()
        return name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") ||
            name.endsWith(".gif") || name.endsWith(".webp") || name.endsWith(".bmp")
    }

    private data class QuoteSource(
        val pid: String,
        val tid: String?,
        val page: Int?,
    )

    /** 从引用头 `[pid=pid,tid,page]` 取跳转信息。 */
    private fun extractQuoteSource(inner: String): QuoteSource? {
        val m = Regex(
            """\[pid=([^\]]+)]""",
            RegexOption.IGNORE_CASE,
        ).find(inner) ?: return null
        val parts = m.groupValues[1].split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val pid = parts.firstOrNull().orEmpty()
        if (pid.isBlank() || pid == "0") return null
        return QuoteSource(
            pid = pid,
            tid = parts.getOrNull(1)?.takeIf { it.isNotBlank() && it != "0" },
            page = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it > 0 },
        )
    }

    private fun parseTable(
        inner: String,
        attachBase: String,
        depth: Int,
        listDepth: Int,
    ): ContentBlock.Table? {
        val rows = mutableListOf<List<TableCell>>()
        var i = 0
        while (i < inner.length) {
            val open = openTag.find(inner, i) ?: break
            val rawTag = (open.groupValues[1].ifBlank { open.groupValues[3] }).lowercase()
            val tag = normalizeTableTag(rawTag) // [tr10]→tr
            val afterOpen = open.range.last + 1
            if (tag != "tr") {
                i = afterOpen
                continue
            }
            val close = findClose(inner, afterOpen, "tr") ?: break
            val rowInner = inner.substring(afterOpen, close.tagStart)
            val cells = parseTableCells(rowInner, attachBase, depth, listDepth)
            if (cells.isNotEmpty()) rows += cells
            i = close.afterEnd
        }
        if (rows.isEmpty()) return null
        return ContentBlock.Table(rows)
    }

    private fun parseTableCells(
        rowInner: String,
        attachBase: String,
        depth: Int,
        listDepth: Int,
    ): List<TableCell> {
        val cells = mutableListOf<TableCell>()
        var i = 0
        while (i < rowInner.length) {
            val open = openTag.find(rowInner, i) ?: break
            if (open.range.first > i) {
                i = open.range.first
                continue
            }
            val rawTag = (open.groupValues[1].ifBlank { open.groupValues[3] }).lowercase()
            val tag = normalizeTableTag(rawTag) // [td1]→td
            val attr = open.groupValues[2].ifBlank { open.groupValues[4] }.trim()
            val afterOpen = open.range.last + 1
            if (tag != "td" && tag != "th") {
                i = afterOpen
                continue
            }
            val close = findClose(rowInner, afterOpen, tag) ?: break
            val cellInner = rowInner.substring(afterOpen, close.tagStart).trim()
            val child = if (cellInner.isBlank()) {
                emptyList()
            } else {
                parseNestedBlocks(cellInner, attachBase, depth, listDepth)
            }
            cells += TableCell(
                blocks = child.ifEmpty { listOf(ContentBlock.Text(" ")) },
                rowSpan = tableSpanAttr(attr, "rowspan"),
                colSpan = tableSpanAttr(attr, "colspan"),
            )
            i = close.afterEnd
        }
        return cells
    }

    private fun tableSpanAttr(attr: String, name: String): Int {
        if (attr.isBlank()) return 1
        val m = Regex("""(?i)\b$name\s*=\s*(\d+)""").find(attr) ?: return 1
        return m.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
    }

    /** [tr10]/[td1]/[th2] → tr/td/th；闭合仍是 [/tr]/[/td]/[/th]。 */
    private fun normalizeTableTag(tag: String): String {
        for (base in arrayOf("tr", "td", "th")) {
            if (tag == base) return tag
            if (tag.startsWith(base) && tag.length > base.length &&
                tag.drop(base.length).all { it.isDigit() }
            ) {
                return base
            }
        }
        return tag
    }
    /** 从已解析正文里找「回复/引用」指向的源楼（优先引用块，其次「查看」链）。 */
    fun findReplySource(blocks: List<ContentBlock>): ReplySourceRef? {
        fun walk(list: List<ContentBlock>): ReplySourceRef? {
            for (block in list) {
                when (block) {
                    is ContentBlock.Quote -> {
                        val pid = block.sourcePid?.trim().orEmpty()
                        if (pid.isNotBlank() && pid != "0") {
                            return ReplySourceRef(
                                pid = pid,
                                tid = block.sourceTid,
                                page = block.sourcePage,
                            )
                        }
                        walk(block.blocks)?.let { return it }
                    }
                    is ContentBlock.Text -> {
                        for (span in block.spans) {
                            val link = span.link as? InlineLink.ViewReply ?: continue
                            val pid = link.sourcePid.trim()
                            if (pid.isNotBlank() && pid != "0") {
                                return ReplySourceRef(pid = pid, tid = link.sourceTid)
                            }
                        }
                    }
                    is ContentBlock.Aligned -> walk(block.blocks)?.let { return it }
                    is ContentBlock.Collapse -> walk(block.blocks)?.let { return it }
                    is ContentBlock.Headline -> walk(block.blocks)?.let { return it }
                    is ContentBlock.ListBlock -> {
                        for (item in block.items) {
                            walk(item)?.let { return it }
                        }
                    }
                    is ContentBlock.Table -> {
                        for (row in block.rows) {
                            for (cell in row) {
                                walk(cell.blocks)?.let { return it }
                            }
                        }
                    }
                    else -> Unit
                }
            }
            return null
        }
        return walk(blocks)
    }
}
