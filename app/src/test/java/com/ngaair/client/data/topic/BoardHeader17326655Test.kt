package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** tid=17326655：外层 [randomblock] + 多层 rowspan 版头表。 */
class BoardHeader17326655Test {

    @Test
    fun randomblock_unwraps_to_table() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_17326655_board_header.ubb"),
        )
        val plain = PostContentCorpus.flatten(blocks)
        assertFalse(plain.contains("[/td]", ignoreCase = true))
        assertFalse(plain.contains("[table]", ignoreCase = true))
        val table = blocks.filterIsInstance<ContentBlock.Table>().single()
        assertEquals(3, table.rows.size)
        assertEquals(5, table.rows[0].size)
        assertEquals(3, table.rows[0][2].rowSpan)
        assertTrue(plain.contains("天涯旅店"))
        assertTrue(plain.contains("萌新休闲"))
        assertTrue(plain.contains("攻略指引"))
        assertTrue(plain.contains("版块指南"))
        assertTrue(plain.contains("版主提示"))
        assertTrue(plain.contains("通用版规"))
    }
}
