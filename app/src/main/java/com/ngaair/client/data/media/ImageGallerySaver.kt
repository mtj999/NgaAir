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

/**
 * 把网络图片写入系统相册（MediaStore）。
 * 仅 Android 10+（API 29）：走 RELATIVE_PATH / IS_PENDING，无需存储权限。
 * 更低版本直接失败并提示（本应用不申请 WRITE_EXTERNAL_STORAGE）。
 */
object ImageGallerySaver {

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    suspend fun save(context: Context, url: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isSupported()) {
            return@withContext Result.failure(
                UnsupportedOperationException("保存图片需要 Android 10 及以上"),
            )
        }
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
                val body = response.body ?: throw IOException("空响应")
                val mime = body.contentType()?.toString()
                    ?.substringBefore(';')
                    ?.trim()
                    ?.ifBlank { null }
                    ?: guessMime(url)
                val name = buildFileName(url, mime)
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/NGA")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("无法创建相册条目")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        body.byteStream().use { input -> input.copyTo(out) }
                        out.flush()
                    } ?: throw IOException("无法写入相册")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Unit
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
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
