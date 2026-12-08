package com.ngaair.client.data.media

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.ngaair.client.data.network.NgaHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

/** 把网络图片写入系统相册（MediaStore），不预申请存储权限。 */
object ImageGallerySaver {

    suspend fun save(context: Context, url: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Referer", "https://bbs.nga.cn/")
                .build()
            NgaHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("下载失败 HTTP ${response.code}")
                }
                val bytes = response.body?.bytes()
                    ?: throw IOException("空响应")
                val mime = response.body?.contentType()?.toString()
                    ?.substringBefore(';')
                    ?.trim()
                    ?.ifBlank { null }
                    ?: guessMime(url)
                val name = buildFileName(url, mime)
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/NGA")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("无法创建相册条目")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IOException("无法写入相册")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            }
        }
    }

    private fun guessMime(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".png") -> "image/png"
            path.endsWith(".gif") -> "image/gif"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".bmp") -> "image/bmp"
            else -> "image/jpeg"
        }
    }

    private fun buildFileName(url: String, mime: String): String {
        val base = url.substringBefore('?').substringAfterLast('/')
            .ifBlank { "nga_${System.currentTimeMillis()}" }
        if (base.contains('.')) return base
        val ext = when (mime) {
            "image/png" -> "png"
            "image/gif" -> "gif"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        return "$base.$ext"
    }
}
