package com.ngaair.client.data.topic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** tid=18364317：`[size][h]…[/h][/size]` 不得漏 [/size]，标题须加粗。 */
class SizeWrapHeadlineTest {

    @Test
    fun size_wrapping_headline_keeps_bold_and_no_tag_leak() {
        val blocks = PostContentParser.parse("[size=130%][h]其他插件[/h][/size]")
        val plain = buildString {
            fun walk(list: List<ContentBlock>) {
                list.forEach { b ->
                    when (b) {
                        is ContentBlock.Text -> append(b.text)
                        is ContentBlock.Headline -> walk(b.blocks)
                        is ContentBlock.Quote -> walk(b.blocks)
                        else -> Unit
                    }
                }
            }
            walk(blocks)
        }
        assertFalse("leaked tag in: $plain", plain.contains("[/size]", ignoreCase = true))
        assertFalse(plain.contains("[size", ignoreCase = true))
        assertTrue(blocks.any { it is ContentBlock.Headline })
        val spans = mutableListOf<InlineSpan>()
        fun collect(list: List<ContentBlock>) {
            list.forEach { b ->
                when (b) {
                    is ContentBlock.Text -> spans += b.spans
                    is ContentBlock.Headline -> collect(b.blocks)
                    else -> Unit
                }
            }
        }
        collect(blocks)
        assertTrue(
            "其他插件 should be bold, got=${spans.map { "${it.text}/bold=${it.bold}/size=${it.relativeSize}" }}",
            spans.any { it.text.contains("其他插件") && it.bold },
        )
        assertTrue(
            "size=130% should apply, got=${spans.map { it.relativeSize }}",
            spans.any { it.text.contains("其他插件") && it.relativeSize > 1.05f },
        )
    }
}
