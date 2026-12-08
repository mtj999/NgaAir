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
import org.json.JSONObject

/** 用户资料：展示用昵称与主页字段走 ucp，不解析护照 Cookie。 */
class UserProfileApi {

    suspend fun fetchUserName(uid: String): String? = withContext(Dispatchers.IO) {
        fetchProfile(uid)?.userName?.takeIf { it.isNotBlank() }
    }

    suspend fun fetchProfile(uid: String): UserProfile? = withContext(Dispatchers.IO) {
        if (uid.isBlank()) return@withContext null
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "ucp")
            .addQueryParameter("__act", "get")
            .addQueryParameter("uid", uid)
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val request = Request.Builder()
            .url(url)
            .post(FormBody.Builder().build())
            .header("Referer", NgaUrls.BASE)
            .build()
        NgaHttp.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { return@withContext null }
            val user = root.optJSONObject("data")?.optJSONObject("0") ?: return@withContext null
            parseUser(user, uid)
        }
    }

    private fun parseUser(user: JSONObject, fallbackUid: String): UserProfile {
        val uid = scalar(user, "uid").orEmpty().ifBlank { fallbackUid }
        val name = HtmlEntities.decode(user.optString("username")).trim()
        val fameRaw = when (val v = user.opt("rvrc") ?: user.opt("fame")) {
            is Number -> v.toFloat()
            is String -> v.toFloatOrNull() ?: 0f
            else -> 0f
        }
        val fame = fameRaw / 10f
        val avatarRaw = user.optString("avatar").ifBlank { user.optString("avatar_url") }
        val vipRaw = scalar(user, "vip").orEmpty()
        val isVip = vipRaw.isNotBlank() &&
            vipRaw != "0" &&
            !vipRaw.equals("null", ignoreCase = true) &&
            (vipRaw.toLongOrNull() ?: 1L) > 0L
        // _admin/_super/_greater/_lesser：无权限时常下发 0，不能当「有字段」就算管理
        val isAdmin = listOf("_admin", "_super", "_greater", "_lesser")
            .any { key -> truthyFlag(user, key) }
        val muteStatus = scalar(user, "mute_status").orEmpty()
        val buffs = user.optString("buffs")
        val muted = (muteStatus.isNotBlank() && muteStatus != "0") ||
            buffs.contains("\"105\"") ||
            buffs.contains(":105") ||
            Regex("""\b105\b""").containsMatchIn(buffs)
        val sign = HtmlEntities.decode(
            user.optString("sign").ifBlank { user.optString("signature") },
        ).trim()
        return UserProfile(
            uid = uid,
            userName = name.ifBlank { "UID$uid" },
            group = HtmlEntities.decode(user.optString("group")).trim()
                .ifBlank { HtmlEntities.decode(user.optString("member")).trim() },
            fame = fame,
            postCount = intField(user, "posts", "postnum"),
            money = intField(user, "money"),
            avatarUrl = AvatarUrls.resolve(avatarRaw, uid),
            title = HtmlEntities.decode(user.optString("title")).trim(),
            regDateSec = when (val v = user.opt("regdate")) {
                is Number -> v.toLong()
                is String -> v.toLongOrNull() ?: 0L
                else -> 0L
            },
            ipLoc = HtmlEntities.decode(user.optString("ipLoc")).trim(),
            followNum = intField(user, "follow_num"),
            followByNum = intField(user, "follow_by_num"),
            likeCount = intField(user, "count_like"),
            giftCount = intField(user, "count_gift"),
            isVip = isVip,
            isAdmin = isAdmin,
            muted = muted,
            signature = sign,
        )
    }

    private fun intField(obj: JSONObject, vararg keys: String): Int {
        for (key in keys) {
            when (val v = obj.opt(key)) {
                is Number -> return v.toInt()
                is String -> v.toIntOrNull()?.let { return it }
            }
        }
        return 0
    }

    private fun scalar(obj: JSONObject?, key: String): String? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        return when (val v = obj.get(key)) {
            is Number -> v.toLong().toString()
            is String -> v.trim().takeIf { it.isNotEmpty() }
            else -> v.toString().trim().takeIf { it.isNotEmpty() }
        }
    }

    /** 权限位：1/true 为真；缺省、0、"0"、空串为假。 */
    private fun truthyFlag(obj: JSONObject, key: String): Boolean {
        if (!obj.has(key) || obj.isNull(key)) return false
        return when (val v = obj.opt(key)) {
            is Number -> v.toInt() != 0
            is Boolean -> v
            is String -> {
                val t = v.trim()
                t.isNotEmpty() &&
                    t != "0" &&
                    !t.equals("null", ignoreCase = true) &&
                    !t.equals("false", ignoreCase = true)
            }
            else -> false
        }
    }
}
