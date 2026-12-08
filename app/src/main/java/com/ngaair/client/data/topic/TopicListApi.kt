package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHtmlMessage
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** 拉取版块帖子列表 / 搜索 / 用户发帖回复。 */
class TopicListApi {

    suspend fun fetchPage(
        fid: String?,
        stid: String?,
        page: Int,
        mode: TopicListMode,
        replyOrder: TopicReplyOrder = TopicReplyOrder.LAST_REPLY,
        searchKey: String? = null,
        searchContent: Boolean = false,
    ): TopicListPage = withContext(Dispatchers.IO) {
        when (mode) {
            TopicListMode.PINNED -> fetchPinned(fid = fid, stid = stid)
            TopicListMode.ESSENCE -> fetchRaw(
                fid = fid,
                stid = stid,
                page = page,
                orderBy = "postdatedesc",
                recommend = true,
                key = searchKey,
                searchContent = searchContent,
            )
            TopicListMode.NEW_REPLY -> fetchRaw(
                fid = fid,
                stid = stid,
                page = page,
                orderBy = replyOrder.orderBy,
                recommend = false,
                key = searchKey,
                searchContent = searchContent,
            )
        }
    }

    /**
     * 版内/全站关键词搜索。
     * 含 ASCII 字母时最多再补一次大小写对偶请求（原词大写则补小写，已全小写则补全大写），
     * 按 tid 去重合并；纯中文只打 1 次。第二发失败仍用原词结果。
     */
    suspend fun searchTopics(
        fid: String?,
        stid: String?,
        page: Int,
        searchKey: String,
        searchContent: Boolean = false,
    ): TopicListPage = withContext(Dispatchers.IO) {
        val q = searchKey.trim()
        require(q.isNotEmpty()) { "请输入关键词" }
        val pageNum = page.coerceAtLeast(1)
        val variants = caseVariants(q)
        if (variants.size == 1) {
            return@withContext fetchRaw(
                fid = fid,
                stid = stid,
                page = pageNum,
                orderBy = "",
                recommend = false,
                key = variants[0],
                searchContent = searchContent,
            )
        }
        coroutineScope {
            val primaryDeferred = async {
                fetchRaw(
                    fid = fid,
                    stid = stid,
                    page = pageNum,
                    orderBy = "",
                    recommend = false,
                    key = variants[0],
                    searchContent = searchContent,
                )
            }
            val secondaryDeferred = async {
                runCatching {
                    fetchRaw(
                        fid = fid,
                        stid = stid,
                        page = pageNum,
                        orderBy = "",
                        recommend = false,
                        key = variants[1],
                        searchContent = searchContent,
                    )
                }
            }
            val primary = primaryDeferred.await()
            val secondary = secondaryDeferred.await().getOrNull()
            mergeSearchPages(primary, secondary)
        }
    }

    /** 用户主页：发帖 authorid；回复再加 searchpost=1。 */
    suspend fun fetchUserTopics(
        authorId: String,
        page: Int,
        kind: UserTopicKind,
    ): TopicListPage = withContext(Dispatchers.IO) {
        require(authorId.isNotBlank()) { "缺少用户 id" }
        fetchRaw(
            fid = null,
            stid = null,
            page = page,
            orderBy = "",
            recommend = false,
            authorId = authorId,
            searchPost = kind == UserTopicKind.REPLIES,
        )
    }

    private suspend fun fetchPinned(fid: String?, stid: String?): TopicListPage {
        // 置顶多在首页；多抓两页再过滤，避免空 Tab
        val first = fetchRaw(fid, stid, page = 1, orderBy = "", recommend = false)
        val second = runCatching {
            fetchRaw(fid, stid, page = 2, orderBy = "", recommend = false)
        }.getOrNull()
        val merged = (first.topics + (second?.topics.orEmpty()))
            .distinctBy { it.tid }
            .filter { it.pinned || it.tid == first.toppedTopicId }
        return first.copy(
            topics = merged,
            page = 1,
            totalRows = merged.size,
            pageSize = merged.size.coerceAtLeast(1),
        )
    }

    private fun fetchRaw(
        fid: String?,
        stid: String?,
        page: Int,
        orderBy: String,
        recommend: Boolean,
        key: String? = null,
        searchContent: Boolean = false,
        authorId: String? = null,
        searchPost: Boolean = false,
    ): TopicListPage {
        val hasAuthor = !authorId.isNullOrBlank()
        val hasKey = !key.isNullOrBlank()
        require(hasAuthor || hasKey || !fid.isNullOrBlank() || !stid.isNullOrBlank()) {
            "缺少版块 id"
        }
        val url = NgaUrls.THREAD.toHttpUrl().newBuilder()
            .apply {
                if (hasAuthor) {
                    addQueryParameter("authorid", authorId!!.trim())
                    if (searchPost) addQueryParameter("searchpost", "1")
                } else if (!stid.isNullOrBlank() && stid != "0") {
                    addQueryParameter("stid", stid)
                } else if (!fid.isNullOrBlank()) {
                    addQueryParameter("fid", fid)
                }
                addQueryParameter("page", page.coerceAtLeast(1).toString())
                addQueryParameter("lite", "js")
                addQueryParameter("noprefix", "")
                if (orderBy.isNotBlank()) {
                    addQueryParameter("order_by", orderBy)
                }
                if (recommend) {
                    addQueryParameter("recommend", "1")
                    if (orderBy.isBlank()) {
                        addQueryParameter("order_by", "postdatedesc")
                    }
                }
                val q = key?.trim().orEmpty()
                if (q.isNotEmpty()) {
                    addQueryParameter("key", q)
                    if (searchContent) addQueryParameter("content", "1")
                }
            }
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Referer", NgaUrls.BASE)
            .header("Accept", "*/*")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val charset = response.body?.contentType()?.charset()?.name()
            val text = NgaJson.decodeBytes(
                response.body?.bytes() ?: ByteArray(0),
                contentTypeCharset = charset,
            )
            if (text.isBlank()) {
                throw IllegalStateException(
                    if (response.isSuccessful) "帖子列表为空"
                    else "帖子列表请求失败 HTTP ${response.code}",
                )
            }
            // 短错误页（刷新过快等）优先透传官方文案
            NgaHtmlMessage.firstErrorInfo(text)?.let { throw IllegalStateException(it) }
            if (!response.isSuccessful) {
                val root = runCatching { NgaJson.parseObject(text) }.getOrNull()
                val msg = root?.let { NgaJson.firstErrorMessage(it) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.ifBlank { null }
                throw IllegalStateException(msg ?: "帖子列表请求失败 HTTP ${response.code}")
            }
            return TopicListParser.parse(text, page)
        }
    }

    companion object {
        /**
         * 最多 2 个变体：原词 + 对偶大小写。
         * - 含大写（如 NGA / Abc）→ 再补全小写
         * - 已全小写（如 pgb）→ 再补全大写（否则搜不到 PGB）
         * - 无 ASCII 字母 → 仅原词
         */
        internal fun caseVariants(q: String): List<String> {
            val hasAsciiLetter = q.any { it in 'A'..'Z' || it in 'a'..'z' }
            if (!hasAsciiLetter) return listOf(q)
            val lower = q.lowercase()
            val upper = q.uppercase()
            return when {
                q != lower -> listOf(q, lower)
                q != upper -> listOf(q, upper)
                else -> listOf(q)
            }
        }

        internal fun mergeSearchPages(primary: TopicListPage, secondary: TopicListPage?): TopicListPage {
            if (secondary == null || secondary.topics.isEmpty()) return primary
            val seen = primary.topics.mapTo(mutableSetOf()) { it.tid }
            val extra = secondary.topics.filter { seen.add(it.tid) }
            if (extra.isEmpty()) return primary
            return primary.copy(topics = primary.topics + extra)
        }
    }
}
