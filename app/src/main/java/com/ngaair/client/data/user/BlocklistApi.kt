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

/**
 * 帖内屏蔽用户（关键字/用户屏蔽配置）。
 * get_block_word / set_block_word，data 形如：
 * 1\n{关键字}\n{用户，空格分隔，uid 或 uid/用户名}
 */
class BlocklistApi {

    data class BlockConfig(
        val raw: String,
        val keywords: String,
        val users: List<BlockedUser>,
    )

    data class BlockedUser(
        val uid: String,
        val name: String = "",
    )

    suspend fun fetch(selfUid: String): BlockConfig = withContext(Dispatchers.IO) {
        require(selfUid.isNotBlank()) { "未登录" }
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "ucp")
            .addQueryParameter("__act", "get_block_word")
            .addQueryParameter("uid", selfUid)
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
                throw IllegalStateException("拉取屏蔽列表失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
            val data0 = root.optJSONObject("data")?.opt("0")?.toString().orEmpty()
            parseConfig(data0)
        }
    }

    suspend fun addUser(selfUid: String, uid: String, userName: String) = withContext(Dispatchers.IO) {
        val cfg = fetch(selfUid)
        if (cfg.users.any { it.uid == uid }) return@withContext
        val nextUsers = cfg.users + BlockedUser(uid = uid, name = userName)
        save(selfUid, cfg.copy(users = nextUsers))
    }

    suspend fun removeUser(selfUid: String, uid: String) = withContext(Dispatchers.IO) {
        val cfg = fetch(selfUid)
        val nextUsers = cfg.users.filterNot { it.uid == uid }
        if (nextUsers.size == cfg.users.size) return@withContext
        save(selfUid, cfg.copy(users = nextUsers))
    }

    private fun save(selfUid: String, cfg: BlockConfig) {
        val data = buildString {
            append("1\n")
            append(cfg.keywords)
            append('\n')
            append(
                cfg.users.joinToString(" ") { u ->
                    if (u.name.isNotBlank()) "${u.uid}/${u.name}" else u.uid
                },
            )
        }
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "ucp")
            .addQueryParameter("__act", "set_block_word")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val form = FormBody.Builder()
            .add("uid", selfUid)
            .add("data", data)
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
                throw IllegalStateException("更新屏蔽列表失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        }
    }

    private fun parseConfig(raw: String): BlockConfig {
        val decoded = HtmlEntities.decode(raw).replace("\\n", "\n")
        val parts = decoded.split('\n', limit = 3)
        val keywords = parts.getOrNull(1).orEmpty()
        val userLine = parts.getOrNull(2).orEmpty()
        val users = userLine.split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { token ->
                val slash = token.indexOf('/')
                if (slash > 0) {
                    BlockedUser(
                        uid = token.substring(0, slash).trim(),
                        name = token.substring(slash + 1).trim(),
                    )
                } else {
                    BlockedUser(uid = token, name = "")
                }
            }
            .filter { it.uid.isNotBlank() && it.uid != "0" }
        return BlockConfig(raw = decoded, keywords = keywords, users = users)
    }
}
