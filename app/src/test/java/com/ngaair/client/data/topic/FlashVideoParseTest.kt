package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `[flash=video]…mp4[/flash]` → Video，不漏路径字。 */
class FlashVideoParseTest {

    @Test
    fun flash_video_becomes_video_block() {
        val blocks = PostContentParser.parse(
            """[flash=video]./mon_202604/26/5kQ2x-fr4aZ1rT6wS10u-90.gif.mp4[/flash]""",
        )
        val video = blocks.filterIsInstance<ContentBlock.Video>().single()
        assertTrue(video.url.contains("gif.mp4", ignoreCase = true))
        assertTrue(video.url.startsWith("http"))
        val plain = blocks.filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertFalse(plain.contains("gif.mp4"))
    }

    @Test
    fun flash_video_path_not_shown_as_text() {
        val blocks = PostContentParser.parse(
            "前[flash=video]./a/b.gif.mp4[/flash]后",
        )
        assertEquals(1, blocks.count { it is ContentBlock.Video })
        val plain = blocks.filterIsInstance<ContentBlock.Text>().joinToString("") { it.text }
        assertEquals("前后", plain.replace("\n", ""))
    }
}
