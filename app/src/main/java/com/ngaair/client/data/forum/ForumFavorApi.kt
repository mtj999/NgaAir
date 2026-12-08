package com.ngaair.client.data.forum

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

/**
 * 站点账号收藏版块。
 * nuke.php?__lib=forum_favor2&__act=forum_favor
 */
class ForumFavorApi {

    suspend fun listFavorites(): List<Forum> = withContext(Dispatchers.IO) {
        val root = post(action = "get")
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        parseFavoriteList(root)
    }

    suspend fun add(forum: Forum) = withContext(Dispatchers.IO) {
        val id = favorId(forum) ?: throw IllegalArgumentException("版块 id 无效")
        val root = post(action = "add", fid = id)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
    }

    suspend fun remove(forum: Forum) = withContext(Dispatchers.IO) {
        val id = favorId(forum) ?: throw IllegalArgumentException("版块 id 无效")
        val root = post(action = "del", fid = id)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
    }

    private fun favorId(forum: Forum): String? {
        val stid = forum.stid?.takeIf { it.isNotBlank() && it != "0" }
        if (stid != null) return stid
        return forum.fid?.takeIf { it.isNotBlank() }
    }

    private fun post(action: String, fid: String? = null): JSONObject {
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "forum_favor2")
            .addQueryParameter("__act", "forum_favor")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()

        val form = FormBody.Builder().add("action", action)
        if (fid != null) form.add("fid", fid)

        val request = Request.Builder()
            .url(url)
            .post(form.build())
            .header("Referer", NgaUrls.BASE)
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("收藏请求失败 HTTP ${response.code}")
            }
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            return NgaJson.parseObject(text)
        }
    }

    /** data.0 为序号→版块对象的字典。 */
    private fun parseFavoriteList(root: JSONObject): List<Forum> {
        val map = root.optJSONObject("data")?.optJSONObject("0") ?: return emptyList()
        val forums = mutableListOf<Forum>()
        val names = map.names() ?: return emptyList()
        val orderedKeys = buildList {
            for (i in 0 until names.length()) {
                val key = names.optString(i).trim()
                if (key.isNotEmpty()) add(key)
            }
        }.sortedWith(
            compareBy<String> { it.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it },
        )
        for (key in orderedKeys) {
            val child = map.optJSONObject(key) ?: continue
            ForumCatalogParser.parseForum(child, ForumIcons.DEFAULT_BASE)?.let { forums.add(it) }
        }
        return forums.distinctBy { it.key }
    }
}
