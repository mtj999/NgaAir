package com.ngaair.client.data.topic

import org.junit.Assert.assertTrue
import org.junit.Test

class QuotePostByAtProbeTest {
    @Test
    fun quote_post_by_gets_at_prefix() {
        val raw = """
            [quote][pid=871109655,46945380,1]Reply[/pid] Post by [uid=123]灬丁丁灬[/uid] (2026-06-08 21:52):
            hello
            [/quote]
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val joined = blocks.joinToString(" ") { b ->
            when (b) {
                is ContentBlock.Quote -> b.blocks.filterIsInstance<ContentBlock.Text>()
                    .joinToString("") { t -> t.spans.joinToString("") { it.text } }
                is ContentBlock.Text -> b.spans.joinToString("") { it.text }
                else -> ""
            }
        }
        assertTrue("need @灬丁丁灬, got=$joined", joined.contains("@灬丁丁灬"))
        assertTrue("quote header → 引用, got=$joined", joined.contains("引用"))
        assertTrue("quote must not say 回复, got=$joined", !joined.contains("回复"))
    }

    @Test
    fun reply_to_keeps_single_at() {
        val raw =
            "[b]Reply to [pid=1,2,3]Reply[/pid] Post by [uid=1]甲[/uid] (2026-01-01 00:00)[/b]"
        val blocks = PostContentParser.parse(raw)
        val joined = blocks.filterIsInstance<ContentBlock.Text>()
            .joinToString("") { t -> t.spans.joinToString("") { it.text } }
        assertTrue(joined.contains("@甲"))
        assertTrue("must not double @@", !joined.contains("@@甲"))
        assertTrue("reply header → 回复, got=$joined", joined.contains("回复"))
        assertTrue("reply must not say 引用, got=$joined", !joined.contains("引用"))
    }

    @Test
    fun author_samples_reply_vs_quote() {
        val reply =
            "[b]Reply to [pid=889301056,46945380,41]Reply[/pid] Post by [uid=39795]rick33[/uid] (2026-11-28 20:30)[/b]"
        val quote = """
            [quote][pid=889301056,46945380,41]Reply[/pid] [b]Post by [uid=39795]rick33[/uid] (2026-11-28 20:30):[/b]
            这是引用
            这里显示原本的内容[/quote]
        """.trimIndent()
        val replyText = PostContentParser.parse(reply)
            .filterIsInstance<ContentBlock.Text>()
            .joinToString("") { t -> t.spans.joinToString("") { it.text } }
        val quoteText = PostContentParser.parse(quote).joinToString(" ") { b ->
            when (b) {
                is ContentBlock.Quote -> b.blocks.filterIsInstance<ContentBlock.Text>()
                    .joinToString("") { t -> t.spans.joinToString("") { it.text } }
                is ContentBlock.Text -> b.spans.joinToString("") { it.text }
                else -> ""
            }
        }
        assertTrue("reply→回复 @rick33, got=$replyText", replyText.contains("回复") && replyText.contains("@rick33"))
        assertTrue("reply≠引用, got=$replyText", !replyText.contains("引用"))
        assertTrue("quote→引用 @rick33, got=$quoteText", quoteText.contains("引用") && quoteText.contains("@rick33"))
        assertTrue("quote≠回复, got=$quoteText", !quoteText.contains("回复"))
    }
}
