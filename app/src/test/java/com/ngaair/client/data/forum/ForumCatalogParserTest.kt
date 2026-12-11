package com.ngaair.client.data.forum

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumCatalogParserTest {
    @Test
    fun parse_buildsCategoriesGroupsAndForums() {
        val json =
            """
            {
              "code": 0,
              "forum_icon_pre": "https://img4.nga.cn/ngabbs/nga_classic/f/app/",
              "result": [
                {
                  "_id": "game",
                  "id": 1,
                  "name": "游戏",
                  "groups": [
                    {
                      "name": "热门",
                      "forums": [
                        {"fid": 310, "name": "英雄联盟", "info": "LOL"},
                        {"stid": 123, "name": "某合集", "icon": "abc"}
                      ]
                    }
                  ]
                }
              ]
            }
            """.trimIndent()
        val catalog = ForumCatalogParser.parse(json)
        assertEquals(1, catalog.categories.size)
        val cat = catalog.categories[0]
        assertEquals("game", cat.key)
        assertEquals("游戏", cat.name)
        assertEquals(1, cat.groups.size)
        assertEquals("热门", cat.groups[0].name)
        assertEquals(2, cat.groups[0].forums.size)
        val lol = cat.groups[0].forums[0]
        assertEquals("310", lol.fid)
        assertEquals("英雄联盟", lol.name)
        assertTrue(lol.iconUrl!!.contains("310.png") || lol.iconUrl!!.contains("/310."))
        val pack = cat.groups[0].forums[1]
        assertEquals("123", pack.stid)
        assertNull(pack.fid)
        assertTrue(pack.iconUrl!!.contains("abc"))
    }

    @Test
    fun parse_rejectsNonZeroCode() {
        val json = """{"code":1,"msg":"失败"}"""
        try {
            ForumCatalogParser.parse(json)
            throw AssertionError("expected failure")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("失败"))
        }
    }

    @Test
    fun parse_whenCategoryIdAllZero_usesNameAsNavKey() {
        val json =
            """
            {
              "code": 0,
              "result": [
                {
                  "id": 0,
                  "name": "综合讨论",
                  "groups": [
                    {"name": "G", "forums": [{"fid": 7, "name": "水区"}]}
                  ]
                }
              ]
            }
            """.trimIndent()
        val catalog = ForumCatalogParser.parse(json)
        assertEquals("综合讨论", catalog.categories[0].key)
    }

    @Test
    fun parseForum_requiresNameAndId() {
        assertNull(ForumCatalogParser.parseForum(org.json.JSONObject("""{"fid":1}""")))
        assertNull(ForumCatalogParser.parseForum(org.json.JSONObject("""{"name":"x"}""")))
        val ok = ForumCatalogParser.parseForum(org.json.JSONObject("""{"fid":7,"name":"水区"}"""))
        assertNotNull(ok)
        assertEquals("7", ok!!.fid)
        assertEquals("水区", ok.name)
    }
}
