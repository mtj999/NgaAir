package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaInternalLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NumericSmileAndPmLinkTest {

    @Test
    fun numeric_smile_becomes_sticker_not_literal() {
        val blocks = PostContentParser.parse("前[s:42]后")
        val text = blocks.filterIsInstance<ContentBlock.Text>().single()
        assertTrue(text.spans.any { it.link is InlineLink.Sticker })
        assertFalse(blocks.any { it is ContentBlock.Sticker })
        val plain = PostContentCorpus.flatten(blocks)
        assertFalse(plain.contains("[s:42]"))
        assertTrue(plain.contains("前") && plain.contains("后"))
        assertTrue(plain.contains("[sticker]"))
    }

    @Test
    fun named_smile_stays_inline_with_neighbors() {
        val blocks = PostContentParser.parse("赞美楼主[s:a2:干杯]")
        val text = blocks.filterIsInstance<ContentBlock.Text>().single()
        assertEquals(2, text.spans.size)
        assertEquals("赞美楼主", text.spans[0].text)
        assertTrue(text.spans[1].link is InlineLink.Sticker)
        assertFalse(blocks.any { it is ContentBlock.Sticker })
    }

    @Test
    fun message_hash_to_becomes_pm_link() {
        val link = NgaInternalLinks.classifyUrl(
            "https://bbs.nga.cn/nuke.php?func=message#to=732501",
        )
        assertTrue("got=$link", link is InlineLink.Pm)
        assertEquals("732501", (link as InlineLink.Pm).to)
    }

    @Test
    fun equals_wrap_becomes_bold_headline() {
        val blocks = PostContentParser.parse("===1. alaChat===\n最新下载")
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
            spans.any { it.text.contains("1. alaChat") && it.bold },
        )
        assertFalse(PostContentCorpus.flatten(blocks).contains("==="))
    }
}
