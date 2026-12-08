package com.ngaair.client.data.message

/** 互动通知类型文案。 */
enum class InteractionKind(val typeCode: Int, val actionLabel: String) {
    TOPIC_REPLY(1, "回复了你的主题"),
    REPLY_REPLY(2, "回复了你的回复"),
    TOPIC_COMMENT(3, "评论了你的主题"),
    REPLY_COMMENT(4, "评论了你的回复"),
    TOPIC_AT(7, "在主题中@了你"),
    REPLY_AT(8, "在回复中@了你"),
    GIFT(15, "送了你道具/评价"),
    UNKNOWN(-1, "互动了你"),
    ;

    companion object {
        fun fromCode(code: Int): InteractionKind =
            entries.firstOrNull { it.typeCode == code } ?: UNKNOWN
    }
}

data class InteractionItem(
    val id: String,
    val kind: InteractionKind,
    val userId: String,
    val userName: String,
    val subject: String,
    val tid: String,
    val pid: String,
    /** 提醒字段 10：回复所在页；无则 1。 */
    val page: Int = 1,
    val timestampSec: Long,
    /** 本地逐条未读；接口无此字段，由 InteractionReadStore 填充。 */
    val unread: Boolean = false,
)

/**
 * 短消息会话摘要。
 * 系统判定：发件人名为空 / from=0 / admin。
 * bit：bit0=多人会话，bit1=未读。
 */
data class PrivateMessageSummary(
    val mid: String,
    val subject: String,
    val fromUid: String,
    val fromUser: String,
    val lastFromUid: String = "",
    val lastFromUser: String,
    val timeSec: Long,
    val lastModifySec: Long,
    val bit: Int = 0,
    /** uid → 用户名；来自 all_user / allUsers。 */
    val participants: Map<String, String> = emptyMap(),
) {
    val unread: Boolean
        get() = (bit and 2) != 0

    val isMulti: Boolean
        get() = (bit and 1) != 0

    val isSystem: Boolean
        get() {
            val from = fromUid.trim()
            if (from.isEmpty() || from == "0") return true
            val who = lastFromUser.ifBlank { fromUser }.trim()
            if (who.isEmpty()) return true
            if (isSystemSenderName(who)) return true
            return false
        }

    /**
     * 列表标题：私聊用对方名；系统会话保留站点真实名（如 #SYSTEM# / admin），
     * 不要统一显示成「系统」。
     */
    fun peerName(selfUid: String, selfName: String = ""): String {
        if (isSystem) return systemSenderLabel()
        val self = selfUid.trim()
        val selfLower = selfName.trim().lowercase()
        val others = participants
            .filterKeys { it.isNotBlank() && it != "0" && (self.isEmpty() || it != self) }
            .mapValues { it.value.trim() }
            .filterValues { it.isNotEmpty() }
            .filterValues { selfLower.isEmpty() || it.lowercase() != selfLower }
            .filterValues { !isSystemSenderName(it) }
        if (others.isNotEmpty()) {
            return others.values.distinct().joinToString("、")
        }
        val candidates = listOf(
            fromUid to fromUser,
            lastFromUid to lastFromUser,
        )
        for ((uid, name) in candidates) {
            val n = name.trim()
            if (n.isEmpty()) continue
            if (self.isNotEmpty() && uid == self) continue
            if (selfLower.isNotEmpty() && n.lowercase() == selfLower) continue
            if (isSystemSenderName(n)) continue
            return n
        }
        return fromUser.ifBlank { lastFromUser }.ifBlank { "用户" }
    }

    /** 系统会话展示名：优先 last_from / from / 参与者里的真实名。 */
    fun systemSenderLabel(): String {
        sequenceOf(lastFromUser, fromUser)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.let { return it }
        participants.values
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.let { return it }
        return "系统"
    }
}

/** admin / #SYSTEM# /「系统」等站点系统发件人名。 */
fun isSystemSenderName(name: String): Boolean {
    val n = name.trim()
    if (n.isEmpty()) return true
    if (n.equals("admin", ignoreCase = true)) return true
    if (n.equals("#SYSTEM#", ignoreCase = true)) return true
    if (n.equals("系统", ignoreCase = true)) return true
    if (n.equals("系统消息", ignoreCase = true)) return true
    return false
}

data class PrivateMessagePost(
    val id: String,
    val fromUid: String,
    val subject: String,
    val content: String,
    val timeSec: Long,
)

data class PrivateMessageDetail(
    val mid: String,
    val posts: List<PrivateMessagePost>,
    val userNames: Map<String, String> = emptyMap(),
)

/** 短消息会话列表一页（同源 list；hasMore 看站点 nextPage）。 */
data class MessageSessionPage(
    val items: List<PrivateMessageSummary>,
    val page: Int,
    val hasMore: Boolean,
)

/** 短消息会话详情一页（act=read；hasMore 看站点 nextPage）。 */
data class MessageDetailPage(
    val detail: PrivateMessageDetail,
    val page: Int,
    val hasMore: Boolean,
)

data class MessageInbox(
    val interactions: List<InteractionItem> = emptyList(),
    val privatePreview: String = "",
    val systemPreview: String = "",
    val privateUnread: Boolean = false,
    val systemUnread: Boolean = false,
    val interactionUnread: Boolean = false,
) {
    /** 系统多为签到噪音，不进提醒汇总；列表仍可进系统页查看。 */
    val hasAnyUnread: Boolean
        get() = privateUnread || interactionUnread
}

/** noti __act=if 未读计数。 */
data class NotiUnreadStatus(
    val hasUnread: Boolean = false,
    val replyUnread: Int = 0,
    val msgUnread: Int = 0,
    val sysUnread: Int = 0,
) {
    /** 系统未读不计入提醒。 */
    val any: Boolean
        get() = hasUnread || replyUnread > 0 || msgUnread > 0
}
