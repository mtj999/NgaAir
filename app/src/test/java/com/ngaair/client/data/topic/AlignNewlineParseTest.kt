package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** align 居中；br↔\n 必须 1:1，禁止补、禁止压。 */
class AlignNewlineParseTest {

    @Test
    fun align_center_keeps_aligned_block() {
        val blocks = PostContentParser.parse(
            "[align=center][color=blue]看一眼下面的红字[/color][/align]",
        )
        val aligned = blocks.filterIsInstance<ContentBlock.Aligned>().single()
        assertEquals(ContentAlign.Center, aligned.align)
        val plain = aligned.blocks.filterIsInstance<ContentBlock.Text>()
            .joinToString("") { it.text }
        assertTrue(plain.contains("看一眼下面的红字"))
    }

    @Test
    fun br_maps_one_to_one_never_double_or_collapse() {
        val plain = PostContentParser.parse("a<br/>b<br/><br/>c")
            .filterIsInstance<ContentBlock.Text>()
            .joinToString("") { it.text }
        assertEquals("a\nb\n\nc", plain)
    }

    @Test
    fun br_plus_literal_newline_still_one_newline() {
        // 源 HTML 常见 <br/>\n，不能收成 \n\n
        val plain = PostContentParser.parse("line1<br/>\nline2<br/>\nline3")
            .filterIsInstance<ContentBlock.Text>()
            .joinToString("") { it.text }
        assertEquals("line1\nline2\nline3", plain)
    }

    @Test
    fun br_nl_br_is_exactly_two_newlines() {
        val plain = PostContentParser.parse("a<br/>\n<br/>b")
            .filterIsInstance<ContentBlock.Text>()
            .joinToString("") { it.text }
        assertEquals("a\n\nb", plain)
    }

    @Test
    fun blank_before_list_one_gap_enough() {
        // 网页两换行；本 App ≥2 只垫一块 \n\n（Views→一行空）
        val blocks = PostContentParser.parse(
            "修复\n\n\n[list][*]一项[/list]",
        )
        assertEquals("修复", blocks.filterIsInstance<ContentBlock.Text>().first().text)
        val gaps = blocks.filterIsInstance<ContentBlock.Text>().filter { it.text.all { c -> c == '\n' } }
        assertEquals(listOf("\n\n"), gaps.map { it.text })
        assertTrue(blocks.any { it is ContentBlock.ListBlock })
    }

    @Test
    fun blank_after_collapse_before_text_one_gap() {
        val blocks = PostContentParser.parse(
            "[collapse=标题]内[/collapse]\n\n如果有错误",
        )
        assertTrue(blocks.any { it is ContentBlock.Collapse })
        assertTrue(blocks.any { b -> b is ContentBlock.Text && b.text == "\n\n" })
        assertTrue(blocks.any { b -> b is ContentBlock.Text && b.text.contains("如果有错误") })
    }

    @Test
    fun newlines_between_structural_blocks_discarded() {
        // collapse/quote/align 之间的纯 \n\n 网页会折叠，不能垫成双倍空行
        val blocks = PostContentParser.parse(
            "[collapse=t]x[/collapse]\n\n[quote]y[/quote]",
        )
        assertTrue(blocks.any { it is ContentBlock.Collapse })
        assertTrue(blocks.any { it is ContentBlock.Quote })
        assertTrue(
            "structural gap must be empty, got=${blocks.map { (it as? ContentBlock.Text)?.text ?: it::class.simpleName }}",
            blocks.none { b -> b is ContentBlock.Text && b.text.isNotEmpty() && b.text.all { it == '\n' } },
        )
    }

    @Test
    fun blank_between_aligned_discarded_like_web() {
        val blocks = PostContentParser.parse(
            "[align=center]a[/align]\n\n[align=center]b[/align]",
        )
        assertEquals(2, blocks.filterIsInstance<ContentBlock.Aligned>().size)
        assertTrue(
            blocks.none { b -> b is ContentBlock.Text && b.text.all { it == '\n' } },
        )
    }

    @Test
    fun color_and_url_stay_one_text_block() {
        val blocks = PostContentParser.parse(
            "[color=red]HTIP[/color] [url=https://example.com/x]HTip(1)[/url]",
        )
        val texts = blocks.filterIsInstance<ContentBlock.Text>()
        assertEquals("should be single text block, got=${blocks.map { it::class.simpleName }}", 1, texts.size)
        assertTrue(texts.single().text.contains("HTIP"))
        assertTrue(texts.single().text.contains("HTip(1)"))
        assertTrue(texts.single().spans.any { it.link is InlineLink.Url })
    }

    @Test
    fun br_with_attributes_becomes_one_newline_each() {
        val plain = PostContentParser.parse(
            "上一段<br class='clear'/>下一段<br clear=\"all\">尾",
        ).filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertEquals("上一段\n下一段\n尾", plain)
    }

    @Test
    fun l_and_r_tags_map_align() {
        val left = PostContentParser.parse("[l]左[/l]").filterIsInstance<ContentBlock.Aligned>().single()
        val right = PostContentParser.parse("[r]右[/r]").filterIsInstance<ContentBlock.Aligned>().single()
        assertEquals(ContentAlign.Left, left.align)
        assertEquals(ContentAlign.Right, right.align)
    }
}
