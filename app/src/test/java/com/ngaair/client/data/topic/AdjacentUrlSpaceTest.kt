package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 紧贴的两个 [url] 中间补空格，看起来是两条链。 */
class AdjacentUrlSpaceTest {

    @Test
    fun adjacent_urls_get_space_between() {
        val text = PostContentParser.parse(
            """下载地址：[url=https://www.curseforge.com/x]Curse[/url][url=https://wowui.178.com/ui/1]178镜像站分流下载[/url]""",
        ).filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertTrue(text.contains("Curse 178镜像站分流下载"))
        assertEquals(
            "should not stick together",
            false,
            text.contains("Curse178"),
        )
    }

    @Test
    fun spaced_urls_not_doubled() {
        val text = PostContentParser.parse(
            """[url=https://a.example/]甲[/url] [url=https://b.example/]乙[/url]""",
        ).filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertEquals("甲 乙", text)
    }
}
