package com.ngaair.client.data.topic

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

/**
 * 子版块是否混入父版主题列表。
 * nuke.php `__lib=user_option` `__act=set` `info=add_to_block_tids`
 * 显示：`del=filterId`；隐藏：`add=filterId`。
 */
class SubforumFilterApi {

    suspend fun setShown(
        parentFid: String,
        filterId: String,
        shown: Boolean,
    ) = withContext(Dispatchers.IO) {
        require(parentFid.isNotBlank()) { "父版 fid 无效" }
        require(filterId.isNotBlank()) { "子版筛选 id 无效" }

        val url = NgaUrls.NUKE.toHttpUrl().newBuilder()
            .addQueryParameter("__lib", "user_option")
            .addQueryParameter("__act", "set")
            .addQueryParameter("__output", "8")
            .addQueryParameter("__inchst", "UTF8")
            .build()

        val form = FormBody.Builder()
            .add("fid", parentFid)
            .add("type", "1")
            .add("info", "add_to_block_tids")
            .add(if (shown) "del" else "add", filterId)

        val request = Request.Builder()
            .url(url)
            .post(form.build())
            .header("Referer", NgaUrls.BASE)
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("子版块设置失败 HTTP ${response.code}")
            }
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            val root = NgaJson.parseObject(text)
            NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }
        }
    }
}
