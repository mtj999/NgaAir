package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NGA 表格数字后缀：`[tr10]…[/tr]`、`[td1]…[/td]`。
 * tid=36465807 瘤根：第一行是 [tr10]，被漏掉只剩声音效果行。
 */
class TableTdWidthParseTest {

    @Test
    fun tr10_keeps_first_row_hanyhua() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_36465807_table_tr10.ubb"),
        )
        val table = blocks.filterIsInstance<ContentBlock.Table>().single()
        assertEquals(3, table.rows.size)
        val plain = PostContentCorpus.flatten(blocks)
        assertTrue(plain, plain.contains("喊话效果"))
        assertTrue(plain.contains("标记+名字+光环剩余时间"))
        assertTrue(plain.contains("声音效果"))
        assertTrue(plain.contains("倒数321"))
        assertTrue(plain.contains("位子(左中右)+ 光环剩余时间"))
    }

    @Test
    fun td1_still_works() {
        val table = PostContentParser.parse(
            "[table][tr][td1]甲[/td][td1]乙[/td][/tr][/table]",
        ).filterIsInstance<ContentBlock.Table>().single()
        assertEquals(1, table.rows.size)
        assertEquals(2, table.rows[0].size)
    }
}
