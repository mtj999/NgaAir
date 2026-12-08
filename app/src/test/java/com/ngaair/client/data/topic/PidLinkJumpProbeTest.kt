package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaInternalLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PidLinkJumpProbeTest {
    @Test
    fun classify_bbs_pid_without_scheme() {
        val link = NgaInternalLinks.classifyUrl("bbs.nga.cn/read.php?pid=871188055")
        assertTrue(link.toString(), link is InlineLink.Pid)
        val pid = link as InlineLink.Pid
        assertEquals("871188055", pid.pid)
        assertEquals(null, pid.tid)
    }

    @Test
    fun parse_collapse_faq_link() {
        val raw = """
            [collapse=点击展开常用问题]
            [url=bbs.nga.cn/read.php?pid=871188055][size=110%][b][color=crimson]前往查看[/color][/b][/size][/url]
            [/collapse]
        """.trimIndent()
        val blocks = PostContentParser.parse(raw)
        val collapse = blocks.filterIsInstance<ContentBlock.Collapse>().single()
        val texts = collapse.blocks.filterIsInstance<ContentBlock.Text>()
        val links = texts.flatMap { it.spans }.mapNotNull { it.link }
        assertTrue("links=$links blocks=$blocks", links.any { it is InlineLink.Pid && it.pid == "871188055" })
    }
}
