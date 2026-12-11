package com.ngaair.client.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonListDataStoreTest {
    @Test
    fun encodeDecodeStrings_roundTrip() {
        val src = listOf("英雄联盟", "水区", "a")
        val raw = JsonListDataStore.encodeStrings(src)
        assertEquals(src, JsonListDataStore.decodeStrings(raw))
    }

    @Test
    fun decodeStrings_skipsBlankAndBadJson() {
        assertTrue(JsonListDataStore.decodeStrings("").isEmpty())
        assertTrue(JsonListDataStore.decodeStrings("not-json").isEmpty())
        assertEquals(
            listOf("ok"),
            JsonListDataStore.decodeStrings("""["","ok","  "]"""),
        )
    }
}
