package com.ngaair.client.data.user

import com.ngaair.client.data.HtmlEntities
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * 关注用户。
 * nuke.php?__lib=follow_v2&__act=follow&type=1|8&id=uid
 * 列表：get_follow / get_follow_by（粉丝）
 */
class FollowApi {

    data class FollowUser(
        val uid: String,
        val name: String = "",
    )

    suspend fun follow(uid: String) = mutate(uid = uid, type = TYPE_FOLLOW)

    suspend fun unfollow(uid: String) = mutate(uid = uid, type = TYPE_UNFOLLOW)

    /** 扫前几页关注列表，判断是否已关注该用户。 */
    suspend fun isFollowing(uid: String, maxPages: Int = 3): Boolean = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext false
        for (page in 1..maxPages.coerceAtLeast(1)) {
            val users = fetchUserPage(act = "get_follow", page = page)
            if (users.any { it.uid == uid }) return@withContext true
            if (users.isEmpty()) break
        }
        false
    }

    suspend fun listFollowing(page: Int): List<FollowUser> = withContext(Dispatchers.IO) {
        fetchUserPage(act = "get_follow", page = page.coerceAtLeast(1))
    }

    /** 粉丝列表：follow_v2 / get_follow_by。 */
    suspend fun listFans(page: Int): List<FollowUser> = withContext(Dispatchers.IO) {
        fetchUserPage(act = "get_follow_by", page = page.coerceAtLeast(1), throwOnError = true)
    }

    private suspend fun mutate(uid: String, type: Int) = withContext(Dispatchers.IO) {
        require(uid.isNotBlank()) { "缺少用户 id" }
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "follow_v2")
            .addQueryParameter("__act", "follow")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val form = FormBody.Builder()
            .add("type", type.toString())
            .add("id", uid)
            .build()
        val request = Request.Builder()
            .url(url)
            .post(form)
            .header("Referer", NgaUrls.BASE)
            .header("X-Requested-With", "XMLHttpRequest")
            .build()
        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            if (!response.isSuccessful && text.isBlank()) {
                throw IllegalStateException("关注请求失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        }
    }

    private fun fetchUserPage(
        act: String,
        page: Int,
        throwOnError: Boolean = false,
    ): List<FollowUser> {
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "follow_v2")
            .addQueryParameter("__act", act)
            .addQueryParameter("page", page.toString())
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val request = Request.Builder()
            .url(url)
            .post(FormBody.Builder().build())
            .header("Referer", NgaUrls.BASE)
            .build()
        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            if (!response.isSuccessful && text.isBlank()) {
                if (throwOnError) throw IllegalStateException("列表请求失败 HTTP ${response.code}")
                return emptyList()
            }
            val root = runCatching { NgaJson.parseObject(text) }.getOrNull()
            if (root == null) {
                if (throwOnError) throw IllegalStateException("列表解析失败")
                return emptyList()
            }
            val err = NgaJson.firstErrorMessage(root)
            if (err != null) {
                if (throwOnError) throw IllegalStateException(err)
                return emptyList()
            }
            return extractUsers(root.opt("data"))
        }
    }

    private fun extractUsers(node: Any?): List<FollowUser> {
        val byUid = linkedMapOf<String, FollowUser>()
        fun walk(v: Any?) {
            when (v) {
                is JSONObject -> {
                    val uid = when {
                        v.has("uid") && !v.isNull("uid") -> v.opt("uid").toString().trim()
                        v.has("id") && !v.isNull("id") -> v.opt("id").toString().trim()
                        else -> ""
                    }
                    if (uid.isNotBlank() && uid != "0" && uid.all { it.isDigit() || it == '-' }) {
                        val name = sequenceOf("username", "user_name", "uname", "name")
                            .map { key ->
                                if (v.has(key) && !v.isNull(key)) {
                                    HtmlEntities.decode(v.opt(key).toString().trim())
                                } else {
                                    ""
                                }
                            }
                            .firstOrNull { it.isNotBlank() }
                            .orEmpty()
                        val prev = byUid[uid]
                        if (prev == null || (prev.name.isBlank() && name.isNotBlank())) {
                            byUid[uid] = FollowUser(uid = uid, name = name)
                        }
                    }
                    val keys = v.keys()
                    while (keys.hasNext()) walk(v.opt(keys.next()))
                }
                is JSONArray -> {
                    for (i in 0 until v.length()) walk(v.opt(i))
                }
            }
        }
        walk(node)
        return byUid.values.toList()
    }

    companion object {
        private const val TYPE_FOLLOW = 1
        private const val TYPE_UNFOLLOW = 8
    }
}
