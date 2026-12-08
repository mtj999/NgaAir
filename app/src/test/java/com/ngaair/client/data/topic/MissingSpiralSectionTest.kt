package com.ngaair.client.data.topic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** tid=42700039：动画二：螺旋 整段不得丢失（完整语料见 post_corpus）。 */
class MissingSpiralSectionTest {

    @Test
    fun lua_le_comparison_must_not_be_stripped_as_html() {
        // 旧正则 <[^>]+> 会从 <= 吃到后面某个 >，删掉中间整段（含动画二）
        val raw = PostContentCorpus.loadUbb("tid_42700039_spiral.ubb")
        val plain = PostContentCorpus.flatten(PostContentParser.parse(raw))
        assertTrue(plain.contains("动画二：螺旋"))
        assertTrue(plain.contains("阿基米德"))
        assertTrue(plain.contains("动画三"))
        assertTrue(plain.contains("t <= 3"))
    }

    @Test
    fun real_html_br_still_stripped_via_HtmlBreaks() {
        val plain = PostContentCorpus.flatten(PostContentParser.parse("上<br/>下<div>中</div>尾"))
        assertFalse(plain.contains("<br"))
        assertFalse(plain.contains("<div"))
        assertTrue(plain.contains("上") && plain.contains("下") && plain.contains("中") && plain.contains("尾"))
    }
}
