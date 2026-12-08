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
 * 楼层赞/踩。
 * nuke.php?__lib=topic_recommend&__act=add&tid&pid&value=±1
 */
class TopicRecommendApi {

    /**
     * @param value 1=赞，-1=踩
     * @return 本次操作带来的分数变化（可正可负；再点同向常为反向抵消）
     */
    suspend fun vote(tid: String, pid: String, value: Int): Int = withContext(Dispatchers.IO) {
        require(tid.isNotBlank()) { "缺少帖子 id" }
        require(value == 1 || value == -1) { "value 只能是 1 或 -1" }
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "topic_recommend")
            .addQueryParameter("__act", "add")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val form = FormBody.Builder()
            .add("tid", tid)
            .add("pid", pid.ifBlank { "0" })
            .add("value", value.toString())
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
                throw IllegalStateException("赞踩请求失败 HTTP ${response.code}")
            }
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
            parseDelta(root)
        }
    }

    private fun parseDelta(root: JSONObject): Int {
        val data = root.opt("data")
        when (data) {
            is Number -> return data.toInt()
            is String -> return data.trim().toIntOrNull() ?: 0
            is JSONObject -> {
                // 常见：data["1"] 或 data["0"] 为 delta 字符串
                listOf("1", "0", "delta").forEach { key ->
                    if (!data.has(key) || data.isNull(key)) return@forEach
                    when (val v = data.get(key)) {
                        is Number -> return v.toInt()
                        is String -> v.trim().toIntOrNull()?.let { return it }
                    }
                }
            }
        }
        return 0
    }
}
