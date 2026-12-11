package com.ngaair.client.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nga_settings",
)

/** 社区页分区显隐键：fav / recent / c_{index}_{navKey}。 */
object ForumNavKeys {
    const val FAV = "fav"
    const val RECENT = "recent"

    fun category(index: Int, navKey: String): String = "c_${index}_$navKey"

    val DEFAULT_ENABLED: Set<String> = setOf(FAV, RECENT)
}

/**
 * 读帖/列表字号：滑条连续缩放（约 75%～125%）。
 * 本地存 Float 字符串；旧枚举名仍可读。
 */
object ReadingFontScale {
    const val DEFAULT = 1f
    const val MIN = 0.75f
    const val MAX = 1.25f

    fun coerce(value: Float): Float = value.coerceIn(MIN, MAX)

    fun label(value: Float): String =
        "${(coerce(value) * 100f).toInt()}%"

    fun fromStorage(raw: String?): Float = when (raw?.trim()) {
        null, "", "NORMAL" -> DEFAULT
        "XSMALL" -> 0.85f
        "SMALL" -> 0.92f
        "LARGE" -> 1.15f
        else -> raw.toFloatOrNull()?.let { coerce(it) } ?: DEFAULT
    }
}

/** 社区首页：列表行 / 网格（每行 4 图标）。 */
enum class ForumBrowseLayout(val label: String) {
    LIST("列表"),
    GRID("网格"),
    ;

    companion object {
        fun fromStorage(raw: String?): ForumBrowseLayout =
            entries.firstOrNull { it.name == raw } ?: GRID
    }
}

/** 一次读盘得到的设置快照（首帧种子，避免假默认值闪一下）。 */
data class SettingsSnapshot(
    val themeMode: ThemeMode,
    val showListImages: Boolean,
    val autoLoadPostImages: Boolean,
    val showPostAvatarStickers: Boolean,
    val showForumShortcuts: Boolean,
    val autoCheckInOnLaunch: Boolean,
    val lastCheckInStamp: String,
    val lastCheckInAtMillis: Long,
    val lastCheckInMissionClaimed: Boolean,
    val crashReportEnabled: Boolean,
    /** TEMP_DEBUG：楼层菜单「保存转码正文」；缺省关。 */
    val contentRawDumpEnabled: Boolean,
    val readingFontScale: Float,
    val forumBrowseLayout: ForumBrowseLayout,
    val forumNavEnabledKeys: Set<String>,
    val forumNavCollapsedKeys: Set<String>,
)

/** 本地偏好：主题模式等。不上传。 */
class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    /** 阻塞首帧前调用：读真实盘值，作 StateFlow 种子。 */
    suspend fun snapshot(): SettingsSnapshot {
        val prefs = dataStore.data.first()
        return SettingsSnapshot(
            themeMode = ThemeMode.fromStorage(prefs[KEY_THEME_MODE]),
            showListImages = prefs[KEY_SHOW_LIST_IMAGES] ?: false,
            autoLoadPostImages = prefs[KEY_AUTO_LOAD_POST_IMAGES] ?: true,
            showPostAvatarStickers = prefs[KEY_SHOW_POST_AVATAR_STICKERS] ?: true,
            showForumShortcuts = prefs[KEY_SHOW_FORUM_SHORTCUTS] ?: false,
            autoCheckInOnLaunch = prefs[KEY_AUTO_CHECK_IN] ?: true,
            lastCheckInStamp = prefs[KEY_LAST_CHECK_IN_STAMP].orEmpty(),
            lastCheckInAtMillis = prefs[KEY_LAST_CHECK_IN_AT] ?: 0L,
            lastCheckInMissionClaimed = prefs[KEY_LAST_CHECK_IN_MISSION] ?: false,
            crashReportEnabled = prefs[KEY_CRASH_REPORT] ?: false,
            contentRawDumpEnabled = prefs[KEY_CONTENT_RAW_DUMP] ?: false,
            readingFontScale = ReadingFontScale.fromStorage(prefs[KEY_READING_FONT]),
            forumBrowseLayout = ForumBrowseLayout.fromStorage(prefs[KEY_FORUM_LAYOUT]),
            forumNavEnabledKeys = navEnabledFromPrefs(prefs),
            forumNavCollapsedKeys = decodeNavKeys(prefs[KEY_FORUM_NAV_COLLAPSED].orEmpty()),
        )
    }

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        ThemeMode.fromStorage(prefs[KEY_THEME_MODE])
    }

    /** 帖子列表是否补缩略图；缺省关。 */
    val showListImages: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SHOW_LIST_IMAGES] ?: false
    }

    /** 帖内正文图是否自动拉网；缺省开。关则占位，点击再加载查看。 */
    val autoLoadPostImages: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_AUTO_LOAD_POST_IMAGES] ?: true
    }

    /** 帖内是否显示头像网络图与表情图；缺省开。关则头像用本地占位、表情显示代码。 */
    val showPostAvatarStickers: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SHOW_POST_AVATAR_STICKERS] ?: true
    }

    /** 帖子列表是否显示版块镜像行；缺省关。 */
    val showForumShortcuts: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SHOW_FORUM_SHORTCUTS] ?: false
    }

    /** 启动/回前台时自动签到；缺省开。 */
    val autoCheckInOnLaunch: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_AUTO_CHECK_IN] ?: true
    }

    /**
     * 本机记录的上次签到日（东八区 yyyy-M-d）与 uid，避免同日反复打接口。
     * 服务端仍是权威；仅作本地短路。
     */
    val lastCheckInStamp: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_CHECK_IN_STAMP].orEmpty()
    }

    /** 上次成功签到本机时刻（毫秒）；0 表示无记录。 */
    val lastCheckInAtMillis: Flow<Long> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_CHECK_IN_AT] ?: 0L
    }

    /** 与 [lastCheckInStamp] 同次签到是否已处理完任务领取。 */
    val lastCheckInMissionClaimed: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_CHECK_IN_MISSION] ?: false
    }

    /** 本地崩溃报告落盘；缺省关，不上网。 */
    val crashReportEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_CRASH_REPORT] ?: false
    }

    /** TEMP_DEBUG：正文排查「保存转码正文」；缺省关，不上网。 */
    val contentRawDumpEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_CONTENT_RAW_DUMP] ?: false
    }

    val readingFontScale: Flow<Float> = dataStore.data.map { prefs ->
        ReadingFontScale.fromStorage(prefs[KEY_READING_FONT])
    }

    val forumBrowseLayout: Flow<ForumBrowseLayout> = dataStore.data.map { prefs ->
        ForumBrowseLayout.fromStorage(prefs[KEY_FORUM_LAYOUT])
    }

    /**
     * 社区页要显示的分区键。缺省收藏+最近。
     * 新键未写入时，用旧「显示最近访问」拼一次默认（各大类仍默认关）。
     */
    val forumNavEnabledKeys: Flow<Set<String>> = dataStore.data.map { prefs ->
        navEnabledFromPrefs(prefs)
    }

    /**
     * 社区大类折叠键（fav / recent / c_…）。缺省空 = 全部展开。
     * 用户折上后写入；展开则移出。
     */
    val forumNavCollapsedKeys: Flow<Set<String>> = dataStore.data.map { prefs ->
        decodeNavKeys(prefs[KEY_FORUM_NAV_COLLAPSED].orEmpty())
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setShowListImages(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_LIST_IMAGES] = enabled
        }
    }

    suspend fun setAutoLoadPostImages(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_LOAD_POST_IMAGES] = enabled
        }
    }

    suspend fun setShowPostAvatarStickers(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_POST_AVATAR_STICKERS] = enabled
        }
    }

    suspend fun setShowForumShortcuts(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_FORUM_SHORTCUTS] = enabled
        }
    }

    suspend fun setAutoCheckInOnLaunch(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_CHECK_IN] = enabled
        }
    }

    /** 写入当日签到成功态（戳 + 时间 + 任务）。 */
    suspend fun recordCheckInSuccess(
        stamp: String,
        atMillis: Long,
        missionClaimed: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_CHECK_IN_STAMP] = stamp
            prefs[KEY_LAST_CHECK_IN_AT] = atMillis
            prefs[KEY_LAST_CHECK_IN_MISSION] = missionClaimed
        }
    }

    suspend fun clearCheckInRecord() {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_CHECK_IN_STAMP] = ""
            prefs[KEY_LAST_CHECK_IN_AT] = 0L
            prefs[KEY_LAST_CHECK_IN_MISSION] = false
        }
    }

    suspend fun setCrashReportEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_CRASH_REPORT] = enabled
        }
    }

    suspend fun setContentRawDumpEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_CONTENT_RAW_DUMP] = enabled
        }
    }

    suspend fun setReadingFontScale(scale: Float) {
        val value = ReadingFontScale.coerce(scale)
        dataStore.edit { prefs ->
            prefs[KEY_READING_FONT] = value.toString()
        }
    }

    suspend fun setForumBrowseLayout(layout: ForumBrowseLayout) {
        dataStore.edit { prefs ->
            prefs[KEY_FORUM_LAYOUT] = layout.name
        }
    }

    /**
     * 开关某一社区分区。不允许关掉唯一开启项（页面不能空）。
     * @return 是否写入成功
     */
    suspend fun setForumNavEnabled(key: String, enabled: Boolean): Boolean {
        val id = key.trim()
        if (id.isEmpty()) return false
        var changed = false
        dataStore.edit { prefs ->
            val cur = navEnabledFromPrefs(prefs).toMutableSet()
            if (enabled) {
                if (cur.add(id)) {
                    prefs[KEY_FORUM_NAV_ENABLED] = encodeNavKeys(cur)
                    changed = true
                }
            } else {
                if (cur.size <= 1) return@edit
                if (cur.remove(id)) {
                    prefs[KEY_FORUM_NAV_ENABLED] = encodeNavKeys(cur)
                    changed = true
                }
            }
        }
        return changed
    }

    /** 大类展开/折叠；[collapsed]=true 写入集合，false 移出（下次仍默认展开）。 */
    suspend fun setForumNavCollapsed(key: String, collapsed: Boolean) {
        val id = key.trim()
        if (id.isEmpty()) return
        dataStore.edit { prefs ->
            val cur = decodeNavKeys(prefs[KEY_FORUM_NAV_COLLAPSED].orEmpty()).toMutableSet()
            if (collapsed) cur.add(id) else cur.remove(id)
            prefs[KEY_FORUM_NAV_COLLAPSED] = encodeNavKeys(cur)
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_SHOW_LIST_IMAGES = booleanPreferencesKey("show_list_images")
        private val KEY_AUTO_LOAD_POST_IMAGES = booleanPreferencesKey("auto_load_post_images")
        private val KEY_SHOW_POST_AVATAR_STICKERS = booleanPreferencesKey("show_post_avatar_stickers")
        private val KEY_SHOW_FORUM_SHORTCUTS = booleanPreferencesKey("show_forum_shortcuts")
        private val KEY_AUTO_CHECK_IN = booleanPreferencesKey("auto_check_in_on_launch")
        private val KEY_LAST_CHECK_IN_STAMP = stringPreferencesKey("last_check_in_stamp")
        private val KEY_LAST_CHECK_IN_AT = longPreferencesKey("last_check_in_at_millis")
        private val KEY_LAST_CHECK_IN_MISSION = booleanPreferencesKey("last_check_in_mission_claimed")
        private val KEY_CRASH_REPORT = booleanPreferencesKey("crash_report_enabled")
        private val KEY_CONTENT_RAW_DUMP = booleanPreferencesKey("content_raw_dump_enabled")
        private val KEY_READING_FONT = stringPreferencesKey("reading_font_scale")
        private val KEY_FORUM_LAYOUT = stringPreferencesKey("forum_browse_layout")
        private val KEY_SHOW_RECENT_FORUMS = booleanPreferencesKey("show_recent_forums")
        private val KEY_FORUM_NAV_ENABLED = stringPreferencesKey("forum_nav_enabled_keys")
        private val KEY_FORUM_NAV_COLLAPSED = stringPreferencesKey("forum_nav_collapsed_keys")

        private fun navEnabledFromPrefs(prefs: Preferences): Set<String> {
            val raw = prefs[KEY_FORUM_NAV_ENABLED]
            if (raw != null) {
                val parsed = decodeNavKeys(raw)
                return parsed.ifEmpty { ForumNavKeys.DEFAULT_ENABLED }
            }
            return buildSet {
                add(ForumNavKeys.FAV)
                if (prefs[KEY_SHOW_RECENT_FORUMS] != false) {
                    add(ForumNavKeys.RECENT)
                }
            }
        }

        private fun encodeNavKeys(keys: Set<String>): String {
            val arr = JSONArray()
            keys.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun decodeNavKeys(raw: String): Set<String> {
            if (raw.isBlank()) return emptySet()
            return runCatching {
                val arr = JSONArray(raw)
                buildSet {
                    for (i in 0 until arr.length()) {
                        val k = arr.optString(i).trim()
                        if (k.isNotEmpty()) add(k)
                    }
                }
            }.getOrDefault(emptySet())
        }
    }
}
