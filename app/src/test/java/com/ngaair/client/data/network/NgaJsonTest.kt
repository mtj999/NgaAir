package com.ngaair.client.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NgaJsonTest {
    @Test
    fun quoteBareNumericKeys_inNotiPayload() {
        val raw =
            """{"data":{"0":{"0":[{ 9: 1796026453, 0:1, 1:62656748, 2:"林子瑞2020", 5:"标题"}],"unread":0}},"time":1}"""
        val obj = NgaJson.parseObject(raw)
        val first = obj.getJSONObject("data")
            .getJSONObject("0")
            .getJSONArray("0")
            .getJSONObject(0)
        assertEquals(1796026453L, first.getLong("9"))
        assertEquals("林子瑞2020", first.getString("2"))
    }

    @Test
    fun favoriteDataMap_parses() {
        val raw =
            """{"data":{"0":{"1":{"fid":-7,"name":"论坛其他水区"},"2":{"fid":310,"name":"英雄联盟"}}},"time":1}"""
        val obj = NgaJson.parseObject(raw)
        val map = obj.getJSONObject("data").getJSONObject("0")
        assertTrue(map.has("1"))
        assertEquals("论坛其他水区", map.getJSONObject("1").getString("name"))
    }

    @Test
    fun firstErrorMessage_readsJsonArrayError() {
        val raw =
            """{"error":["你今天已经签到了(以当前服务器时间 2026-12-05)"],"time":1}"""
        val msg = NgaJson.firstErrorMessage(NgaJson.parseObject(raw))
        assertEquals("你今天已经签到了(以当前服务器时间 2026-12-05)", msg)
    }

    @Test
    fun shortParseError_keepsCharacterPosition() {
        val ex = org.json.JSONException(
            """Unterminated string at character 12345 of {"data":{"__R":{"0":"x""",
        )
        val raw = """{"data":{"__R":{"0":"x"""
        val msg = NgaJson.shortParseError(ex, raw)
        assertTrue(msg.contains("Unterminated string at character 12345"))
        assertTrue(msg.contains("响应可能被截断"))
        assertTrue(msg.contains("长度"))
        assertTrue(!msg.contains("{\"data\""))
    }
}
