package com.ngaair.client.data.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagePathTest {
    @Test
    fun looksLikeImage_commonExts() {
        assertTrue(ImagePath.looksLikeImage("a.JPG"))
        assertTrue(ImagePath.looksLikeImage("b.jpeg?x=1"))
        assertTrue(ImagePath.looksLikeImage("/path/c.png"))
        assertTrue(ImagePath.looksLikeImage("d.webp"))
        assertTrue(ImagePath.looksLikeImage("e.gif"))
    }

    @Test
    fun looksLikeImage_rejectsNonImage() {
        assertFalse(ImagePath.looksLikeImage(""))
        assertFalse(ImagePath.looksLikeImage("   "))
        assertFalse(ImagePath.looksLikeImage("note.txt"))
        assertFalse(ImagePath.looksLikeImage("archive.zip"))
    }
}
