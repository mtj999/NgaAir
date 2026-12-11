package com.ngaair.client.data.network

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NgaCookieJarTest {
    private val base = "https://bbs.nga.cn/".toHttpUrl()

    @Test
    fun replaceFromHeader_loadsUidAndCid() {
        val jar = NgaCookieJar()
        jar.replaceFromHeader("ngaPassportUid=12345; ngaPassportCid=tok")
        assertEquals("12345", jar.getValue("ngaPassportUid"))
        assertEquals("tok", jar.getValue("ngaPassportCid"))
    }

    @Test
    fun guestUid_doesNotOverwriteRealLogin() {
        val jar = NgaCookieJar()
        jar.replaceFromHeader("ngaPassportUid=12345; ngaPassportCid=tok")
        jar.saveFromResponse(
            base,
            listOf(Cookie.parse(base, "ngaPassportUid=guest0")!!),
        )
        assertEquals("12345", jar.getValue("ngaPassportUid"))
    }

    @Test
    fun guestCid_doesNotOverwriteRealLogin() {
        val jar = NgaCookieJar()
        jar.replaceFromHeader("ngaPassportUid=12345; ngaPassportCid=tok")
        jar.saveFromResponse(
            base,
            listOf(Cookie.parse(base, "ngaPassportCid=")!!),
        )
        assertEquals("tok", jar.getValue("ngaPassportCid"))
    }

    @Test
    fun clear_removesAll() {
        val jar = NgaCookieJar()
        jar.replaceFromHeader("ngaPassportUid=1; ngaPassportCid=x")
        jar.clear()
        assertNull(jar.getValue("ngaPassportUid"))
        assertNull(jar.getValue("ngaPassportCid"))
    }
}
