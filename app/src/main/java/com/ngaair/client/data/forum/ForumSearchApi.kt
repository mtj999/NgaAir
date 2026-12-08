package com.ngaair.client.data.forum

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** 全站版块关键词搜索：forum.php?key=…（需登录会话）。 */
class ForumSearchApi {

    suspend fun search(key: String): List<Forum> = withContext(Dispatchers.IO) {
        val q = key.trim()
        require(q.isNotEmpty()) { "请输入关键词" }

        val url = NgaUrls.FORUM.toHttpUrl().newBuilder()
            .addQueryParameter("key", q)
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF-8")
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Referer", NgaUrls.BASE)
            .header("Accept", "*/*")
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(
                response.body?.bytes() ?: ByteArray(0),
                contentTypeCharset = response.body?.contentType()?.charset()?.name(),
            )
            if (text.isBlank()) {
                throw IllegalStateException(
                    if (response.isSuccessful) "版块搜索为空"
                    else "版块搜索失败 HTTP ${response.code}",
                )
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { msg ->
                throw IllegalStateException(msg.substringAfter(':').trim().ifBlank { msg })
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("版块搜索失败 HTTP ${response.code}")
            }
            collectForums(root.opt("data")).distinctBy { it.key }
        }
    }

    /** 递归收集带 name + fid/stid 的节点（深度有限，避免乱扫整包）。 */
    private fun collectForums(node: Any?, depth: Int = 0): List<Forum> {
        if (node == null || node == JSONObject.NULL || depth > 4) return emptyList()
        return when (node) {
            is JSONObject -> {
                val self = ForumCatalogParser.parseForum(node, ForumIcons.DEFAULT_BASE)
                val children = buildList {
                    val names = node.names() ?: return@buildList
                    for (i in 0 until names.length()) {
                        val key = names.optString(i)
                        if (key.isNullOrBlank()) continue
                        addAll(collectForums(node.opt(key), depth + 1))
                    }
                }
                if (self != null) listOf(self) + children else children
            }
            is JSONArray -> buildList {
                for (i in 0 until node.length()) {
                    addAll(collectForums(node.opt(i), depth + 1))
                }
            }
            else -> emptyList()
        }
    }
}
