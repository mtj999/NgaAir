package com.ngaair.client.data.topic

import org.junit.Assert.assertTrue
import org.junit.Test

class PostStyleParseProbeTest {
    @Test
    fun probe_list_color_bold() {
        val raw = """
            [quote][list][*]游戏内输入[size=150%][b][color=red]/ndui[/color][/b][/size]可以
            [*]提问前[size=150%][b][color=red]先排查自己装的额外插件[/color][/b][/size]
            [*][b]所有回复都会看过[/b]
            [*][b][color=red]插件仅在主贴提供的地址[/color][/b]
            [/list][/quote]
            [h][b][size=150%][color=red]提问模板[/color][/size][/b][/h]
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val allSpans = mutableListOf<InlineSpan>()
        fun collect(b: ContentBlock) {
            when (b) {
                is ContentBlock.Text -> allSpans += b.spans
                is ContentBlock.Quote -> b.blocks.forEach(::collect)
                is ContentBlock.Headline -> b.blocks.forEach(::collect)
                is ContentBlock.ListBlock -> b.items.forEach { it.forEach(::collect) }
                is ContentBlock.Collapse -> b.blocks.forEach(::collect)
                else -> Unit
            }
        }
        blocks.forEach(::collect)
        assertTrue(
            "need red spans, got=${allSpans.map { "${it.text}/${it.colorName}/${it.bold}" }}",
            allSpans.any { it.colorName.equals("red", ignoreCase = true) },
        )
        assertTrue(
            "need bold spans, got=${allSpans.map { "${it.text}/${it.bold}" }}",
            allSpans.any { it.bold },
        )
        assertTrue(
            "headline 提问模板 should keep red",
            allSpans.any {
                it.text.contains("提问模板") && it.colorName.equals("red", ignoreCase = true)
            },
        )
    }
}
