package com.ngaair.client.data.topic

import org.junit.Assert.assertTrue
import org.junit.Test

/** [font] 只去壳：字留下，粗体和颜色仍在。 */
class FontShellTest {

    @Test
    fun font_shell_dropped_style_kept() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_8381804_font.ubb"),
        )
        val spans = mutableListOf<InlineSpan>()
        fun collect(list: List<ContentBlock>) {
            list.forEach { b ->
                when (b) {
                    is ContentBlock.Text -> spans += b.spans
                    is ContentBlock.Quote -> collect(b.blocks)
                    else -> Unit
                }
            }
        }
        collect(blocks)
        assertTrue(
            spans.any {
                it.text.contains("特别感谢各位原作者") &&
                    it.bold &&
                    it.colorName.equals("indigo", ignoreCase = true) &&
                    it.relativeSize > 1.05f
            },
        )
        assertTrue(PostContentCorpus.flatten(blocks).contains("[img]"))
    }
}
