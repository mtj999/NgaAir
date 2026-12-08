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
 * 举报楼层。
 * nuke.php?__lib=log_post&__act=report&raw=3 ，表单 tid / pid / info。
 * 类型文案写入 info（接口无单独 type 字段）。
 */
class ReportApi {

    /**
     * @param type 举报类型（必选）
     * @param reason 补充理由（可空）
     * @return 服务端提示文案；无明确文案时返回默认成功语。
     */
    suspend fun report(
        tid: String,
        pid: String,
        type: String,
        reason: String = "",
    ): String = withContext(Dispatchers.IO) {
        require(tid.isNotBlank()) { "缺少帖子 id" }
        val cleanPid = pid.trim()
        require(cleanPid.isNotEmpty() && cleanPid != "0") { "缺少楼层 pid" }
        val typeTrim = type.trim()
        require(typeTrim.isNotEmpty()) { "请选择举报类型" }
        val reasonTrim = reason.trim()
        val info = if (reasonTrim.isEmpty()) typeTrim else "$typeTrim\n$reasonTrim"

        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "log_post")
            .addQueryParameter("__act", "report")
            .addQueryParameter("raw", "3")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()
        val form = FormBody.Builder()
            .add("tid", tid.trim())
            .add("pid", cleanPid)
            .add("info", info)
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
                throw IllegalStateException("举报失败 HTTP ${response.code}")
            }
            val root = runCatching { NgaJson.parseObject(text) }.getOrNull()
            if (root != null) {
                NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
                firstDataMessage(root)?.let { return@withContext it }
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("举报失败 HTTP ${response.code}")
            }
            "举报已提交"
        }
    }

    private fun firstDataMessage(root: JSONObject): String? {
        val data = root.opt("data") ?: return null
        when (data) {
            is String -> return data.trim().takeIf { it.isNotBlank() }
            is JSONObject -> {
                listOf("0", "1", "msg", "info").forEach { key ->
                    data.optString(key).trim().takeIf { it.isNotBlank() }?.let { return it }
                }
                val keys = data.keys()
                while (keys.hasNext()) {
                    val v = data.optString(keys.next()).trim()
                    if (v.isNotBlank()) return v
                }
            }
        }
        return null
    }

    companion object {
        /** 与官方举报页选项对齐。 */
        val TYPES = listOf(
            "不友善的发言",
            "政治敏感内容",
            "违规广告",
            "无关/无意义的内容",
            "敏感/不合适的内容",
            "误导性的标题/内容",
            "未证实的内容",
        )
    }
}
