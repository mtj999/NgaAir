package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicListQuoteFromTest {

    @Test
    fun parse_prefersQuoteFromOverTid() {
        val page = TopicListParser.parse(
            """
            {"data":{"__T":{"0":{
              "tid":41457783,
              "quote_from":41457607,
              "subject":"activity",
              "type":0
            }},"__T__ROWS":1,"__T__ROWS_PAGE":35}}
            """.trimIndent(),
            page = 1,
        )
        assertEquals("41457607", page.topics.single().tid)
    }

    @Test
    fun parse_quoteFromZeroFallsBackToTid() {
        val page = TopicListParser.parse(
            """
            {"data":{"__T":{"0":{
              "tid":21187622,
              "quote_from":0,
              "subject":"normal",
              "type":0
            }},"__T__ROWS":1,"__T__ROWS_PAGE":35}}
            """.trimIndent(),
            page = 1,
        )
        assertEquals("21187622", page.topics.single().tid)
    }

    @Test
    fun parse_quoteFromEmptyFallsBackToTid() {
        val page = TopicListParser.parse(
            """
            {"data":{"__T":{"0":{
              "tid":21187622,
              "quote_from":"",
              "subject":"normal",
              "type":0
            }},"__T__ROWS":1,"__T__ROWS_PAGE":35}}
            """.trimIndent(),
            page = 1,
        )
        assertEquals("21187622", page.topics.single().tid)
    }

    @Test
    fun parse_pinnedMatchesRawOrOpenTid() {
        val page = TopicListParser.parse(
            """
            {"data":{
              "__F":{"topped_topic":"41457783"},
              "__T":{"0":{
                "tid":41457783,
                "quote_from":41457607,
                "subject":"pinned mirror",
                "type":0
              }},
              "__T__ROWS":1,"__T__ROWS_PAGE":35
            }}
            """.trimIndent(),
            page = 1,
        )
        val topic = page.topics.single()
        assertEquals("41457607", topic.tid)
        assertTrue(topic.pinned)
        assertFalse(topic.isForumShortcut)
    }
}
