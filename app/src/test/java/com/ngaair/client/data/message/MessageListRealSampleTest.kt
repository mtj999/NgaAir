package com.ngaair.client.data.message

import com.ngaair.client.data.network.NgaJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageListRealSampleTest {

    @Test
    fun parseRealList_unreadBitAndPrivateBucket() {
        val bytes = javaClass.classLoader!!
            .getResourceAsStream("message_list_sample.bin")!!
            .readBytes()
        val text = NgaJson.decodeBytes(bytes)
        val page = MessageInboxParser.parsePrivateList(text)
        val list = page.items
        assertTrue("parsed empty: head=${text.take(80)}", list.isNotEmpty())

        val top = list.first { it.mid == "5843672" }
        assertEquals(2, top.bit)
        assertTrue(top.unread)
        assertFalse(top.isSystem)
        assertTrue(top.fromUser.isNotBlank())

        val priv = list.filterNot { it.isSystem }
        assertTrue(priv.any { it.unread })
    }
}
