package com.ngaair.client.data.settings

import android.content.Context
import coil.imageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

class SettingsRepository(
    context: Context,
    scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val store = SettingsStore(appContext)

    /**
     * 首帧前同步读盘作种子（对齐开屏即本地态）。
     * 若用假默认（如布局 LIST），网格用户会先闪列表再切网格，收藏区像在重排。
     */
    private val seed: SettingsSnapshot = runBlocking(Dispatchers.IO) {
        store.snapshot()
    }

    /** Eager：进程内保留上次偏好；[seed] 保证首值即盘上真值。 */
    val themeMode: StateFlow<ThemeMode> = store.themeMode.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.themeMode,
    )
    val showListImages: StateFlow<Boolean> = store.showListImages.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.showListImages,
    )
    val autoLoadPostImages: StateFlow<Boolean> = store.autoLoadPostImages.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.autoLoadPostImages,
    )
    val showPostAvatarStickers: StateFlow<Boolean> = store.showPostAvatarStickers.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.showPostAvatarStickers,
    )
    val showForumShortcuts: StateFlow<Boolean> = store.showForumShortcuts.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.showForumShortcuts,
    )
    val autoCheckInOnLaunch: StateFlow<Boolean> = store.autoCheckInOnLaunch.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.autoCheckInOnLaunch,
    )
    val lastCheckInStamp: StateFlow<String> = store.lastCheckInStamp.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.lastCheckInStamp,
    )
    val lastCheckInAtMillis: StateFlow<Long> = store.lastCheckInAtMillis.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.lastCheckInAtMillis,
    )
    val lastCheckInMissionClaimed: StateFlow<Boolean> = store.lastCheckInMissionClaimed.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.lastCheckInMissionClaimed,
    )
    val crashReportEnabled: StateFlow<Boolean> = store.crashReportEnabled.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.crashReportEnabled,
    )
    val readingFontScale: StateFlow<Float> = store.readingFontScale.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.readingFontScale,
    )
    val forumBrowseLayout: StateFlow<ForumBrowseLayout> = store.forumBrowseLayout.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.forumBrowseLayout,
    )
    val forumNavEnabledKeys: StateFlow<Set<String>> = store.forumNavEnabledKeys.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.forumNavEnabledKeys,
    )
    val forumNavCollapsedKeys: StateFlow<Set<String>> = store.forumNavCollapsedKeys.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.forumNavCollapsedKeys,
    )

    suspend fun setThemeMode(mode: ThemeMode) {
        store.setThemeMode(mode)
    }

    suspend fun setShowListImages(enabled: Boolean) {
        store.setShowListImages(enabled)
    }

    suspend fun setAutoLoadPostImages(enabled: Boolean) {
        store.setAutoLoadPostImages(enabled)
    }

    suspend fun setShowPostAvatarStickers(enabled: Boolean) {
        store.setShowPostAvatarStickers(enabled)
    }

    suspend fun setShowForumShortcuts(enabled: Boolean) {
        store.setShowForumShortcuts(enabled)
    }

    suspend fun setAutoCheckInOnLaunch(enabled: Boolean) {
        store.setAutoCheckInOnLaunch(enabled)
    }

    suspend fun recordCheckInSuccess(
        stamp: String,
        atMillis: Long,
        missionClaimed: Boolean,
    ) {
        store.recordCheckInSuccess(stamp, atMillis, missionClaimed)
    }

    suspend fun clearCheckInRecord() {
        store.clearCheckInRecord()
    }

    suspend fun setCrashReportEnabled(enabled: Boolean) {
        store.setCrashReportEnabled(enabled)
    }

    suspend fun setReadingFontScale(scale: Float) {
        store.setReadingFontScale(scale)
    }

    suspend fun setForumBrowseLayout(layout: ForumBrowseLayout) {
        store.setForumBrowseLayout(layout)
    }

    /** @return 是否写入成功（关掉唯一开启项时为 false） */
    suspend fun setForumNavEnabled(key: String, enabled: Boolean): Boolean =
        store.setForumNavEnabled(key, enabled)

    suspend fun setForumNavCollapsed(key: String, collapsed: Boolean) {
        store.setForumNavCollapsed(key, collapsed)
    }

    /**
     * 估算可清理缓存占用（与 [clearCache] 同一范围：Coil + cacheDir + externalCache）。
     * 不含登录会话、设置、版块目录等 files 数据。
     */
    suspend fun estimateCacheBytes(): Long = withContext(Dispatchers.IO) {
        var total = estimateDirSize(appContext.cacheDir)
        appContext.externalCacheDir?.let { total += estimateDirSize(it) }
        total
    }

    /**
     * 清图片与系统 cache 目录；不动登录会话与设置偏好。
     * @return 大约释放的字节数（尽力估算）
     */
    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        val loader = appContext.imageLoader
        loader.memoryCache?.clear()
        val disk = loader.diskCache
        if (disk != null) {
            freed += estimateDirSize(File(disk.directory.toString()))
            disk.clear()
        }
        freed += clearDirContents(appContext.cacheDir)
        appContext.externalCacheDir?.let { freed += clearDirContents(it) }
        freed
    }

    private fun clearDirContents(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += estimateDirSize(child)
            child.deleteRecursively()
        }
        return freed
    }

    private fun estimateDirSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length().coerceAtLeast(0L)
        var total = 0L
        file.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length().coerceAtLeast(0L)
        }
        return total
    }
}
