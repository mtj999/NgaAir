package com.ngaair.client.data.topic

/** 正文行内链接。 */
sealed class InlineLink {
    data class Url(val url: String) : InlineLink()
    /** 正文 `[attach]`：行内显示「查看附件」，不换行成块。 */
    data class Attach(
        val url: String,
        val isImage: Boolean = false,
    ) : InlineLink()
    data class Tid(val tid: String) : InlineLink()
    data class Pid(
        val tid: String?,
        val pid: String,
        val page: Int? = null,
    ) : InlineLink()
    /**
     * 引用头「查看」：进回复链（被回复原楼 + 本条）。
     * [sourcePid] 来自 `[pid=…]Reply[/pid]`；缺省时由调用方退回本楼。
     */
    data class ViewReply(
        val sourcePid: String,
        val sourceTid: String? = null,
    ) : InlineLink()
    data class Uid(val uid: String, val name: String = "") : InlineLink()
    /** `nuke.php?func=message#to=uid` → 应用内新建私信。 */
    data class Pm(val to: String) : InlineLink()
    /** 站内表情 `[s:…]`：行内小图标，不单独占块。 */
    data class Sticker(val url: String) : InlineLink()
}

/** 楼层引用/回复指向的源楼。 */
data class ReplySourceRef(
    val pid: String,
    val tid: String? = null,
    val page: Int? = null,
)

/** 正文行内片段。 */
data class InlineSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    /** 色名或 #RRGGBB；空则跟主题正文色。 */
    val colorName: String? = null,
    /** 相对字号，1f 为正文。 */
    val relativeSize: Float = 1f,
    val link: InlineLink? = null,
)

/** UBB `[align=…]` / `[l]` / `[r]` 块级对齐。 */
enum class ContentAlign {
    Left,
    Center,
    Right,
}

/** 正文分段。 */
sealed class ContentBlock {
    data class Text(val spans: List<InlineSpan>) : ContentBlock() {
        constructor(text: String) : this(
            if (text.isEmpty()) emptyList() else listOf(InlineSpan(text)),
        )

        val text: String get() = spans.joinToString(separator = "") { it.text }
    }

    /** `[align=center|left|right]` / `[l]` / `[r]` 容器；内层可含图与行内样式。 */
    data class Aligned(
        val align: ContentAlign,
        val blocks: List<ContentBlock>,
    ) : ContentBlock()

    data class Quote(
        val blocks: List<ContentBlock>,
        /** 引用源楼 pid；有值时可点进原楼。 */
        val sourcePid: String? = null,
        val sourceTid: String? = null,
        val sourcePage: Int? = null,
    ) : ContentBlock() {
        constructor(text: String) : this(
            blocks = if (text.isBlank()) emptyList() else listOf(Text(text)),
        )

        val text: String
            get() = blocks.joinToString("\n") { block ->
                when (block) {
                    is Text -> block.text
                    is Aligned -> block.blocks.joinToString("\n") { inner ->
                        when (inner) {
                            is Text -> inner.text
                            is Quote -> inner.text
                            is Collapse -> inner.title
                            is Code -> inner.text
                            is Divider -> inner.label
                            else -> ""
                        }
                    }
                    is Quote -> block.text
                    is Collapse -> block.title
                    is Code -> block.text
                    is Divider -> block.label
                    else -> ""
                }
            }.trim()
    }

    data class Collapse(
        val title: String,
        val blocks: List<ContentBlock>,
    ) : ContentBlock()

    data class Image(val url: String) : ContentBlock()

    /** `[flash=video]…mp4[/flash]`：外开系统播放，不内嵌播放器。 */
    data class Video(val url: String) : ContentBlock()

    /**
     * 楼层 attachs 附件区：默认折叠为「展开全部附件(N)」，
     * 与正文 [img] 内嵌图区分，不直接铺开。
     */
    data class Attachments(val items: List<AttachmentItem>) : ContentBlock() {
        val urls: List<String> get() = items.map { it.url }
    }

    /** 站内表情，须按小图标渲染，不可当附件大图铺满。 */
    data class Sticker(val url: String) : ContentBlock()

    data class Divider(val label: String = "") : ContentBlock()

    /** `[h]` 标题：保留内部样式，下方跟分割线（对齐站点 subtitle）。 */
    data class Headline(val blocks: List<ContentBlock>) : ContentBlock()

    data class Code(val text: String) : ContentBlock()

    data class ListBlock(
        val ordered: Boolean,
        val items: List<List<ContentBlock>>,
        /** 外面套了几层 list。0 实心点，1 空心点，再深方点。 */
        val markerDepth: Int = 0,
    ) : ContentBlock()

    /**
     * UBB 表格：rows → cells → 单元格内块。
     * 如 [table][tr][td]…[/td][/tr][/table]；支持 [td rowspan=2]。
     */
    data class Table(
        val rows: List<List<TableCell>>,
    ) : ContentBlock()
}

/** 表格单元格；rowSpan/colSpan 来自 [td rowspan=2] 等属性。 */
data class TableCell(
    val blocks: List<ContentBlock>,
    val rowSpan: Int = 1,
    val colSpan: Int = 1,
)

/** 单个楼层附件；isImage 仅用于文案与打开方式，不预加载内容。 */
data class AttachmentItem(
    val url: String,
    val isImage: Boolean,
    val ext: String = "",
)

enum class FloorVoteState {
    NONE,
    UP,
    DOWN,
}

/** 楼层下的贴条评论 / 热评摘要。 */
data class FloorComment(
    val pid: String,
    val authorId: String,
    val authorName: String,
    val content: String,
    val postDate: String = "",
)

data class TopicFloor(
    val pid: String,
    val lou: Int,
    val authorId: String,
    val authorName: String,
    val avatarUrl: String,
    val fromClient: String,
    val postDate: String,
    val postDateSec: Long,
    val subject: String,
    val contentRaw: String,
    val blocks: List<ContentBlock>,
    /** 推荐分（赞为正、踩为负的净值）。 */
    val score: Int = 0,
    /** 本会话内操作后的赞踩态；服务端未下发时默认 NONE。 */
    val voteState: FloorVoteState = FloorVoteState.NONE,
    /** 贴条评论。 */
    val comments: List<FloorComment> = emptyList(),
    /** 热评（常见于主楼）。 */
    val hotReplies: List<FloorComment> = emptyList(),
    /** postArg.proc 的 type 位标志（1024 锁 / 2048 处罚等）。 */
    val typeBits: Long = 0L,
    /**
     * type & 2048：本楼发言被处罚。
     * 正文默认折叠，点「用户因此帖中的发言被处罚 点击查看」再展开。
     */
    val punished: Boolean = false,
)

data class TopicDetailPage(
    val tid: String,
    val fid: String,
    val stid: String,
    val title: String,
    val forumName: String,
    val authorId: String,
    val authorName: String,
    val floors: List<TopicFloor>,
    val page: Int,
    val pageSize: Int,
    val totalRows: Int,
    val attachBase: String,
    /** 主题锁帖：禁止回帖/引用。 */
    val locked: Boolean = false,
) {
    val totalPages: Int
        get() = when {
            pageSize <= 0 -> 1
            totalRows <= 0 -> page.coerceAtLeast(1)
            else -> ((totalRows + pageSize - 1) / pageSize).coerceAtLeast(1)
        }

    val hasMore: Boolean
        get() {
            if (floors.isEmpty()) return false
            if (pageSize <= 0) return floors.isNotEmpty()
            return page < totalPages
        }
}
