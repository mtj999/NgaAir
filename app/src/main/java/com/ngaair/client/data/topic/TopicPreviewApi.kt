package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

/**
 * 列表缩略图：只读一页详情 JSON，从一楼附件抽最多 [maxCount] 张小图 URL。
 * 不解析正文 UBB，不拉原图。
 */
class TopicPreviewApi {

    suspend fun fetchPreviewUrls(tid: String, maxCount: Int = MAX_PREVIEW): List<String> =
        withContext(Dispatchers.IO) {
            require(tid.isNotBlank()) { "缺少帖子 id" }
            val url = NgaUrls.READ.toHttpUrl().newBuilder()
                .addQueryParameter("tid", tid)
                .addQueryParameter("page", "1")
                .addQueryParameter("__output", "8")
                .addQueryParameter("noprefix", "")
                .addQueryParameter("v2", "")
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
                if (!response.isSuccessful || text.isBlank()) return@withContext emptyList()
                parseFirstFloorThumbs(text, maxCount)
            }
        }

    companion object {
        private const val MAX_PREVIEW = 3
        private val IMAGE_EXT = Regex("""\.(jpe?g|png|gif|webp)(\?.*)?$""", RegexOption.IGNORE_CASE)

        fun parseFirstFloorThumbs(raw: String, maxCount: Int = MAX_PREVIEW): List<String> {
            val root = runCatching { NgaJson.parseObject(raw) }.getOrNull() ?: return emptyList()
            if (NgaJson.firstErrorMessage(root) != null) return emptyList()
            val data = root.optJSONObject("data") ?: root
            val attachBase = data.optJSONObject("__GLOBAL")
                ?.optString("_ATTACH_BASE_VIEW")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { host ->
                    if (host.startsWith("http")) host.trimEnd('/') + "/"
                    else "https://${host.trimEnd('/')}/"
                }
                ?: NgaUrls.ATTACH_BASE

            val rows = data.optJSONObject("__R") ?: return emptyList()
            val first = firstFloor(rows) ?: return emptyList()
            return parseAttachUrls(first.optJSONObject("attachs"), attachBase, maxCount)
        }

        private fun firstFloor(rows: JSONObject): JSONObject? {
            rows.optJSONObject("0")?.let { return it }
            val names = rows.names() ?: return null
            var best: JSONObject? = null
            var bestLou = Int.MAX_VALUE
            for (i in 0 until names.length()) {
                val item = rows.optJSONObject(names.optString(i)) ?: continue
                val lou = item.optInt("lou", Int.MAX_VALUE)
                if (lou < bestLou) {
                    bestLou = lou
                    best = item
                }
            }
            return best
        }

        private fun parseAttachUrls(
            attachs: JSONObject?,
            attachBase: String,
            maxCount: Int,
        ): List<String> {
            if (attachs == null) return emptyList()
            val names = attachs.names() ?: return emptyList()
            val out = ArrayList<String>(maxCount.coerceAtMost(MAX_PREVIEW))
            for (i in 0 until names.length()) {
                if (out.size >= maxCount) break
                val item = attachs.optJSONObject(names.optString(i)) ?: continue
                val path = item.optString("attachurl").trim()
                    .ifBlank { item.optString("url").trim() }
                if (path.isBlank() || !IMAGE_EXT.containsMatchIn(path)) continue
                val full = resolveAttachUrl(path, attachBase) ?: continue
                out += NgaUrls.toThumbJpg(full)
            }
            return out
        }

        private fun resolveAttachUrl(path: String, attachBase: String): String? =
            NgaUrls.resolveAttachmentUrl(path, attachBase)

    }
}
