package com.ngaair.client.data.forum

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 版块目录本地源：
 * - APK 内置 [ASSET_NAME]（首次安装即有）
 * - 手动刷新后写入 [FILE_NAME]，之后优先读这份
 * 不负责网络；不按时间自动过期。
 */
class ForumCatalogCache(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)

    suspend fun read(): ForumCatalog? = withContext(Dispatchers.IO) {
        val text = readRaw() ?: return@withContext null
        runCatching { ForumCatalogParser.parse(text) }.getOrNull()
    }

    /** 优先 files（手动刷新结果），否则 assets 内置。 */
    suspend fun readRaw(): String? = withContext(Dispatchers.IO) {
        if (file.isFile && file.length() > 0L) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { return@withContext it }
        }
        runCatching {
            appContext.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** 手动刷新成功后覆盖本地可写副本。 */
    suspend fun write(rawJson: String) = withContext(Dispatchers.IO) {
        if (rawJson.isBlank()) return@withContext
        runCatching {
            file.writeText(rawJson, Charsets.UTF_8)
        }
    }

    companion object {
        private const val FILE_NAME = "forum_catalog.json"
        private const val ASSET_NAME = "forum_catalog.json"
    }
}
