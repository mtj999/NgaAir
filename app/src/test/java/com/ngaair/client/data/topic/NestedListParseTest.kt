package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test


/** 嵌套 [list]：不得把 [/list] 漏进正文。 */
class NestedListParseTest {

    @Test
    fun nested_list_does_not_leak_close_tag() {
        val raw = """
            [list]
            常用的Lua文件
            [list]
            [*]ShestakUI\Config\Settings.lua
            [*]ShestakUI\Config\Fonts.lua
            注：说明
            [/list][/list]
            ===插件列表===
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val plain = flattenText(blocks)
        assertFalse("leaked [/list] in: $plain", plain.contains("[/list]", ignoreCase = true))
        assertFalse("leaked [list] in: $plain", plain.contains("[list]", ignoreCase = true))
        assertTrue(plain.contains("常用的Lua文件"))
        assertTrue(plain.contains("Settings.lua"))
        assertTrue(plain.contains("插件列表"))
        assertTrue(blocks.any { it is ContentBlock.ListBlock })
    }

    @Test
    fun nested_list_inside_star_item() {
        val raw = """
            [list]
            [*]ShestakUI
            [list]
            [*]一些小修改
            [/list][/list]
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val plain = flattenText(blocks)
        assertFalse(plain.contains("[/list]", ignoreCase = true))
        assertTrue(plain.contains("ShestakUI"))
        assertTrue(plain.contains("一些小修改"))
        val outer = blocks.filterIsInstance<ContentBlock.ListBlock>().first()
        assertTrue(
            "outer item should contain nested list, got=${outer.items}",
            outer.items.any { item -> item.any { it is ContentBlock.ListBlock } },
        )
    }

    @Test
    fun nested_unordered_inside_ordered_is_hollow_depth() {
        val raw = """
            [list=1]
            [*]打开
            [list]
            [*]开始：即WA触发时显示的动画
            [/list]
            [/list]
        """.trimIndent()
        val outer = PostContentParser.parse(raw).filterIsInstance<ContentBlock.ListBlock>().single()
        assertTrue(outer.ordered)
        assertEquals(0, outer.markerDepth)
        val inner = outer.items.flatMap { it }.filterIsInstance<ContentBlock.ListBlock>().single()
        assertFalse(inner.ordered)
        assertEquals(1, inner.markerDepth)
    }

    @Test
    fun flat_list_still_splits_stars() {
        val blocks = PostContentParser.parse("[list][*]甲[*]乙[/list]")
        val list = blocks.filterIsInstance<ContentBlock.ListBlock>().single()
        assertEquals(2, list.items.size)
    }

    private fun flattenText(blocks: List<ContentBlock>): String = buildString {
        fun walk(list: List<ContentBlock>) {
            for (b in list) {
                when (b) {
                    is ContentBlock.Text -> append(b.text)
                    is ContentBlock.ListBlock -> b.items.forEach { walk(it) }
                    is ContentBlock.Quote -> walk(b.blocks)
                    is ContentBlock.Collapse -> walk(b.blocks)
                    is ContentBlock.Aligned -> walk(b.blocks)
                    is ContentBlock.Headline -> walk(b.blocks)
                    else -> Unit
                }
            }
        }
        walk(blocks)
    }
}
