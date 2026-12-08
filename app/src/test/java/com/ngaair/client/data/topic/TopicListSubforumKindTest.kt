package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 子版 / 合集判定：负 fid 仍是子版，t{tid} 才是合集。 */
class TopicListSubforumKindTest {
    @Test
    fun parse_negativeFid_isSubforum_notCollection() {
        val raw = """
            {"data":{"__T":{},"__T__ROWS_PAGE":20,"__ROWS":0,"__F":{
              "fid":200,"name":"插件技术综合讨论区",
              "sub_forums":{
                "274":{"0":274,"1":"原创插件发布区","2":"","3":18059826,"4":2606},
                "-61154375":{"0":-61154375,"1":"插件开发","2":"","3":18876372,"4":2606},
                "t18112805":{"0":18112805,"1":"汉化插件发布区","2":"","3":18112805,"4":542}
              }
            }}}
        """.trimIndent()
        val page = TopicListParser.parse(raw, page = 1)
        val byName = page.subforums.associateBy { it.forum.name }
        assertEquals(3, page.subforums.size)

        val pluginDev = requireNotNull(byName["插件开发"])
        assertFalse("负 fid 应为子版块", pluginDev.isCollection)
        assertEquals("-61154375", pluginDev.forum.fid)
        assertTrue(pluginDev.filterable)

        assertFalse(requireNotNull(byName["原创插件发布区"]).isCollection)
        assertTrue(requireNotNull(byName["汉化插件发布区"]).isCollection)
    }

    @Test
    fun parse_collectionName_decodesHtmlAmp() {
        val raw = """
            {"data":{"__T":{},"__T__ROWS_PAGE":20,"__ROWS":0,"__F":{
              "fid":200,"name":"父版",
              "sub_forums":{
                "t47558375":{"stid":47558375,"name":"蓝贴&amp;内容更新专区","info":""}
              }
            }}}
        """.trimIndent()
        val page = TopicListParser.parse(raw, page = 1)
        val item = page.subforums.single()
        assertTrue(item.isCollection)
        assertEquals("47558375", item.forum.stid)
        assertEquals("蓝贴&内容更新专区", item.forum.name)
    }
}
