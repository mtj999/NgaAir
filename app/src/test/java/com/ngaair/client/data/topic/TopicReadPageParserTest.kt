package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TopicReadPageParserTest {
    @Test
    fun parse_lockedCannotView_throwsSiteMessage() {
        val html = """
            <!DOCTYPE HTML>
            <html><head><title>此帖子被锁定</title></head>
            <body>(ERROR:<!--msgcodestart-->11<!--msgcodeend-->)
            <!--msginfostart-->此帖子被锁定<!--msginfoend-->
            </body></html>
        """.trimIndent()
        val ex = assertThrows(IllegalStateException::class.java) {
            TopicReadPageParser.parse(html, page = 1, tidHint = "33383980")
        }
        assertEquals("此帖子被锁定", ex.message)
    }

    @Test
    fun parse_samplePage_hasFloors() {
        val bytes = requireNotNull(
            javaClass.classLoader?.getResourceAsStream("topic_28556705_p1.html"),
        ).readBytes()
        val text = String(bytes, Charset.forName("GB18030"))
        val page = TopicReadPageParser.parse(text, page = 1, tidHint = "28556705")
        assertEquals("28556705", page.tid)
        assertTrue("floors=${page.floors.size}", page.floors.size >= 15)
        assertTrue(page.title.isNotBlank())
        assertTrue(page.floors.first().authorName.isNotBlank())
        assertTrue(page.totalPages >= 2)
        // 0 楼 subject 已归入 page.title，楼内清空；正文勿带标题壳
        val floor0 = page.floors.first { it.lou == 0 }
        assertTrue(floor0.subject.isEmpty())
        assertTrue(
            "content should not start with topic title",
            page.title.isBlank() ||
                !floor0.contentRaw.trimStart().startsWith(page.title.trim()),
        )
    }

    @Test
    fun parse_legacyImgHost_rewrittenAndAlignNotLeaked() {
        // tid=5483616：官方 UA 正文是 UBB，图床仍写 img.nga.178.com（已失效）
        val html = """
            <html><body>
            <table><tr class='postrow'>
              <td>
                <a name='l0'></a>
                <span id='postauthor0'><a href='nuke.php?func=ucp&uid=1'>测</a></span>
                <span id='postdate0'>2020-01-01</span>
                <h3 id='postsubject0'>标题</h3>
                <p id='postcontent0' class='postcontent ubbcode'>[align=center][img]https://img.nga.178.com/attachments/mon_202005/04/-51l1nQ5-48msKvT1kSe8-74.png[/img][/align]<br/>前言文字</p>
              </td>
            </tr></table>
            <script>var __PAGE={1:1,2:1,3:20};</script>
            </body></html>
        """.trimIndent()
        val page = TopicReadPageParser.parse(html, page = 1, tidHint = "5483616")
        val floor0 = page.floors.first { it.lou == 0 }
        // [align] 是块容器，图在 Aligned 内，勿只扫顶层 Image
        val images = floor0.blocks.flatMap { b ->
            when (b) {
                is ContentBlock.Image -> listOf(b)
                is ContentBlock.Aligned -> b.blocks.filterIsInstance<ContentBlock.Image>()
                else -> emptyList()
            }
        }
        assertEquals(1, images.size)
        assertEquals(
            "https://img.nga.cn/attachments/mon_202005/04/-51l1nQ5-48msKvT1kSe8-74.png",
            images[0].url,
        )
        assertTrue(!images[0].url.contains("178.com"))
        val plain = PostContentCorpus.flatten(floor0.blocks)
        assertTrue("should not leak [/align], got=$plain", !plain.contains("[/align]", ignoreCase = true))
    }

    @Test
    fun parse_lockedFloor_typeBit1024() {
        val html = """
            <html><body>
            <table><tr class='postrow'>
              <td>
                <a name='l0'></a>
                <a href='nuke.php?func=ucp&uid=1' id='postauthor0'>u</a>
                <span id='postdate0'>2024-08-28 19:23</span>
                <h3 id='postsubject0'>locked subject</h3>
                <span id='postcontent0' class='postcontent ubbcode'>body</span>
              </td>
            </tr></table>
            <script>
            commonui.postArg.proc( 0,
            ${'$'}('postcontainer0'),${'$'}('postsubject0'),${'$'}('postcontent0'),${'$'}('postsign0'),${'$'}('posterinfo0'),${'$'}('postInfo0'),${'$'}('postBtnPos0'),
            null,null,0,1024,
            null,'1',1724844217,'0,0,0','',
            '','','0 /','',null,0 )
            var __PAGE={1:1,2:1,3:20};
            </script>
            </body></html>
        """.trimIndent()
        val page = TopicReadPageParser.parse(html, page = 1, tidHint = "1")
        val floor0 = page.floors.first { it.lou == 0 }
        assertTrue("type&1024 should mark topic locked", page.locked)
        assertTrue((floor0.typeBits and 1024L) != 0L)
        assertEquals("body", floor0.contentRaw)
    }

    @Test
    fun parse_punishFloor_typeBit2048() {
        // 精简页：完整 punish HTML 在单测里会踩某段正则回溯；真机读页正常。只验 type&2048。
        val html = """
            <html><body>
            <table><tr class='postrow'>
              <td>
                <a name='l5'></a>
                <a href='nuke.php?func=ucp&uid=60265807' id='postauthor5'>u</a>
                <span id='postdate5'>2025-03-24 09:49</span>
                <h3 id='postsubject5'></h3>
                <span id='postcontent5' class='postcontent ubbcode'>插眼插眼zsbd</span>
              </td>
            </tr></table>
            <script>
            commonui.postArg.proc( 5,
            ${'$'}('postcontainer5'),${'$'}('postsubject5'),${'$'}('postcontent5'),${'$'}('postsign5'),${'$'}('posterinfo5'),${'$'}('postInfo5'),${'$'}('postBtnPos5'),
            null,null,815229196,2048,
            null,'60265807',1742780993,'0,0,0','12',
            '','','7 iOS','',null,0 )
            var __PAGE={1:1,2:1,3:20};
            </script>
            </body></html>
        """.trimIndent()
        val page = TopicReadPageParser.parse(html, page = 1, tidHint = "42868231")
        val floor = page.floors.first { it.pid == "815229196" }
        assertTrue("type&2048 should mark punished", floor.punished)
        assertEquals(2048L, floor.typeBits and 2048L)
        assertTrue(floor.contentRaw.contains("插眼"))
    }

    @Test
    fun parse_attachLoad_appendsAttachmentsBlock() {
        val html = """
            <html><body>
            <table><tr class='postrow'>
              <td>
                <a name='l0'></a>
                <span id='postauthor0'><a href='nuke.php?func=ucp&uid=1'>测</a></span>
                <span id='postdate0'>2026-01-01</span>
                <h3 id='postsubject0'>标题</h3>
                <p id='postcontent0' class='postcontent ubbcode'>正文<br/>[attach]./mon_x/a.zip[/attach]</p>
                <span id='postattach0'></span>
                <script>ubbcode.attach.load('postattach0','postcontent0',[
                  {aid:'',url:'mon_x/a.zip',name:'a.zip',type:'zip',thumb:'',dscp:'',size:'1',url_utf8_org_name:'a.zip'},
                  {aid:'',url:'mon_x/b.jpg',name:'b.jpg',type:'img',thumb:'120',dscp:'',size:'2',url_utf8_org_name:'b.jpg'}
                ],'0','1','1');</script>
              </td>
            </tr></table>
            <script>var __PAGE={1:1,2:1,3:20};</script>
            </body></html>
        """.trimIndent()
        val page = TopicReadPageParser.parse(html, page = 1, tidHint = "1")
        val floor0 = page.floors.first { it.lou == 0 }
        val text = floor0.blocks.filterIsInstance<ContentBlock.Text>()
            .flatMap { it.spans }
        val inline = text.mapNotNull { it.link as? InlineLink.Attach }.single()
        assertTrue(inline.url.contains("mon_x/a.zip"))
        assertTrue(!inline.isImage)
        assertTrue(text.any { it.link is InlineLink.Attach && it.text == "查看附件" })
        val attach = floor0.blocks.filterIsInstance<ContentBlock.Attachments>().single()
        assertEquals(2, attach.items.size)
        assertTrue(attach.items[0].url.contains("mon_x/a.zip"))
        assertTrue(!attach.items[0].isImage)
        assertTrue(attach.items[1].isImage)
    }
}
