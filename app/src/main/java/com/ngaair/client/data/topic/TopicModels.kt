package com.ngaair.client.data.topic

import com.ngaair.client.data.forum.Forum

/** 帖子列表 Tab / 排序。 */
enum class TopicListMode(val label: String) {
    NEW_REPLY("新回复"),
    PINNED("置顶"),
    ESSENCE("精华"),
}

/** 新回复 Tab 下的时间排序；选中时 Tab 文案用 tabLabel。 */
enum class TopicReplyOrder(val label: String, val tabLabel: String, val orderBy: String) {
    LAST_REPLY("最后回复", "新回复", ""),
    POST_DATE("发帖时间", "新话题", "postdatedesc"),
}

/** 列表标题站点配色（由 topic_misc / titlefont 解析）。 */
enum class TopicTitleColor {
    NONE,
    RED,
    BLUE,
    GREEN,
    ORANGE,
    SILVER,
}

/** 官方列表 header：点击按 openType 跳转。 */
data class ForumHeader(
    val title: String,
    /** 0=fid 版块，1=tid 帖子，2=stid，3=外链。 */
    val openType: Int,
    val openData: String,
)

data class TopicSummary(
    val tid: String,
    val title: String,
    val author: String = "",
    val authorId: String = "",
    val replies: Int = 0,
    val lastPoster: String = "",
    val lastPostSec: Long = 0L,
    val postDateSec: Long = 0L,
    val recommend: Int = 0,
    val typeBits: Long = 0L,
    val pinned: Boolean = false,
    /** 版面镜像 / 子版捷径：非空时点击应进版块列表，不是帖子详情。 */
    val shortcutForum: Forum? = null,
    val previewUrls: List<String> = emptyList(),
    val titleBold: Boolean = false,
    val titleItalic: Boolean = false,
    val titleUnderline: Boolean = false,
    val titleColor: TopicTitleColor = TopicTitleColor.NONE,
    /** 用户发帖列表里的版块名。 */
    val forumName: String = "",
    /** 回复列表：该楼 pid，进帖锚点。 */
    val pid: String = "",
    /** 回复列表：楼层正文摘要（已剥标签）。 */
    val replyPreview: String = "",
    /**
     * Lazy 列表唯一键。开帖仍用 [tid]；
     * quote_from 映射后多行可能同 tid，故保留列表原始 id。
     */
    val listKey: String = tid,
) {
    val essence: Boolean get() = recommend > 0
    val isForumShortcut: Boolean get() = shortcutForum != null
}

data class TopicListPage(
    val topics: List<TopicSummary>,
    val page: Int,
    val pageSize: Int,
    val totalRows: Int,
    val subforums: List<SubforumItem> = emptyList(),
    val toppedTopicId: String = "",
    val forumName: String = "",
    val forumInfo: String = "",
    val forumHeader: ForumHeader? = null,
) {
    val totalPages: Int
        get() = when {
            pageSize <= 0 -> 1
            totalRows <= 0 -> page.coerceAtLeast(1)
            else -> ((totalRows + pageSize - 1) / pageSize).coerceAtLeast(1)
        }

    val hasMore: Boolean
        get() {
            if (topics.isEmpty()) return false
            if (pageSize <= 0) return topics.isNotEmpty()
            return page < totalPages || topics.size >= pageSize
        }
}

/** 用户主页发帖 / 回复列表。 */
enum class UserTopicKind {
    POSTS,
    REPLIES,
}
