package com.ngaair.client.data.topic

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 外层 color 包住列表时，列表里的内层 color 必须留下来。
 * 错序 `[color][size]…[/color][/size]` 的字号仍要作用在正文上，闭合标签不能露出。
 */
class NestedColorInListTest {

    @Test
    fun inner_color_survives_outer_color_on_list() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_45375610_crossed_size.ubb"),
        )
        val spans = mutableListOf<InlineSpan>()
        fun collect(list: List<ContentBlock>) {
            list.forEach { b ->
                when (b) {
                    is ContentBlock.Text -> spans += b.spans
                    is ContentBlock.ListBlock -> b.items.forEach { collect(it) }
                    is ContentBlock.Quote -> collect(b.blocks)
                    else -> Unit
                }
            }
        }
        collect(blocks)
        fun colored(needle: String, color: String) = spans.any {
            it.text.contains(needle) && it.colorName.equals(color, ignoreCase = true)
        }
        assertTrue(
            "body should stay royalblue, got=${spans.map { "${it.text}/${it.colorName}" }}",
            colored("这个伤害战斗字体", "royalblue"),
        )
        assertTrue(
            "inner purple missing, got=${spans.map { "${it.text}/${it.colorName}" }}",
            colored("需要Anyfont插件支持", "purple"),
        )
        assertTrue(colored("如果不喜欢", "purple"))
        assertTrue(colored("请直接忽略这个插件", "purple"))
        assertTrue(
            "crossed size should still enlarge the sentence",
            spans.any { it.text.contains("选用地图内嵌的隶书字体") && it.relativeSize > 1.05f },
        )
    }
}
