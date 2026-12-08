package com.ngaair.client.data.topic

import org.junit.Assert.assertTrue
import org.junit.Test

/** 外层 quote 包住「更新历史」折叠时，内层颜色/加粗/删除线不得被 depth stripTags 剥光。 */
class CollapseHistoryNestProbeTest {
    @Test
    fun nested_history_keeps_color_bold_strike() {
        val raw = PostContentCorpus.loadUbb("tid_43009225_collapse_history.ubb")
        val blocks = PostContentParser.parse(raw)
        val hist = findCollapse(blocks, "更新历史")
        assertTrue("missing 更新历史 collapse", hist != null)
        val spans = collectSpans(hist!!.blocks)
        assertTrue(
            "crimson missing: ${spanSummary(spans)}",
            spans.any { it.colorName.equals("crimson", ignoreCase = true) },
        )
        assertTrue(
            "royalblue missing",
            spans.any { it.colorName.equals("royalblue", ignoreCase = true) },
        )
        assertTrue("strike missing", spans.any { it.strike })
        // [del] 在 [color] 内：删除线保留，不继承外层颜色
        assertTrue(
            "del should clear outer color",
            spans.any {
                it.strike && it.text.contains("支持怀旧服") && it.colorName.isNullOrBlank()
            },
        )
        assertTrue(
            "bold 巫妖 missing",
            spans.any { it.bold && it.strike && it.text.contains("巫妖王之怒") },
        )
        assertTrue(
            "path bold+italic missing",
            spans.any {
                it.text.contains("G:\\Program Files") && it.bold && it.italic
            },
        )
    }

    private fun findCollapse(list: List<ContentBlock>, titlePart: String): ContentBlock.Collapse? {
        list.forEach { b ->
            when (b) {
                is ContentBlock.Collapse -> {
                    if (b.title.contains(titlePart)) return b
                    findCollapse(b.blocks, titlePart)?.let { return it }
                }
                is ContentBlock.Quote -> findCollapse(b.blocks, titlePart)?.let { return it }
                is ContentBlock.Aligned -> findCollapse(b.blocks, titlePart)?.let { return it }
                is ContentBlock.ListBlock ->
                    b.items.forEach { findCollapse(it, titlePart)?.let { x -> return x } }
                else -> Unit
            }
        }
        return null
    }

    private fun collectSpans(list: List<ContentBlock>): List<InlineSpan> {
        val out = mutableListOf<InlineSpan>()
        fun walk(blocks: List<ContentBlock>) {
            blocks.forEach { b ->
                when (b) {
                    is ContentBlock.Text -> out += b.spans
                    is ContentBlock.Quote -> walk(b.blocks)
                    is ContentBlock.Collapse -> walk(b.blocks)
                    is ContentBlock.Headline -> walk(b.blocks)
                    is ContentBlock.Aligned -> walk(b.blocks)
                    is ContentBlock.ListBlock -> b.items.forEach { walk(it) }
                    else -> Unit
                }
            }
        }
        walk(list)
        return out
    }

    private fun spanSummary(spans: List<InlineSpan>): String =
        spans.filter { it.text.isNotBlank() }.take(8).joinToString(" | ") {
            "c=${it.colorName},b=${it.bold},s=${it.strike}:${it.text.take(20)}"
        }
}
