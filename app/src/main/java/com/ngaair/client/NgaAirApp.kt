package com.ngaair.client

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.imageLoader
import coil.memory.MemoryCache
import com.ngaair.client.data.SessionRepository
import com.ngaair.client.data.forum.ForumCatalogCache
import com.ngaair.client.data.forum.ForumFavoriteOrderStore
import com.ngaair.client.data.forum.ForumFavoritesCache
import com.ngaair.client.data.forum.ForumIconStore
import com.ngaair.client.data.forum.ForumRepository
import com.ngaair.client.data.history.BrowseHistoryStore
import com.ngaair.client.data.history.RecentForumStore
import com.ngaair.client.data.history.SearchHistoryStore
import com.ngaair.client.data.message.InteractionReadStore
import com.ngaair.client.data.crash.CrashReportInstaller
import com.ngaair.client.data.crash.CrashReportStore
import com.ngaair.client.data.settings.SettingsRepository
import com.ngaair.client.data.user.BlocklistApi
import com.ngaair.client.data.user.BlocklistStore
import com.ngaair.client.data.user.CheckInApi
import com.ngaair.client.data.user.CheckInResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class NgaAirApp : Application(), ImageLoaderFactory {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionReady = CompletableDeferred<Unit>()
    /** 社区首页本地目录+收藏已灌入内存（不依赖联网）。 */
    private val forumDiskReady = CompletableDeferred<Unit>()
    private val checkInApi = CheckInApi()
    private var checkInJob: Job? = null

    lateinit var sessionRepository: SessionRepository
        private set

    lateinit var forumRepository: ForumRepository
        private set

    lateinit var forumIconStore: ForumIconStore
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var browseHistoryStore: BrowseHistoryStore
        private set

    lateinit var recentForumStore: RecentForumStore
        private set

    lateinit var searchHistoryStore: SearchHistoryStore
        private set

    lateinit var blocklistStore: BlocklistStore
        private set

    lateinit var interactionReadStore: InteractionReadStore
        private set

    lateinit var crashReportStore: CrashReportStore
        private set

    private val blocklistApi = BlocklistApi()

    override fun onCreate() {
        super.onCreate()
        instance = this
        sessionRepository = SessionRepository(this)
        forumIconStore = ForumIconStore(this, appScope)
        forumRepository = ForumRepository(
            cache = ForumCatalogCache(this),
            favorCache = ForumFavoritesCache(this),
            orderStore = ForumFavoriteOrderStore(this),
        )
        settingsRepository = SettingsRepository(this, appScope)
        browseHistoryStore = BrowseHistoryStore(this)
        recentForumStore = RecentForumStore(this)
        searchHistoryStore = SearchHistoryStore(this)
        blocklistStore = BlocklistStore(this)
        interactionReadStore = InteractionReadStore(this)
        crashReportStore = CrashReportStore(this)
        // 会话/设置/最近版块/目录：全部 IO 灌盘，主线程不 runBlocking；Activity 等 forumDiskReady
        appScope.launch {
            runCatching {
                sessionRepository.syncFromDisk()
                val settingsSnap = settingsRepository.syncFromDisk()
                recentForumStore.hydrateFromDisk()
                val snap = sessionRepository.session.value
                forumRepository.warmFromDisk(
                    uid = if (snap.isLoggedIn) snap.uid else "",
                )
                CrashReportInstaller.apply(settingsSnap.crashReportEnabled, crashReportStore)
            }
            forumDiskReady.complete(Unit)
        }
        appScope.launch {
            sessionRepository.restoreToHttp()
            sessionReady.complete(Unit)
            syncBlocklist()
        }
    }

    /** 登录后同步服务端屏蔽用户到本地缓存。 */
    fun refreshBlocklist() {
        appScope.launch { syncBlocklist() }
    }

    /**
     * 「启动自动签到」：启动 / 回前台 / 登录成功后延迟补签。
     * 同日本地已记过则跳过；失败静默（不弹窗）。
     */
    fun scheduleAutoCheckIn(delayMillis: Long = AUTO_CHECK_IN_DELAY_MS) {
        checkInJob?.cancel()
        checkInJob = appScope.launch {
            delay(delayMillis)
            runCatching { performAutoCheckIn() }
        }
    }

    /**
     * 立刻签一次（打开自动签到开关 / 签到页手动触发）。
     * 成功写当日标记；失败不写标记。
     */
    suspend fun checkInNow(): Result<CheckInResult> {
        awaitSessionReady()
        val session = sessionRepository.session.first()
        if (!session.isLoggedIn) {
            return Result.failure(IllegalStateException("未登录"))
        }
        return runCatching {
            val result = checkInApi.checkIn()
            settingsRepository.recordCheckInSuccess(
                stamp = checkInStamp(session.uid),
                atMillis = System.currentTimeMillis(),
                missionClaimed = result.missionClaimed,
            )
            result
        }
    }

    private suspend fun performAutoCheckIn() {
        awaitSessionReady()
        if (!settingsRepository.autoCheckInOnLaunch.first()) return
        val session = sessionRepository.session.first()
        if (!session.isLoggedIn) return
        val stamp = checkInStamp(session.uid)
        if (settingsRepository.lastCheckInStamp.first() == stamp) return
        runCatching {
            val result = checkInApi.checkIn()
            settingsRepository.recordCheckInSuccess(
                stamp = stamp,
                atMillis = System.currentTimeMillis(),
                missionClaimed = result.missionClaimed,
            )
        }
    }

    fun checkInStamp(uid: String): String = "ok|$uid|${serverDayKey()}"

    private suspend fun syncBlocklist() {
        val uid = sessionRepository.session.first().uid
        if (uid.isBlank()) {
            blocklistStore.clear()
            return
        }
        runCatching {
            val cfg = blocklistApi.fetch(uid)
            blocklistStore.replaceAll(cfg.users.map { it.uid }.toSet())
        }
    }

    /** 等 Cookie 灌入后再发需登录的请求。 */
    suspend fun awaitSessionReady() {
        sessionReady.await()
    }

    /** 等社区首页本地灌盘完成（首屏前调用，避免空列表闪一下）。 */
    suspend fun awaitForumDiskReady() {
        forumDiskReady.await()
    }

    /**
     * 图片缓存：固定字节上限（不用堆百分比）。
     * 高端机 10% 堆可达数十 MB，看几帖图就把运存抬到 190 附近。
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(COIL_MEMORY_MAX_BYTES)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil"))
                    .maxSizeBytes(COIL_DISK_MAX_BYTES)
                    .build()
            }
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // 后台 / 系统催收时先丢掉可重建的解码图，压住看帖后的常驻
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            imageLoader.memoryCache?.clear()
        }
    }

    companion object {
        lateinit var instance: NgaAirApp
            private set

        /** 解码图内存缓存约 12MB，避免随设备堆上限膨胀。 */
        private const val COIL_MEMORY_MAX_BYTES = 12 * 1024 * 1024
        private const val COIL_DISK_MAX_BYTES = 32L * 1024L * 1024L

        private const val AUTO_CHECK_IN_DELAY_MS = 5_000L

        /** 站点按东八区计「日」；本机日戳对齐，避免跨时区同日反复打接口。 */
        fun serverDayKey(nowMillis: Long = System.currentTimeMillis()): String {
            val day = LocalDate.ofInstant(
                java.time.Instant.ofEpochMilli(nowMillis),
                ZoneId.of("Asia/Shanghai"),
            )
            return "${day.year}-${day.monthValue}-${day.dayOfMonth}"
        }
    }
}
