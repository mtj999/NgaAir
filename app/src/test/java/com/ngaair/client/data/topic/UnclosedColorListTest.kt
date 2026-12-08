package com.ngaair.client.data.topic

import org.junit.Assert.assertTrue
import org.junit.Test

/** tid=46106506：列表项只开 [color] 不关时，日期仍应带色。 */
class UnclosedColorListTest {

    @Test
    fun unclosed_color_in_list_item_applies_to_rest() {
        val blocks = PostContentParser.parse(
            PostContentCorpus.loadUbb("tid_46106506_list_color.ubb"),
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
        for (day in listOf("2026.12.03", "2026.12.01", "2026.11.19", "2026.11.11", "2026.11.05")) {
            assertTrue(
                "$day should be blue, got=${spans.filter { it.text.contains(day) }}",
                spans.any {
                    it.text.contains(day) && it.colorName.equals("blue", ignoreCase = true)
                },
            )
        }
    }
}
