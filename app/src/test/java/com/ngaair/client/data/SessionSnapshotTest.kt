package com.ngaair.client.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionSnapshotTest {
    @Test
    fun isLoggedIn_requiresUidAndBothCookies() {
        assertFalse(SessionSnapshot().isLoggedIn)
        assertFalse(
            SessionSnapshot(
                uid = "1",
                cookieHeader = "ngaPassportUid=1",
            ).isLoggedIn,
        )
        assertFalse(
            SessionSnapshot(
                uid = "",
                cookieHeader = "ngaPassportUid=1; ngaPassportCid=tok",
            ).isLoggedIn,
        )
        assertTrue(
            SessionSnapshot(
                uid = "1",
                cookieHeader = "ngaPassportUid=1; ngaPassportCid=tok",
            ).isLoggedIn,
        )
    }

    @Test
    fun parseCookieHeader_trimsAndSplits() {
        val map = SessionRepository.parseCookieHeader(" a=1 ; b=two ;ngaPassportUid=9")
        assertEquals("1", map["a"])
        assertEquals("two", map["b"])
        assertEquals("9", map["ngaPassportUid"])
    }

    @Test
    fun parseCookieHeader_blank_isEmpty() {
        assertTrue(SessionRepository.parseCookieHeader("").isEmpty())
        assertTrue(SessionRepository.parseCookieHeader("   ").isEmpty())
    }

    @Test
    fun looksLoggedIn_matchesPassportPair() {
        assertFalse(SessionRepository.looksLoggedIn("ngaPassportUid=1"))
        assertTrue(
            SessionRepository.looksLoggedIn("ngaPassportUid=1; ngaPassportCid=abc"),
        )
    }
}
