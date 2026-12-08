package com.ngaair.client.data.topic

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

data class GiftItem(
    val id: String,
    val name: String,
    val icon: String = "",
    val price: Int = 0,
    /** 1=铜币，其它按 N币展示。 */
    val currencyType: Int = 2,
    val type: Int = 5,
)

/**
 * 送礼。
 * app_api.php?__lib=gift&__act=list|send
 */
class GiftApi {

    suspend fun listGifts(): List<GiftItem> = withContext(Dispatchers.IO) {
        val url = "${NgaUrls.BASE}app_api.php".toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "gift")
            .addQueryParameter("__act", "list")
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
                throw IllegalStateException("礼物列表失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
            parseGiftList(root.opt("data") ?: root)
        }
    }

    suspend fun send(
        tid: String,
        pid: String,
        giftId: String,
        toUid: String,
        toUserName: String = "",
    ) = withContext(Dispatchers.IO) {
        require(tid.isNotBlank()) { "缺少帖子 id" }
        require(giftId.isNotBlank()) { "请选择礼物" }
        require(toUid.isNotBlank()) { "缺少收礼人" }
        val url = "${NgaUrls.BASE}app_api.php".toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "gift")
            .addQueryParameter("__act", "send")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val form = FormBody.Builder()
            .add("tid", tid)
            .add("pid", pid.ifBlank { "0" })
            .add("id", giftId)
            .add("userid", toUid)
            .add("username", toUserName)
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
                throw IllegalStateException("送礼失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        }
    }

    private fun parseGiftList(node: Any?): List<GiftItem> {
        val out = mutableListOf<GiftItem>()
        fun addObj(obj: JSONObject) {
            val id = when (val v = obj.opt("id")) {
                is Number -> v.toLong().toString()
                is String -> v.trim()
                else -> ""
            }
            if (id.isBlank()) return
            out += GiftItem(
                id = id,
                name = HtmlEntities.decode(obj.optString("name")).trim().ifBlank { "礼物" },
                icon = obj.optString("icon").trim(),
                price = when (val v = obj.opt("price")) {
                    is Number -> v.toInt()
                    is String -> v.toIntOrNull() ?: 0
                    else -> 0
                },
                currencyType = obj.optInt("currency_type", 2),
                type = obj.optInt("type", 5),
            )
        }
        fun walk(v: Any?) {
            when (v) {
                is JSONArray -> {
                    for (i in 0 until v.length()) {
                        val item = v.opt(i)
                        if (item is JSONObject) addObj(item) else walk(item)
                    }
                }
                is JSONObject -> {
                    if (v.has("id") && (v.has("name") || v.has("price") || v.has("icon"))) {
                        addObj(v)
                        return
                    }
                    val keys = v.keys()
                    while (keys.hasNext()) walk(v.opt(keys.next()))
                }
            }
        }
        walk(node)
        return out.distinctBy { it.id }
    }
}
