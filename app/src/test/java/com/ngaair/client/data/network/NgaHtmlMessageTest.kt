package com.ngaair.client.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NgaHtmlMessageTest {
    @Test
    fun firstErrorInfo_lockedShortMessage() {
        val html = """
            <!DOCTYPE HTML>
            <html><head><title>此帖子被锁定</title></head>
            <body>(ERROR:<!--msgcodestart-->11<!--msgcodeend-->)
            <span class='sub'>&gt;</span>
            <!--msginfostart-->此帖子被锁定<!--msginfoend--><br/><br/>
            <!--msginfostart--><br/><a href='/nuke.php?__lib=view_privilege&__act=view&id=850'>[查看所需的权限/条件]</a><!--msginfoend-->
            </body></html>
        """.trimIndent()
        assertEquals("此帖子被锁定", NgaHtmlMessage.firstErrorInfo(html))
    }

    @Test
    fun firstErrorInfo_stripsTags() {
        val html = "<!--msginfostart--><b>没有权限</b><!--msginfoend-->"
        assertEquals("没有权限", NgaHtmlMessage.firstErrorInfo(html))
    }

    @Test
    fun firstErrorInfo_normalPage_null() {
        assertNull(NgaHtmlMessage.firstErrorInfo("<html><body><tr class='postrow'></tr></body></html>"))
    }
}
