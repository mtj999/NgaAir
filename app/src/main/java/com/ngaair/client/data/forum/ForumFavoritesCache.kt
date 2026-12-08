package com.ngaair.client.data.forum

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 「我的收藏」版块磁盘缓存：按 uid 分文件。
 * 冷启动只读盘；手动刷新 / 增删收藏后写盘。日常打开不打网。
 */
class ForumFavoritesCache(context: Context) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME).also { it.mkdirs() }

    suspend fun read(uid: String): List<Forum>? = withContext(Dispatchers.IO) {
        val id = uid.trim()
        if (id.isBlank()) return@withContext null
        val file = fileFor(id)
        if (!file.isFile || file.length() <= 0L) return@withContext null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        runCatching { parse(text) }.getOrNull()
    }

    suspend fun write(uid: String, favorites: List<Forum>) = withContext(Dispatchers.IO) {
        val id = uid.trim()
        if (id.isBlank()) return@withContext
        val arr = JSONArray()
        favorites.forEach { forum ->
            arr.put(
                JSONObject().apply {
                    put("name", forum.name)
                    forum.fid?.let { put("fid", it) }
                    forum.stid?.let { put("stid", it) }
                    if (forum.info.isNotBlank()) put("info", forum.info)
                    forum.iconUrl?.let { put("iconUrl", it) }
                },
            )
        }
        runCatching {
            fileFor(id).writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    suspend fun clear(uid: String) = withContext(Dispatchers.IO) {
        val id = uid.trim()
        if (id.isBlank()) return@withContext
        runCatching { fileFor(id).delete() }
    }

    private fun fileFor(uid: String): File = File(dir, "fav_$uid.json")

    private fun parse(text: String): List<Forum> {
        val arr = JSONArray(text)
        val out = ArrayList<Forum>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            out += Forum(
                fid = obj.optString("fid").trim().takeIf { it.isNotEmpty() },
                stid = obj.optString("stid").trim().takeIf { it.isNotEmpty() },
                name = name,
                info = obj.optString("info").orEmpty(),
                iconUrl = obj.optString("iconUrl").trim().takeIf { it.isNotEmpty() },
            )
        }
        return out
    }

    companion object {
        private const val DIR_NAME = "forum_favorites"
    }
}
