package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyMetaExpandTest {
    @Test
    fun keeps_view_name_and_time() {
        val raw = """
            [b]Reply to [pid=871109655,1,1]Reply[/pid] Post by [uid=1]卖梦为生i[/uid] (2026-06-09 10:06)[/b]
            正文
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val spans = blocks.filterIsInstance<ContentBlock.Text>().flatMap { it.spans }
        val joined = spans.joinToString("") { it.text }
        val view = spans.firstOrNull { it.text == "查看" }?.link as? InlineLink.ViewReply
        assertTrue("need 查看→回复链, got=$joined", view != null)
        assertTrue(
            "need sourcePid=871109655, got=${view?.sourcePid}",
            view?.sourcePid == "871109655",
        )
        assertTrue("need 回复, got=$joined", joined.contains("回复"))
        assertTrue("need @name, got=$joined", joined.contains("@卖梦为生i"))
        assertTrue("need time, got=$joined", joined.contains("2026-06-09 10:06"))
        assertFalse("must not collapse to 回复 名： only, got=$joined", joined == "回复 卖梦为生i：正文" || joined.startsWith("回复 卖梦为生i："))
    }

    @Test
    fun strip_editor_reply_meta_clears_header() {
        val raw =
            "[b]Reply to [pid=889697710,46793661,6]Reply[/pid] Post by [uid=36071014]明天见（MTJ）[/uid] (2026-12-02 23:14)[/b]"
        assertEquals("", PostContentParser.stripEditorReplyMeta(raw).trim())
    }

    @Test
    fun strip_editor_reply_meta_keeps_quote_body() {
        val raw = """
            [b]Reply to [pid=1,2,3]Reply[/pid] Post by [uid=1]甲[/uid] (2026-01-01 00:00)[/b]
            [quote]正文保留[/quote]
        """.trimIndent()
        val cleaned = PostContentParser.stripEditorReplyMeta(raw).trim()
        assertTrue(cleaned.contains("[quote]正文保留[/quote]"))
        assertFalse(cleaned.contains("Reply to", ignoreCase = true))
    }
}
