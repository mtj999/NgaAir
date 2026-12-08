package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** tid=28780037 版头：中间列 rowspan=2，应按 5 列合并而非拆散表头/正文。 */
class BoardHeaderRowSpanTest {

    @Test
    fun parses_five_columns_with_center_rowspan() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_28780037_board_header.ubb"),
        )
        val table = blocks.filterIsInstance<ContentBlock.Table>().single()
        assertEquals(2, table.rows.size)
        assertEquals(5, table.rows[0].size)
        assertEquals(4, table.rows[1].size)
        assertEquals(2, table.rows[0][2].rowSpan)
    }

    @Test
    fun column_merge_keeps_header_with_body() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_28780037_board_header.ubb"),
        )
        val table = blocks.filterIsInstance<ContentBlock.Table>().single()
        val sections = com.ngaair.client.ui.topic.PostContentTable.columnSections(table)
        assertEquals(5, sections.size)
        val plain = sections.map { PostContentCorpus.flatten(it) }
        assertTrue(plain[0], plain[0].contains("本版公告") && plain[0].contains("请尊重作者版权"))
        assertTrue(plain[1], plain[1].contains("基础教程") && plain[1].contains("插件知识普及"))
        assertTrue(plain[2], plain[2].contains("nGay's UI club") && plain[2].contains("通用版规"))
        assertTrue(plain[3], plain[3].contains("版务相关") && plain[3].contains("超时编辑"))
        assertTrue(plain[4], plain[4].contains("常用链接") && plain[4].contains("排版手册"))
        assertTrue(com.ngaair.client.ui.topic.PostContentTable.shouldStackAsSections(table))
    }
}
