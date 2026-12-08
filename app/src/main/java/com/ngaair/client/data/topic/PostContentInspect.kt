package com.ngaair.client.data.topic

/**
 * 正文排查 / 语料共用：扁平可见字、块形状、raw 标签清单。
 * dump（[FloorRawDebugStore]）与单测共用，避免两套逻辑。
 */
object PostContentInspect {

    data class TagSeen(
        val name: String,
        val kind: UbbTagKind,
    )

    /** 解析后扁平可见字（表情 → `[sticker]`，图/视频等占位）。 */
    fun flatten(blocks: List<ContentBlock>): String = buildString {
        fun walk(list: List<ContentBlock>) {
            for (b in list) {
                when (b) {
                    is ContentBlock.Text -> {
                        for (span in b.spans) {
                            if (span.link is InlineLink.Sticker) append("[sticker]")
                            else append(span.text)
                        }
                    }
                    is ContentBlock.Code -> append(b.text)
                    is ContentBlock.Quote -> walk(b.blocks)
                    is ContentBlock.Collapse -> {
                        append(b.title)
                        walk(b.blocks)
                    }
                    is ContentBlock.Aligned -> walk(b.blocks)
                    is ContentBlock.Headline -> walk(b.blocks)
                    is ContentBlock.ListBlock -> b.items.forEach { walk(it) }
                    is ContentBlock.Table -> {
                        for (row in b.rows) {
                            for (cell in row) walk(cell.blocks)
                        }
                    }
                    is ContentBlock.Image -> append("[img]")
                    is ContentBlock.Video -> append("[video]")
                    is ContentBlock.Sticker -> append("[sticker]")
                    is ContentBlock.Divider -> append("[hr]")
                    is ContentBlock.Attachments -> append("[attachs]")
                }
            }
        }
        walk(blocks)
    }

    /** 块类型指纹（不含正文）。 */
    fun shape(blocks: List<ContentBlock>): String = buildString {
        fun walk(list: List<ContentBlock>) {
            list.forEachIndexed { index, b ->
                if (index > 0) append(',')
                when (b) {
                    is ContentBlock.Text -> append("Text")
                    is ContentBlock.Quote -> {
                        append("Quote(")
                        walk(b.blocks)
                        append(')')
                    }
                    is ContentBlock.Collapse -> {
                        append("Collapse(")
                        walk(b.blocks)
                        append(')')
                    }
                    is ContentBlock.Aligned -> {
                        append("Aligned(")
                        walk(b.blocks)
                        append(')')
                    }
                    is ContentBlock.Headline -> {
                        append("Headline(")
                        walk(b.blocks)
                        append(')')
                    }
                    is ContentBlock.ListBlock -> {
                        append("List")
                        if (b.ordered) append('1')
                        append('(')
                        b.items.forEachIndexed { i, item ->
                            if (i > 0) append('|')
                            walk(item)
                        }
                        append(')')
                    }
                    is ContentBlock.Table -> {
                        append("Table(")
                        b.rows.forEachIndexed { ri, row ->
                            if (ri > 0) append(';')
                            row.forEachIndexed { ci, cell ->
                                if (ci > 0) append('+')
                                walk(cell.blocks)
                            }
                        }
                        append(')')
                    }
                    is ContentBlock.Image -> append("Image")
                    is ContentBlock.Video -> append("Video")
                    is ContentBlock.Sticker -> append("Sticker")
                    is ContentBlock.Divider -> append("Divider")
                    is ContentBlock.Code -> append("Code")
                    is ContentBlock.Attachments -> append("Attachments")
                }
            }
        }
        walk(blocks)
    }

    private val tagNameInRaw = Regex("""\[/?([a-zA-Z][\w]*)""")

    /** raw 里出现过的标签名去重，并标 Handle / Peel / Unknown。 */
    fun listTags(raw: String): List<TagSeen> {
        if (raw.isEmpty()) return emptyList()
        val names = linkedSetOf<String>()
        tagNameInRaw.findAll(raw).forEach { m ->
            names += m.groupValues[1].lowercase()
        }
        return names.map { TagSeen(it, UbbTagPolicy.kind(it)) }
            .sortedWith(compareBy({ it.kind.ordinal }, { it.name }))
    }

    fun formatTagsSeen(raw: String): String {
        val tags = listTags(raw)
        if (tags.isEmpty()) return "(none)"
        return tags.joinToString("\n") { "${it.name}=${it.kind.name}" }
    }
}
