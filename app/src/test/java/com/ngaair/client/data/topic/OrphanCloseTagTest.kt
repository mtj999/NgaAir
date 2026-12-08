package com.ngaair.client.data.topic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * tid=36237809：作者写了 `[/quote][/code]`，quote 先闭合后留下孤 `[/code]`，
 * 漏在「BW的倒数设置」上方。
 */
class OrphanCloseTagTest {

    @Test
    fun quote_code_wrong_order_no_close_leak() {
        val raw = """
            [quote]
            前文
            [code]
            local x = 1
            [/quote][/code]

            [color=deeppink][size=150%][b]BW的倒数设置：[/b][/size][/color]
            """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val plain = buildString {
            fun walk(list: List<ContentBlock>) {
                list.forEach { b ->
                    when (b) {
                        is ContentBlock.Text -> append(b.text)
                        is ContentBlock.Code -> append(b.text)
                        is ContentBlock.Quote -> walk(b.blocks)
                        is ContentBlock.Headline -> walk(b.blocks)
                        else -> Unit
                    }
                }
            }
            walk(blocks)
        }
        assertFalse("[/code] leaked: $plain", plain.contains("[/code]"))
        assertFalse(plain.contains("[/quote]"))
        assertTrue(plain.contains("BW的倒数设置"))
        assertTrue(plain.contains("local x = 1"))
    }
}
