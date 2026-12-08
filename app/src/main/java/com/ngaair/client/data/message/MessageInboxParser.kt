package com.ngaair.client.data.message

import com.ngaair.client.data.HtmlEntities
import com.ngaair.client.data.network.NgaJson
import org.json.JSONArray
import org.json.JSONObject

object MessageInboxParser {

    /**
     * @return interactions, 私信提醒预览, get_all 的 unread 字段（无则 0）
     * 注意：无未读时 get_all 仍会返回整箱历史，不能用「列表非空」当未读。
     */
    fun parseNoti(raw: String): Triple<List<InteractionItem>, String, Int> {
        val root = NgaJson.parseObject(raw)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(cleanError(it)) }
        val data0 = root.optJSONObject("data")?.optJSONObject("0")
            ?: root.optJSONObject("data")
            ?: root.optJSONObject("0")
            ?: return Triple(emptyList(), "", 0)

        // 0=回复/互动，2=系统/赞踩等；都进互动列表。1=私信提醒只取预览。
        val interactions = (
            parseInteractionArray(data0.opt("0")) +
                parseInteractionArray(data0.opt("2"))
            )
            .distinctBy { it.id }
            .sortedByDescending { it.timestampSec }
        val pmPreview = parsePmNotiPreview(data0.opt("1"))
        val unread = when (val v = data0.opt("unread")) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: 0
            else -> 0
        }
        return Triple(interactions, pmPreview, unread.coerceAtLeast(0))
    }

    /** noti __act=if：回复/私信/系统未读条数。 */
    fun parseNotiStatus(raw: String): NotiUnreadStatus {
        val root = NgaJson.parseObject(raw)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(cleanError(it)) }
        val data0 = root.optJSONObject("data")?.optJSONObject("0")
            ?: root.optJSONObject("0")
            ?: return NotiUnreadStatus()
        return NotiUnreadStatus(
            hasUnread = intField(data0, "0") > 0,
            replyUnread = intField(data0, "2"),
            msgUnread = intField(data0, "3"),
            sysUnread = intField(data0, "4"),
        )
    }

    fun parsePrivateList(raw: String, page: Int = 1): MessageSessionPage {
        val root = NgaJson.parseObject(raw)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(cleanError(it)) }
        val data = root.optJSONObject("data") ?: root
        val listRoot = data.optJSONObject("0") ?: data

        val out = mutableListOf<PrivateMessageSummary>()
        val names = listRoot.names()
        if (names != null) {
            for (n in 0 until names.length()) {
                val key = names.optString(n)
                if (key == "rowsPerPage" || key == "nextPage" || key == "currentPage") continue
                val item = listRoot.optJSONObject(key) ?: continue
                parsePm(item)?.let { out.add(it) }
            }
        }
        val items = out
            .distinctBy { it.mid }
            .sortedByDescending { it.lastModifySec.takeIf { t -> t > 0 } ?: it.timeSec }
        val safePage = page.coerceAtLeast(1)
        return MessageSessionPage(
            items = items,
            page = safePage,
            hasMore = hasNextPage(listRoot),
        )
    }

    /**
     * @param newestFirst 系统/签到类会话：新上旧下；私聊保持旧上新下。
     */
    fun parsePrivateDetail(
        raw: String,
        mid: String,
        page: Int = 1,
        newestFirst: Boolean = false,
    ): MessageDetailPage {
        val root = NgaJson.parseObject(raw)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(cleanError(it)) }
        val data = root.optJSONObject("data")?.optJSONObject("0")
            ?: root.optJSONObject("0")
        if (data == null) {
            return MessageDetailPage(
                detail = PrivateMessageDetail(mid = mid, posts = emptyList()),
                page = page.coerceAtLeast(1),
                hasMore = false,
            )
        }

        val userNames = mutableMapOf<String, String>()
        data.optJSONObject("userInfo")?.let { users ->
            val names = users.names() ?: return@let
            for (i in 0 until names.length()) {
                val u = users.optJSONObject(names.optString(i)) ?: continue
                val uid = scalar(u, "uid") ?: continue
                val name = u.optString("username").trim()
                if (name.isNotEmpty()) userNames[uid] = name
            }
        }
        parseParticipants(data.optString("allUsers").ifBlank { data.optString("all_user") })
            .forEach { (uid, name) -> if (name.isNotEmpty()) userNames.putIfAbsent(uid, name) }

        val posts = mutableListOf<PrivateMessagePost>()
        val msgs = data.optJSONObject("allmsgs")
        if (msgs != null) {
            val names = msgs.names()
            if (names != null) {
                for (i in 0 until names.length()) {
                    val obj = msgs.optJSONObject(names.optString(i)) ?: continue
                    parsePost(obj)?.let { posts.add(it) }
                }
            }
        } else {
            // 部分返回把楼层直接挂在 data.0 数字键下
            val names = data.names()
            if (names != null) {
                for (i in 0 until names.length()) {
                    val key = names.optString(i)
                    if (key.toIntOrNull() == null) continue
                    val obj = data.optJSONObject(key) ?: continue
                    parsePost(obj)?.let { posts.add(it) }
                }
            }
        }
        if (newestFirst) {
            posts.sortByDescending { it.timeSec }
        } else {
            posts.sortBy { it.timeSec }
        }
        val safePage = page.coerceAtLeast(1)
        return MessageDetailPage(
            detail = PrivateMessageDetail(mid = mid, posts = posts, userNames = userNames),
            page = safePage,
            hasMore = hasNextPage(data),
        )
    }

    /** 站点 nextPage 非空且非 0 → 还有下一页。 */
    private fun hasNextPage(obj: JSONObject?): Boolean {
        if (obj == null) return false
        return when (val v = obj.opt("nextPage")) {
            null, JSONObject.NULL -> false
            is Number -> v.toInt() > 0
            is String -> {
                val t = v.trim()
                t.isNotEmpty() && t != "0"
            }
            else -> false
        }
    }

    private fun parseInteractionArray(raw: Any?): List<InteractionItem> {
        val list = mutableListOf<InteractionItem>()
        when (raw) {
            is JSONArray -> {
                for (i in 0 until raw.length()) {
                    val obj = raw.optJSONObject(i) ?: continue
                    parseInteraction(obj)?.let { list.add(it) }
                }
            }
            is JSONObject -> {
                val names = raw.names() ?: return emptyList()
                val keys = (0 until names.length()).map { names.optString(it) }
                    .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
                for (key in keys) {
                    val obj = raw.optJSONObject(key) ?: continue
                    parseInteraction(obj)?.let { list.add(it) }
                }
            }
        }
        return list.sortedByDescending { it.timestampSec }
    }

    private fun parseInteraction(obj: JSONObject): InteractionItem? {
        val type = intField(obj, "0")
        // 10/11/12 是短消息通知，不当互动展开
        if (type == 10 || type == 11 || type == 12) return null
        // 无类型字段时 intField 得 0，与「类别 0」区分不开；缺省当未知
        val resolvedType = if (!obj.has("0") || obj.isNull("0")) -1 else type
        val userId = scalar(obj, "1").orEmpty()
        val userName = obj.optString("2").trim().ifBlank { "用户" }
        val subject = decodeLite(obj.optString("5"))
        val tid = scalar(obj, "6").orEmpty()
        if (tid.isBlank()) return null
        // 7=新回复 pid（跳楼用）；8=被回复的 pid，仅作兜底
        val pid = scalar(obj, "7").orEmpty().ifBlank { scalar(obj, "8").orEmpty() }
        val page = intField(obj, "10").coerceAtLeast(1)
        val ts = when (val v = obj.opt("9")) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: 0L
            else -> 0L
        }
        val kind = InteractionKind.fromCode(resolvedType)
        return InteractionItem(
            id = "$ts-$resolvedType-$tid-$pid",
            kind = kind,
            userId = userId,
            userName = userName,
            subject = subject.ifBlank { "帖子" },
            tid = tid,
            pid = pid,
            page = page,
            timestampSec = ts,
        )
    }

    private fun parsePmNotiPreview(raw: Any?): String {
        val items = mutableListOf<JSONObject>()
        when (raw) {
            is JSONArray -> {
                for (i in 0 until raw.length()) {
                    raw.optJSONObject(i)?.let { items.add(it) }
                }
            }
            is JSONObject -> {
                val names = raw.names() ?: return ""
                for (i in 0 until names.length()) {
                    raw.optJSONObject(names.optString(i))?.let { items.add(it) }
                }
            }
        }
        if (items.isEmpty()) return ""
        val first = items.first()
        val name = first.optString("2").trim()
        return when {
            name.isBlank() || isSystemSenderName(name) -> "有新的私信"
            else -> "${name} 发来私信"
        }
    }

    private fun intField(obj: JSONObject, key: String): Int {
        if (!obj.has(key) || obj.isNull(key)) return 0
        return when (val v = obj.get(key)) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: 0
            else -> 0
        }
    }

    private fun parsePm(obj: JSONObject): PrivateMessageSummary? {
        val mid = scalar(obj, "mid") ?: return null
        val fromUid = scalar(obj, "from").orEmpty()
        val lastFromUid = scalar(obj, "last_from").orEmpty()
        val fromUser = obj.optString("from_username").trim()
        val lastFromUser = obj.optString("last_from_username").trim()
        val participants = LinkedHashMap<String, String>()
        parseParticipants(
            obj.optString("all_user").ifBlank { obj.optString("allUsers") },
        ).forEach { (uid, name) -> participants[uid] = name }
        if (fromUid.isNotBlank() && fromUser.isNotBlank()) {
            participants.putIfAbsent(fromUid, fromUser)
        }
        if (lastFromUid.isNotBlank() && lastFromUser.isNotBlank()) {
            participants.putIfAbsent(lastFromUid, lastFromUser)
        }
        return PrivateMessageSummary(
            mid = mid,
            subject = decodeLite(obj.optString("subject")).ifBlank { "私信" },
            fromUid = fromUid,
            fromUser = fromUser,
            lastFromUid = lastFromUid,
            lastFromUser = lastFromUser,
            timeSec = obj.optLong("time", 0L),
            lastModifySec = obj.optLong("last_modify", 0L),
            bit = obj.optInt("bit", 0),
            participants = participants,
        )
    }

    private fun parsePost(obj: JSONObject): PrivateMessagePost? {
        val id = scalar(obj, "id") ?: return null
        // 正文保留 UBB（如 [quote]），展示时再解析；仅做实体与换行预处理
        val rawContent = obj.optString("content")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        return PrivateMessagePost(
            id = id,
            fromUid = scalar(obj, "from").orEmpty(),
            subject = decodeLite(obj.optString("subject")),
            content = rawContent,
            timeSec = obj.optLong("time", 0L),
        )
    }

    /** all_user / allUsers：uid\tname\tuid\tname… */
    private fun parseParticipants(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val parts = raw.split('\t', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size < 2) return emptyMap()
        val out = LinkedHashMap<String, String>()
        var i = 0
        while (i + 1 < parts.size) {
            val uid = parts[i]
            val name = parts[i + 1]
            if (uid.toLongOrNull() != null || uid.all { it.isDigit() }) {
                out[uid] = name
                i += 2
            } else {
                i += 1
            }
        }
        return out
    }

    private fun scalar(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return when (val v = obj.get(key)) {
            is Number -> v.toLong().toString()
            is String -> v.trim().takeIf { it.isNotEmpty() }
            else -> v.toString().trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun decodeLite(text: String): String {
        return HtmlEntities.decode(text)
            .replace("<br/>", "\n", ignoreCase = true)
            .replace("<br>", "\n", ignoreCase = true)
            .replace(Regex("<[^>]+>"), "")
            .trim()
    }

    private fun cleanError(msg: String): String =
        msg.substringAfter(':').trim().ifBlank { msg }
}
