package com.ngaair.client.data.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageInboxParserTest {

    @Test
    fun parseNoti_readsReplyAndGiftBuckets() {
        val raw = """
            {"data":{"0":{
              "0":[{"0":1,"1":553736,"2":"甲","5":"主题A","6":6078812,"7":108,"8":null,"9":1365244308,"10":2}],
              "1":[{"0":10,"1":1,"2":"乙","6":99,"9":1365244309}],
              "2":[{"0":15,"1":2,"2":"丙","5":"主题B","6":6078813,"7":0,"8":null,"9":1365244310,"10":1}],
              "unread":2
            }},"time":1}
        """.trimIndent()

        val (interactions, pmPreview, unread) = MessageInboxParser.parseNoti(raw)
        assertEquals(2, unread)
        assertEquals(2, interactions.size)
        assertEquals(InteractionKind.TOPIC_REPLY, interactions[1].kind)
        assertEquals(2, interactions[1].page)
        assertEquals(InteractionKind.GIFT, interactions[0].kind)
        assertTrue(pmPreview.contains("乙") || pmPreview.contains("私信"))
    }

    @Test
    fun parseNotiStatus_mapsUnreadFields() {
        val raw = """
            {"data":{"0":{"0":257,"1":1417157889,"2":3,"3":1,"4":2}},"time":1}
        """.trimIndent()
        val status = MessageInboxParser.parseNotiStatus(raw)
        assertTrue(status.hasUnread)
        assertEquals(3, status.replyUnread)
        assertEquals(1, status.msgUnread)
        assertEquals(2, status.sysUnread)
    }

    @Test
    fun parseNoti_skipsPrivateTypesInInteractionBucket() {
        val raw = """
            {"data":{"0":{
              "0":[{"0":11,"1":1,"2":"丁","6":123,"9":1}],
              "unread":0
            }}}
        """.trimIndent()
        val (interactions, _, _) = MessageInboxParser.parseNoti(raw)
        assertTrue(interactions.isEmpty())
    }

    @Test
    fun privateMessageSummary_unreadBit() {
        val pm = PrivateMessageSummary(
            mid = "1",
            subject = "hi",
            fromUid = "2",
            fromUser = "友",
            lastFromUser = "友",
            timeSec = 1,
            lastModifySec = 1,
            bit = 2,
        )
        assertTrue(pm.unread)
        assertFalse(pm.isSystem)
    }
}
