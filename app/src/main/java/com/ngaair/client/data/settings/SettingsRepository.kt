package com.ngaair.client.data.settings

import android.content.Context
import coil.imageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.File

class SettingsRepository(
    context: Context,
    scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val store = SettingsStore(appContext)

    /**
     * 构造时用与空盘一致的默认值作 StateFlow 种子（主线程不 runBlocking）。
     * 开屏前由 [syncFromDisk] 在 IO 对齐真值，避免主题/网格布局闪一下。
     */
    private val seed: SettingsSnapshot = EMPTY_DISK_DEFAULTS

    /** Eager：进程内保留上次偏好；开屏门闩保证进 UI 前已 [syncFromDisk]。 */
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
    val contentRawDumpEnabled: StateFlow<Boolean> = store.contentRawDumpEnabled.stateIn(
        scope,
        SharingStarted.Eagerly,
        seed.contentRawDumpEnabled,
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

    /** 读盘并等到关键 StateFlow 已是盘上值（启动灌盘用）。 */
    suspend fun syncFromDisk(): SettingsSnapshot {
        val disk = store.snapshot()
        themeMode.first { it == disk.themeMode }
        forumBrowseLayout.first { it == disk.forumBrowseLayout }
        crashReportEnabled.first { it == disk.crashReportEnabled }
        return disk
    }

    companion object {
        /** 与 SettingsStore 空盘缺省一致，仅作对齐前的占位种子。 */
        val EMPTY_DISK_DEFAULTS = SettingsSnapshot(
            themeMode = ThemeMode.LIGHT,
            showListImages = false,
            autoLoadPostImages = true,
            showPostAvatarStickers = true,
            showForumShortcuts = false,
            autoCheckInOnLaunch = true,
            lastCheckInStamp = "",
            lastCheckInAtMillis = 0L,
            lastCheckInMissionClaimed = false,
            crashReportEnabled = false,
            contentRawDumpEnabled = false,
            readingFontScale = ReadingFontScale.DEFAULT,
            forumBrowseLayout = ForumBrowseLayout.GRID,
            forumNavEnabledKeys = ForumNavKeys.DEFAULT_ENABLED,
            forumNavCollapsedKeys = emptySet(),
        )
    }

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

    suspend fun setContentRawDumpEnabled(enabled: Boolean) {
        store.setContentRawDumpEnabled(enabled)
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
