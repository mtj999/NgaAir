package com.ngaair.client.data.forum

import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.nio.charset.Charset

data class ForumCatalogFetch(
    val catalog: ForumCatalog,
    val rawJson: String,
)

/** 拉取站点版块目录。 */
class ForumCatalogApi {

    suspend fun fetchCatalog(): ForumCatalogFetch = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(NgaUrls.FORUM_CATEGORY)
            .get()
            .header("Referer", NgaUrls.BASE)
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("版块目录请求失败 HTTP ${response.code}")
            }
            val bytes = response.body?.bytes() ?: ByteArray(0)
            if (bytes.isEmpty()) {
                throw IllegalStateException("版块目录为空")
            }
            val text = decodeBody(bytes)
            ForumCatalogFetch(
                catalog = ForumCatalogParser.parse(text),
                rawJson = text,
            )
        }
    }

    private fun decodeBody(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        if (utf8.contains("\"result\"") || utf8.contains("\"code\"")) {
            return utf8
        }
        val gbk = Charset.forName("GBK")
        return String(bytes, gbk)
    }
}
