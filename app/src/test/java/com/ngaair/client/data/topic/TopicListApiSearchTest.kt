package com.ngaair.client.data.topic

import org.junit.Assert.assertEquals
import org.junit.Test

class TopicListApiSearchTest {

    @Test
    fun caseVariants_hasUpper_addsLower() {
        assertEquals(listOf("Abc", "abc"), TopicListApi.caseVariants("Abc"))
        assertEquals(listOf("NGA", "nga"), TopicListApi.caseVariants("NGA"))
        assertEquals(listOf("PGB", "pgb"), TopicListApi.caseVariants("PGB"))
    }

    @Test
    fun caseVariants_allLower_addsUpper() {
        assertEquals(listOf("pgb", "PGB"), TopicListApi.caseVariants("pgb"))
        assertEquals(listOf("abc", "ABC"), TopicListApi.caseVariants("abc"))
    }

    @Test
    fun caseVariants_chinese_single() {
        assertEquals(listOf("标题"), TopicListApi.caseVariants("标题"))
    }

    @Test
    fun mergeSearchPages_dedupesByTid() {
        val a = TopicSummary(tid = "1", title = "A")
        val b = TopicSummary(tid = "2", title = "B")
        val primary = TopicListPage(topics = listOf(a), page = 1, pageSize = 35, totalRows = 1)
        val secondary = TopicListPage(
            topics = listOf(a.copy(title = "A2"), b),
            page = 1,
            pageSize = 35,
            totalRows = 2,
        )
        val merged = TopicListApi.mergeSearchPages(primary, secondary)
        assertEquals(listOf("1", "2"), merged.topics.map { it.tid })
        assertEquals(1, merged.totalRows) // 页码元数据跟原词
    }
}
