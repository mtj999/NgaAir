package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ===/======：纯等号行丢掉；`===标题===` → 加粗小标题且不露等号。 */
class HrEqualsParseTest {

    @Test
    fun six_equals_line_dropped_not_shown() {
        val blocks = PostContentParser.parse(
            """
            [color=crimson]下面的CVar可以直接拷贝使用[/color]

            ======

            [b]/run SetCVar("nameplateMotion", 1)[/b]
            """.trimIndent(),
        )
        assertFalse(blocks.any { it is ContentBlock.Divider })
        val plain = blocks.filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertFalse("literal ====== leaked: $plain", plain.contains("======"))
        assertTrue(plain.contains("CVar"))
        assertTrue(plain.contains("nameplateMotion"))
    }

    @Test
    fun titled_equals_keeps_title_strips_markers() {
        val blocks = PostContentParser.parse("===其他===\n正文")
        assertFalse(blocks.any { it is ContentBlock.Divider })
        assertTrue(blocks.any { it is ContentBlock.Headline })
        val plain = PostContentCorpus.flatten(blocks)
        assertFalse(plain.contains("==="))
        assertTrue(plain.contains("其他"))
        assertTrue(plain.contains("正文"))
    }

    @Test
    fun wrapped_core_file_title() {
        val blocks = PostContentParser.parse("======Core 文件======")
        assertTrue(blocks.any { it is ContentBlock.Headline })
        assertEquals("Core 文件", PostContentCorpus.flatten(blocks).trim())
    }

    @Test
    fun multiple_hr_lines_all_dropped() {
        val blocks = PostContentParser.parse("上\n======\n中\n======\n下")
        assertEquals(0, blocks.count { it is ContentBlock.Divider })
        val plain = blocks.filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertFalse(plain.contains("======"))
        assertTrue(plain.contains("上") && plain.contains("中") && plain.contains("下"))
    }

    @Test
    fun empty_h_tag_skipped() {
        val blocks = PostContentParser.parse("上[h][/h]下")
        assertFalse(blocks.any { it is ContentBlock.Divider })
        assertFalse(blocks.any { it is ContentBlock.Headline })
    }

    @Test
    fun long_equals_line_does_not_leak_single_equals() {
        val plain = PostContentCorpus.flatten(
            PostContentParser.parse("上\n======================================\nTinyInspect2026.10.24"),
        )
        assertFalse("leaked equals in: $plain", plain.contains("="))
        assertTrue(plain.contains("TinyInspect2026.10.24"))
    }

    @Test
    fun style_wrapped_equals_line_dropped() {
        val plain = PostContentCorpus.flatten(
            PostContentParser.parse("[u]======[/u]\n下载：\n[url=https://example.com]某易DD平台[/url]\n======"),
        )
        assertFalse("literal equals leaked: $plain", plain.contains("="))
        assertFalse(blocksHasDivider(PostContentParser.parse("[u]======[/u]\n下载")))
        assertTrue(plain.contains("下载"))
        assertTrue(plain.contains("某易DD平台"))
    }

    @Test
    fun style_wrapped_equals_title_keeps_title_strips_markers() {
        // [b]======标题======[/b]：剥等号进 Headline，不半截漏尾等号
        val plain = PostContentCorpus.flatten(
            PostContentParser.parse("[b]======已更新适配无限服~======[/b]\n正文"),
        )
        assertFalse("literal equals leaked: $plain", plain.contains("="))
        assertTrue(plain.contains("已更新适配无限服~"))
        assertTrue(plain.contains("正文"))
        assertTrue(
            PostContentParser.parse("[b]======已更新适配无限服~======[/b]")
                .any { it is ContentBlock.Headline },
        )
    }

    @Test
    fun date_equals_becomes_bold_headline_no_markers() {
        val blocks = PostContentParser.parse(
            "===2025-04-01 19:02===\n增加插件版\n===========================\n===2025-11-11 17:12===\n11.2.5之后",
        )
        assertTrue(blocks.any { it is ContentBlock.Headline })
        val plain = PostContentCorpus.flatten(blocks)
        assertFalse("equals markers leaked: $plain", plain.contains("==="))
        assertTrue(plain.contains("2025-04-01 19:02"))
        assertTrue(plain.contains("2025-11-11 17:12"))
        assertTrue(plain.contains("增加插件版"))
        fun boldDates(list: List<ContentBlock>): Boolean =
            list.any { b ->
                when (b) {
                    is ContentBlock.Headline ->
                        b.blocks.filterIsInstance<ContentBlock.Text>()
                            .flatMap { it.spans }
                            .any { it.text.contains("2025-") && it.bold }
                    else -> false
                }
            }
        assertTrue("dates should be bold headlines", boldDates(blocks))
    }

    private fun blocksHasDivider(blocks: List<ContentBlock>): Boolean =
        blocks.any { it is ContentBlock.Divider }
}
