package com.ngaair.client.data.topic

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * 点击即开请求，进页后复用同一 Deferred，避免「动画后再打」的空窗。
 * 只预热当前点的那一个目标；消费或取消后即丢，不落盘。
 */
object TopicWarmup {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val detailApi = TopicDetailApi()
    private val listApi = TopicListApi()
    private val lock = Any()

    private var detailKey: String? = null
    private var detailJob: Deferred<TopicDetailPage>? = null

    private var listKey: String? = null
    private var listJob: Deferred<TopicListPage>? = null

    fun detailKey(
        tid: String,
        page: Int,
        pid: String?,
        onlyLouZero: Boolean = false,
    ): String {
        // 预热只做整页（不带 pid）；pid 仅用于跳楼滚动，不参与 key
        val p = pid?.trim().orEmpty().let { if (it.isEmpty() || it == "0") "" else it }
        val z = if (onlyLouZero) "z0" else "all"
        return "${tid.trim()}|${page.coerceAtLeast(1)}|$p|$z"
    }

    fun listKey(
        fid: String?,
        stid: String?,
        page: Int,
        mode: TopicListMode,
        replyOrder: TopicReplyOrder,
    ): String {
        return listOf(
            fid.orEmpty(),
            stid.orEmpty(),
            page.coerceAtLeast(1).toString(),
            mode.name,
            replyOrder.name,
        ).joinToString("|")
    }

    fun prefetchDetail(
        tid: String,
        page: Int = 1,
        pid: String? = null,
        onlyLouZero: Boolean = false,
    ) {
        val cleanTid = tid.trim()
        if (cleanTid.isEmpty()) return
        // 预热始终拉整页，不带 pid（带 pid 会变成单楼页）
        val pageNum = page.coerceAtLeast(1)
        val key = detailKey(cleanTid, pageNum, pid = null, onlyLouZero = onlyLouZero)
        synchronized(lock) {
            val cur = detailJob
            if (detailKey == key && cur != null && (cur.isActive || cur.isCompleted)) return
            cur?.cancel()
            detailKey = key
            detailJob = scope.async {
                detailApi.fetchPage(
                    tid = cleanTid,
                    page = pageNum,
                    pid = null,
                    onlyLouZero = onlyLouZero,
                )
            }
        }
    }

    fun prefetchList(
        fid: String?,
        stid: String?,
        page: Int = 1,
        mode: TopicListMode = TopicListMode.NEW_REPLY,
        replyOrder: TopicReplyOrder = TopicReplyOrder.LAST_REPLY,
    ) {
        if (fid.isNullOrBlank() && stid.isNullOrBlank()) return
        val key = listKey(fid, stid, page, mode, replyOrder)
        val pageNum = page.coerceAtLeast(1)
        synchronized(lock) {
            val cur = listJob
            if (listKey == key && cur != null && (cur.isActive || cur.isCompleted)) return
            cur?.cancel()
            listKey = key
            listJob = scope.async {
                listApi.fetchPage(
                    fid = fid,
                    stid = stid,
                    page = pageNum,
                    mode = mode,
                    replyOrder = replyOrder,
                )
            }
        }
    }

    /** 取出并消费同 key 预热；没有则 null。预热按整页匹配，忽略 pid。 */
    suspend fun takeDetail(
        tid: String,
        page: Int,
        pid: String?,
        onlyLouZero: Boolean = false,
    ): TopicDetailPage? {
        val key = detailKey(tid, page, pid = null, onlyLouZero = onlyLouZero)
        val job = synchronized(lock) {
            if (detailKey != key) return@synchronized null
            val j = detailJob
            detailKey = null
            detailJob = null
            j
        } ?: return null
        return try {
            job.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun takeList(
        fid: String?,
        stid: String?,
        page: Int,
        mode: TopicListMode,
        replyOrder: TopicReplyOrder,
    ): TopicListPage? {
        val key = listKey(fid, stid, page, mode, replyOrder)
        val job = synchronized(lock) {
            if (listKey != key) return@synchronized null
            val j = listJob
            listKey = null
            listJob = null
            j
        } ?: return null
        return try {
            job.await()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun cancelDetail() {
        val job = synchronized(lock) {
            val j = detailJob
            detailKey = null
            detailJob = null
            j
        } ?: return
        job.cancel()
    }

    fun cancelList() {
        val job = synchronized(lock) {
            val j = listJob
            listKey = null
            listJob = null
            j
        } ?: return
        job.cancel()
    }
}
