package com.ngaair.client.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlBreaksTest {
    @Test
    fun br_then_literal_newline_is_one() {
        assertEquals(
            "line1\nline2\nline3",
            HtmlBreaks.brToNewlines("line1<br/>\nline2<br/>\nline3"),
        )
    }

    @Test
    fun two_br_stay_two() {
        assertEquals("a\n\nb", HtmlBreaks.brToNewlines("a<br/><br/>b"))
        assertEquals("a\n\nb", HtmlBreaks.brToNewlines("a<br/>\n<br/>b"))
    }

    @Test
    fun plain_newlines_without_br_unchanged() {
        assertEquals("a\nb", HtmlBreaks.brToNewlines("a\nb"))
    }

    @Test
    fun simple_br_and_br_slash() {
        assertEquals("a\nb", HtmlBreaks.brToNewlines("a<br>b"))
        assertEquals("a\nb", HtmlBreaks.brToNewlines("a<br/>b"))
    }
}
