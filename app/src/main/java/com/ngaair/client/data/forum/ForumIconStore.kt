package com.ngaair.client.data.forum

import android.content.Context
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 版块图标本地落盘：`files/forum_icons/`。
 * 有文件直接读；没有才下并写入。清 Coil/cache 不动这里。
 * 下载失败按文件名记一次，进程内不再重试，避免返回社区反复打网。
 * [localFile] 带进程内命中/未命中缓存，避免返回社区时主线程反复 stat。
 * [revision] 新图标落盘后递增，让界面重读本地而不一直卡在占位。
 */
class ForumIconStore(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val dir = File(context.applicationContext.filesDir, DIR_NAME)
    private val gate = Semaphore(PERMITS)
    private val failedNames = ConcurrentHashMap.newKeySet<String>()
    private val hitCache = ConcurrentHashMap<String, File>()
    private val missCache = ConcurrentHashMap.newKeySet<String>()
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun localFile(url: String): File? {
        val file = fileForUrl(url) ?: return null
        val key = file.name
        hitCache[key]?.let { cached ->
            return cached.takeIf { it.isFile && it.length() > 0L }
        }
        if (key in missCache) return null
        val hit = file.takeIf { it.isFile && it.length() > 0L }
        if (hit != null) {
            hitCache[key] = hit
        } else {
            missCache.add(key)
        }
        return hit
    }

    /** 本进程内该 URL 是否已判定下载失败（不再打网）。 */
    fun isDownloadFailed(url: String): Boolean {
        val name = fileForUrl(url)?.name ?: return false
        return name in failedNames
    }

    /** 本地优先；没有则下载写入。失败返回 null（界面可回退占位）。 */
    suspend fun ensureCached(url: String): File? = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return@withContext null
        localFile(trimmed)?.let { return@withContext it }
        val dest = fileForUrl(trimmed) ?: return@withContext null
        if (dest.name in failedNames) return@withContext null
        gate.withPermit {
            localFile(trimmed)?.let { return@withContext it }
            if (dest.name in failedNames) return@withContext null
            val got = downloadTo(trimmed, dest)
            if (got == null) {
                failedNames.add(dest.name)
                missCache.add(dest.name)
            } else {
                missCache.remove(dest.name)
                hitCache[dest.name] = got
                _revision.value = _revision.value + 1
            }
            got
        }
    }

    /** 后台只补还没有的图标，不阻塞目录刷新。 */
    fun prefetchMissing(urls: Collection<String>) {
        val pending = urls.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .filter { localFile(it) == null && !isDownloadFailed(it) }
        if (pending.isEmpty()) return
        scope.launch {
            pending.forEach { url ->
                runCatching { ensureCached(url) }
            }
        }
    }

    private fun downloadTo(url: String, dest: File): File? {
        dir.mkdirs()
        val tmp = File(dir, "${dest.name}.tmp")
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .get()
                .header("Referer", NgaUrls.BASE)
                .header("Accept", "image/*,*/*")
                .build()
            NgaHttp.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body ?: return@runCatching null
                tmp.outputStream().use { out -> body.byteStream().copyTo(out) }
            }
            if (!tmp.isFile || tmp.length() <= 0L) {
                tmp.delete()
                return@runCatching null
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            dest.takeIf { it.isFile && it.length() > 0L }
        }.getOrElse {
            tmp.delete()
            null
        }
    }

    private fun fileForUrl(url: String): File? {
        val name = url.substringAfterLast('/')
            .substringBefore('?')
            .trim()
        val safe = name.replace(UNSAFE, "_")
        if (safe.isBlank() || safe == "." || safe == "..") return null
        return File(dir, safe)
    }

    companion object {
        private const val DIR_NAME = "forum_icons"
        private const val PERMITS = 3
        private val UNSAFE = Regex("[^a-zA-Z0-9._-]")
    }
}
