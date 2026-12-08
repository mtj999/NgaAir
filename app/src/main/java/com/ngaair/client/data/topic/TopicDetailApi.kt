package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHtmlMessage
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/** 拉取帖子楼层：read.php 整页，解析后供 Compose 详情使用。 */
class TopicDetailApi {

    suspend fun fetchPage(
        tid: String,
        page: Int,
        pid: String? = null,
        onlyLouZero: Boolean = false,
    ): TopicDetailPage = withContext(Dispatchers.IO) {
        val pageNum = page.coerceAtLeast(1)
        val cleanPid = pid?.trim().orEmpty().let { if (it.isEmpty() || it == "0") "" else it }
        require(tid.isNotBlank() || cleanPid.isNotEmpty()) { "缺少帖子 id" }
        val url = NgaUrls.READ.toHttpUrl().newBuilder()
            .apply {
                if (tid.isNotBlank()) addQueryParameter("tid", tid)
                // 注意：带 pid 时服务端常返回「单楼页」；整页浏览请只传 page
                if (cleanPid.isEmpty() && pageNum > 1) {
                    addQueryParameter("page", pageNum.toString())
                }
                if (cleanPid.isNotEmpty()) addQueryParameter("pid", cleanPid)
            }
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Referer", NgaUrls.BASE)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .header("Accept-Charset", "GBK,utf-8;q=0.7")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val charset = response.body?.contentType()?.charset()?.name()
            val text = NgaJson.decodeBytes(
                response.body?.bytes() ?: ByteArray(0),
                contentTypeCharset = charset ?: "GBK",
            )
            if (text.isBlank()) {
                throw IllegalStateException(
                    if (response.isSuccessful) "帖子内容为空"
                    else "帖子详情请求失败 HTTP ${response.code}",
                )
            }
            if (!response.isSuccessful) {
                // 锁定不可视等：403 正文里有「此帖子被锁定」，别只甩 HTTP 码
                throw IllegalStateException(
                    NgaHtmlMessage.firstErrorInfo(text)
                        ?: "帖子详情请求失败 HTTP ${response.code}",
                )
            }
            try {
                TopicReadPageParser.parse(
                    html = text,
                    page = pageNum,
                    tidHint = tid,
                    onlyLouZero = onlyLouZero,
                )
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() && it.length <= 120 }
                    ?: NgaJson.shortParseError(e, text.take(200))
                throw IllegalStateException(msg, e)
            }
        }
    }

    /**
     * 按 pid 取单楼：read.php?tid=&pid= 后在页内匹配；
     * 匹配不到时若页内仅一楼则用该楼（单回复页）。
     */
    suspend fun fetchFloorByPid(tid: String, pid: String): TopicFloor? {
        val cleanPid = pid.trim()
        if (cleanPid.isBlank() || cleanPid == "0") return null
        val page = fetchPage(tid = tid, page = 1, pid = cleanPid)
        return page.floors.firstOrNull { it.pid.trim() == cleanPid }
            ?: page.floors.singleOrNull()
    }
}
