package com.ngaair.client.ui.topic

import com.ngaair.client.data.topic.ContentBlock
import com.ngaair.client.data.topic.TableCell

/**
 * 表格版式决策与网格展开（与 [PostContentViews] 共用，单测可直接断言）。
 *
 * - 版头类短表（≤2 行、多列 / rowspan）：按列合并后纵向叠卡片
 * - 多行数据表（即使分类列有 rowspan）：走网格，并补齐 rowspan 占位以对齐列
 */
internal object PostContentTable {

    /** 网格一格：cell 非空为单元格起点；null 为上层 rowspan 占住的空位。 */
    data class GridSlot(
        val cell: TableCell?,
        val colSpan: Int = 1,
    )

    fun shouldStackAsSections(block: ContentBlock.Table): Boolean {
        val maxCols = block.rows.maxOfOrNull { it.size } ?: 0
        val hasRowSpan = block.rows.any { row -> row.any { it.rowSpan > 1 } }
        // 仅短表按列叠（版头）；多行数据表即使有 rowspan 也走网格
        return (block.rows.size == 1 && maxCols >= 2) ||
            (block.rows.size <= 2 && (hasRowSpan || maxCols >= 4))
    }

    /**
     * 宽表/版头：按列合并后整宽卡片纵向排列。
     * 同列上下格合并，尊重 rowspan/colspan 占位。
     */
    fun columnSections(block: ContentBlock.Table): List<List<ContentBlock>> {
        val rows = block.rows
        if (rows.isEmpty()) return emptyList()
        if (rows.size == 1) {
            return rows.first().map { it.blocks }
        }

        data class Placed(
            val blocks: List<ContentBlock>,
            val row: Int,
            val col: Int,
        )

        val occupied = Array(rows.size) { mutableSetOf<Int>() }
        val placed = mutableListOf<Placed>()
        var maxCol = 0
        for (ri in rows.indices) {
            var ci = 0
            for (cell in rows[ri]) {
                while (ci in occupied[ri]) ci++
                val rs = cell.rowSpan.coerceAtLeast(1)
                val cs = cell.colSpan.coerceAtLeast(1)
                placed += Placed(cell.blocks, ri, ci)
                for (r in ri until (ri + rs).coerceAtMost(rows.size)) {
                    for (c in ci until ci + cs) {
                        occupied[r].add(c)
                        maxCol = maxOf(maxCol, c + 1)
                    }
                }
                ci += cs
            }
        }
        return (0 until maxCol).map { col ->
            placed.filter { it.col == col }
                .sortedBy { it.row }
                .flatMap { it.blocks }
        }
    }

    /**
     * 多行表网格：每行补齐到 maxCol，rowspan 覆盖格用 null 占位，保证列对齐。
     */
    fun gridRows(block: ContentBlock.Table): List<List<GridSlot>> {
        val rows = block.rows
        if (rows.isEmpty()) return emptyList()

        data class Placement(val cell: TableCell, val row: Int, val col: Int)

        val occupied = Array(rows.size) { mutableSetOf<Int>() }
        val placements = mutableListOf<Placement>()
        var maxCol = 0
        for (ri in rows.indices) {
            var ci = 0
            for (cell in rows[ri]) {
                while (ci in occupied[ri]) ci++
                val rs = cell.rowSpan.coerceAtLeast(1)
                val cs = cell.colSpan.coerceAtLeast(1)
                placements += Placement(cell, ri, ci)
                for (r in ri until (ri + rs).coerceAtMost(rows.size)) {
                    for (c in ci until ci + cs) {
                        occupied[r].add(c)
                        maxCol = maxOf(maxCol, c + 1)
                    }
                }
                ci += cs
            }
        }
        if (maxCol == 0) return emptyList()

        val origin = Array(rows.size) { arrayOfNulls<TableCell>(maxCol) }
        for (p in placements) {
            origin[p.row][p.col] = p.cell
        }

        return rows.indices.map { ri ->
            val slots = mutableListOf<GridSlot>()
            var c = 0
            while (c < maxCol) {
                val cell = origin[ri][c]
                if (cell != null) {
                    val cs = cell.colSpan.coerceAtLeast(1)
                    slots += GridSlot(cell, cs)
                    c += cs
                } else {
                    slots += GridSlot(null, 1)
                    c++
                }
            }
            slots
        }
    }
}
