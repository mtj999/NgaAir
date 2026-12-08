package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableDividerProbeTest {
    @Test
    fun probe_table_inside_quote() {
        val raw = """
            [h][b][size=150%]插件列表[/size][/b][/h]
            [quote][table]
             [tr]
               [td][b]名称[/b][/td]
               [td][b]用途[/b][/td]
             [/tr]
             [tr]
               [td]!BaudErrorFrame[/td]
               [td]插件错误收集[/td]
             [/tr]
            [/table][/quote]
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val types = blocks.joinToString { it::class.simpleName.orEmpty() }
        assertTrue("need Headline: $types", blocks.any { it is ContentBlock.Headline })
        val quote = blocks.filterIsInstance<ContentBlock.Quote>().singleOrNull()
        val tableInQuote = quote?.blocks?.filterIsInstance<ContentBlock.Table>()?.singleOrNull()
        val tableTop = blocks.filterIsInstance<ContentBlock.Table>().singleOrNull()
        assertTrue(
            "types=$types quoteChildren=${quote?.blocks?.map { it::class.simpleName }}",
            tableInQuote != null || tableTop != null,
        )
        val table = tableInQuote ?: tableTop!!
        assertEquals(2, table.rows.size)
        assertEquals(2, table.rows[0].size)
    }
}
