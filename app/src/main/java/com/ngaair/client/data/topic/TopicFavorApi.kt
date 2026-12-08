package com.ngaair.client.data.topic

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
 * 主题收藏与收藏夹。
 * nuke.php?__lib=topic_favor_v2&__act=add|del|list_folder|new_folder
 * 列表：thread.php?favor=&page=
 */
class TopicFavorApi {

    suspend fun add(tid: String, folder: String = "") = withContext(Dispatchers.IO) {
        post(act = "add", tidKey = "tid", tid = tid, folder = folder)
    }

    suspend fun remove(tid: String, folder: String = "") = withContext(Dispatchers.IO) {
        post(act = "del", tidKey = "tidarray", tid = tid, folder = folder)
    }

    /**
     * 收藏主题列表。
     * @param folder 收藏夹 id，空串为默认夹。
     */
    suspend fun list(page: Int, folder: String = ""): TopicListPage = withContext(Dispatchers.IO) {
        val pageNum = page.coerceAtLeast(1)
        val url = NgaUrls.THREAD.toHttpUrl().newBuilder()
            .addQueryParameter("favor", folder)
            .addQueryParameter("page", pageNum.toString())
            .addQueryParameter("lite", "js")
            .addQueryParameter("noprefix", "")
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
                    if (response.isSuccessful) "收藏列表为空"
                    else "收藏列表请求失败 HTTP ${response.code}",
                )
            }
            if (!response.isSuccessful) {
                val root = runCatching { NgaJson.parseObject(text) }.getOrNull()
                val msg = root?.let { NgaJson.firstErrorMessage(it) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.ifBlank { null }
                throw IllegalStateException(msg ?: "收藏列表请求失败 HTTP ${response.code}")
            }
            TopicListParser.parse(text, pageNum)
        }
    }

    /** 收藏夹列表；始终保证有一项默认夹（id 空串）。 */
    suspend fun listFolders(): List<TopicFavorFolder> = withContext(Dispatchers.IO) {
        // nuke topic_favor_v2 与其它 act 一样走 POST；GET 会回「请求错误」
        val root = nukePost(
            act = "list_folder",
            form = mapOf("page" to "1"),
        )
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        val map = root.optJSONObject("data")?.optJSONObject("0")
            ?: root.optJSONObject("0")
        val folders = mutableListOf<TopicFavorFolder>()
        if (map != null) {
            val names = map.names()
            if (names != null) {
                for (i in 0 until names.length()) {
                    val child = map.optJSONObject(names.optString(i)) ?: continue
                    parseFolder(child)?.let { folders += it }
                }
            }
        }
        ensureDefaultFolder(folders)
    }

    suspend fun createFolder(name: String): String = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "收藏夹名称不能为空" }
        val root = nukePost(
            act = "new_folder",
            form = mapOf("name" to trimmed, "opt" to "0"),
        )
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        val data = root.optJSONObject("data") ?: root
        scalar(data, "1")
            ?: scalar(data, "0")
            ?: scalar(data, "id")
            ?: ""
    }

    /** 简单判定：拉默认收藏夹第 1 页，看是否含 tid。 */
    suspend fun isFavored(tid: String): Boolean = withContext(Dispatchers.IO) {
        if (tid.isBlank()) return@withContext false
        runCatching {
            list(page = 1, folder = "").topics.any { it.tid == tid }
        }.getOrDefault(false)
    }

    private fun ensureDefaultFolder(folders: List<TopicFavorFolder>): List<TopicFavorFolder> {
        val hasDefault = folders.any { it.isDefault || it.id.isBlank() }
        val withDefault = if (hasDefault) {
            folders.map { f ->
                if (f.isDefault) f.copy(id = "") else f
            }
        } else {
            listOf(TopicFavorFolder(id = "", name = "默认收藏夹", isDefault = true)) + folders
        }
        return withDefault.sortedByDescending { it.isDefault }
    }

    private fun parseFolder(obj: JSONObject): TopicFavorFolder? {
        val id = scalar(obj, "id").orEmpty()
        val name = obj.optString("name").trim()
        if (name.isBlank() && id.isBlank()) return null
        val count = when (val v = obj.opt("length") ?: obj.opt("count")) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: 0
            else -> 0
        }
        val isDefault = obj.has("default") && !obj.isNull("default")
        return TopicFavorFolder(
            id = if (isDefault) "" else id,
            name = name.ifBlank { if (isDefault) "默认收藏夹" else "收藏夹" },
            topicCount = count,
            isDefault = isDefault || id.isBlank(),
        )
    }

    private fun post(act: String, tidKey: String, tid: String, folder: String) {
        require(tid.isNotBlank()) { "缺少帖子 id" }
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "topic_favor_v2")
            .addQueryParameter("__act", act)
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()

        val form = FormBody.Builder()
            .add(tidKey, tid)
            .add("folder", folder)
            .build()

        val request = Request.Builder()
            .url(url)
            .post(form)
            .header("Referer", NgaUrls.BASE)
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            if (!response.isSuccessful) {
                throw IllegalStateException("收藏请求失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        }
    }

    private fun nukePost(act: String, form: Map<String, String>): JSONObject {
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "topic_favor_v2")
            .addQueryParameter("__act", act)
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .addQueryParameter("raw", "3")
            .build()
        val body = FormBody.Builder()
        form.forEach { (k, v) -> body.add(k, v) }
        val request = Request.Builder()
            .url(url)
            .post(body.build())
            .header("Referer", NgaUrls.BASE)
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            if (!response.isSuccessful) {
                throw IllegalStateException("收藏夹请求失败 HTTP ${response.code}")
            }
            return NgaJson.parseObject(text)
        }
    }

    private fun scalar(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return when (val v = obj.opt(key)) {
            is Number -> v.toString()
            is String -> v.trim().takeIf { it.isNotEmpty() }
            else -> obj.optString(key).trim().takeIf { it.isNotEmpty() }
        }
    }
}
