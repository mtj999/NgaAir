package com.ngaair.client.data.topic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 外层 [color] 包住 [url] 时，链接不继承色名；[url] 内的 [color] 仍保留。
 */
class OuterColorUrlTest {

    @Test
    fun outer_color_does_not_dye_url() {
        val spans = collectSpans(
            PostContentParser.parse(PostContentCorpus.loadUbb("outer_color_url.ubb")),
        )
        val label = spans.filter { it.text.contains("WLK版本DEX插件") }
        assertTrue(
            "label should be red, got=${spans.map { "${it.text}/${it.colorName}/${it.link}" }}",
            label.any { it.colorName.equals("red", ignoreCase = true) },
        )
        val outerLink = spans.filter {
            it.link is InlineLink.Url && it.text.contains("lanzoul.com", ignoreCase = true)
        }
        assertTrue("missing outer url span", outerLink.isNotEmpty())
        assertFalse(
            "outer url must not inherit red, got=${outerLink.map { "${it.text}/${it.colorName}" }}",
            outerLink.any { !it.colorName.isNullOrBlank() },
        )
    }

    @Test
    fun color_inside_url_keeps_color() {
        val spans = collectSpans(
            PostContentParser.parse(PostContentCorpus.loadUbb("outer_color_url.ubb")),
        )
        val greenLink = spans.filter {
            it.text.contains("21MB主字体") && it.link != null
        }
        assertTrue("missing green link text", greenLink.isNotEmpty())
        assertTrue(
            "url-inner color must stay limegreen, got=${greenLink.map { "${it.text}/${it.colorName}" }}",
            greenLink.any { it.colorName.equals("limegreen", ignoreCase = true) },
        )
    }

    private fun collectSpans(blocks: List<ContentBlock>): List<InlineSpan> {
        val out = mutableListOf<InlineSpan>()
        fun walk(list: List<ContentBlock>) {
            for (b in list) {
                when (b) {
                    is ContentBlock.Text -> out += b.spans
                    is ContentBlock.Quote -> walk(b.blocks)
                    is ContentBlock.Aligned -> walk(b.blocks)
                    is ContentBlock.Collapse -> walk(b.blocks)
                    is ContentBlock.Headline -> walk(b.blocks)
                    is ContentBlock.ListBlock -> b.items.forEach { walk(it) }
                    is ContentBlock.Table -> b.rows.forEach { row ->
                        row.forEach { cell -> walk(cell.blocks) }
                    }
                    else -> Unit
                }
            }
        }
        walk(blocks)
        return out
    }
}
