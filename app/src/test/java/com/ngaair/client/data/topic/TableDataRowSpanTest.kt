package com.ngaair.client.data.topic

import com.ngaair.client.ui.topic.PostContentTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * tid=46039513：多行插件表，分类列 rowspan。
 * 旧逻辑 hasRowSpan 一律按列叠 → 界面只剩「分类/UI/地图…」；应走 4 列网格。
 */
class TableDataRowSpanTest {

    @Test
    fun plugin_table_uses_grid_not_column_stack() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_46039513_plugin_table.ubb"),
        )
        val table = blocks.filterIsInstance<ContentBlock.Table>().single()
        assertTrue(table.rows.size > 2)
        assertTrue(table.rows.any { row -> row.any { it.rowSpan > 1 } })
        assertFalse(
            "data table must not stack as column sections",
            PostContentTable.shouldStackAsSections(table),
        )
        val grid = PostContentTable.gridRows(table)
        assertEquals(table.rows.size, grid.size)
        assertTrue(grid.all { it.sumOf { slot -> slot.colSpan } == 4 })
        val plain = PostContentCorpus.flatten(blocks)
        assertTrue(plain.contains("NDui"))
        assertTrue(plain.contains("已更新最新"))
        assertTrue(plain.contains("可以称为最强单体插件"))
        assertTrue(plain.contains("HandyNotes"))
        assertTrue(plain.contains("地图标记"))
    }

    @Test
    fun rowspan_placeholder_keeps_four_columns() {
        val table = PostContentParser.parse(
            """
            [table]
            [tr][td]分类[/td][td]名称[/td][td]状态[/td][td]说明[/td][/tr]
            [tr][td rowspan=2]UI[/td][td]A[/td][td]新[/td][td]甲[/td][/tr]
            [tr][td]B[/td][td]新[/td][td]乙[/td][/tr]
            [/table]
            """.trimIndent(),
        ).filterIsInstance<ContentBlock.Table>().single()
        assertFalse(PostContentTable.shouldStackAsSections(table))
        val grid = PostContentTable.gridRows(table)
        assertEquals(3, grid.size)
        // 第二行：UI 起点 + 三格；第三行：UI 占位空 + 三格
        assertEquals(4, grid[1].size)
        assertEquals("UI", PostContentCorpus.flatten(grid[1][0].cell!!.blocks))
        assertEquals(null, grid[2][0].cell)
        assertEquals("B", PostContentCorpus.flatten(grid[2][1].cell!!.blocks))
    }
}
