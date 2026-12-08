package com.ngaair.client.data.message

import com.ngaair.client.data.network.NgaJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotiGetAllRealSampleTest {

    @Test
    fun parseRealGetAll_interactionsAndPmPreview() {
        val bytes = javaClass.classLoader!!
            .getResourceAsStream("noti_get_all_sample.bin")!!
            .readBytes()
        val text = NgaJson.decodeBytes(bytes)
        val (interactions, pmPreview, unread) = MessageInboxParser.parseNoti(text)
        assertEquals(0, unread)
        assertTrue(
            "interactions empty, textHead=${text.take(120)}",
            interactions.isNotEmpty(),
        )
        val first = interactions.first()
        assertEquals(InteractionKind.TOPIC_REPLY, first.kind)
        assertEquals("46669640", first.tid)
        assertTrue(pmPreview.isNotBlank())
    }
}
