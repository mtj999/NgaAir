package com.ngaair.client.data.topic

import android.util.Base64
import com.ngaair.client.data.HtmlEntities
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumIcons
import com.ngaair.client.data.network.NgaJson
import org.json.JSONArray
import org.json.JSONObject

/** 解析 thread.php lite=js 帖子列表。 */
object TopicListParser {

    private const val MAX_PREVIEW = 3
    private val IMAGE_EXT = Regex("""\.(jpe?g|png|gif|webp)(\?.*)?$""", RegexOption.IGNORE_CASE)

    private const val BIT_RED = 0x01
    private const val BIT_BLUE = 0x02
    private const val BIT_GREEN = 0x04
    private const val BIT_ORANGE = 0x08
    private const val BIT_SILVER = 0x10
    private const val BIT_BOLD = 0x20
    private const val BIT_ITALIC = 0x40
    private const val BIT_UNDERLINE = 0x80

    /** type：合集镜像（tid → stid）。 */
    private const val TYPE_SHORTCUT_STID = 0x8000L
    /** type：版块镜像（fid 在 topic_misc_var）。 */
    private const val TYPE_SHORTCUT_FID = 0x200000L

    fun parse(raw: String, page: Int): TopicListPage {
        val root = NgaJson.parseObject(raw)
        NgaJson.firstErrorMessage(root)?.let { throw IllegalStateException(it) }

        val data = when {
            root.optJSONObject("data") != null -> root.getJSONObject("data")
            root.has("__T") -> root
            else -> root
        }

        val pageSize = data.optInt("__T__ROWS_PAGE", 0).takeIf { it > 0 }
            ?: data.optInt("__R__ROWS_PAGE", 35).takeIf { it > 0 }
            ?: 35
        val totalRows = when {
            data.has("__ROWS") && !data.isNull("__ROWS") -> {
                val v = data.opt("__ROWS")
                when (v) {
                    is Number -> v.toInt()
                    is String -> v.toIntOrNull() ?: 0
                    else -> data.optInt("__T__ROWS", 0)
                }
            }
            else -> data.optInt("__T__ROWS", 0)
        }

        val attachBase = data.optString("__ATTACH_BASE", "").trim()
            .ifBlank { NgaUrls.ATTACH_BASE }
            .let { base ->
                when {
                    base.startsWith("//") -> "https:$base"
                    base.startsWith("http", ignoreCase = true) -> base
                    else -> NgaUrls.ATTACH_BASE
                }
            }
            .trimEnd('/') + "/"

        val forumObj = data.optJSONObject("__F")
        val toppedTopicId = scalar(forumObj, "topped_topic").orEmpty()
            .ifBlank { scalar(forumObj, "topped_topic_id").orEmpty() }
        val forumName = HtmlEntities.decode(
            forumObj?.optString("name").orEmpty(),
        ).trim()
        val forumInfo = HtmlEntities.decode(
            forumObj?.optString("info").orEmpty(),
        ).trim()
        val subforums = parseSubforums(forumObj)
        val forumHeader = parseForumHeader(data.optJSONObject("header"))
            ?: parseForumHeader(forumObj?.optJSONObject("header"))
            ?: toppedTopicId.takeIf { it.isNotBlank() }?.let { tid ->
                ForumHeader(title = "版头", openType = 1, openData = tid)
            }

        val topicsObj = data.optJSONObject("__T")
        val topics = mutableListOf<TopicSummary>()
        if (topicsObj != null) {
            val names = topicsObj.names()
            if (names != null) {
                val keys = (0 until names.length()).map { names.optString(it) }
                    .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
                for (key in keys) {
                    val item = topicsObj.optJSONObject(key) ?: continue
                    parseTopic(item, attachBase, toppedTopicId)?.let { topics.add(it) }
                }
            }
        }

        return TopicListPage(
            topics = topics,
            page = page,
            pageSize = pageSize,
            totalRows = totalRows,
            subforums = subforums,
            toppedTopicId = toppedTopicId,
            forumName = forumName,
            forumInfo = forumInfo,
            forumHeader = forumHeader,
        )
    }

    private fun parseForumHeader(obj: JSONObject?): ForumHeader? {
        if (obj == null) return null
        val title = HtmlEntities.decode(obj.optString("title")).trim()
        val openData = scalar(obj, "opendata").orEmpty()
            .ifBlank { scalar(obj, "openData").orEmpty() }
        if (title.isBlank() && openData.isBlank()) return null
        val openType = when (val v = obj.opt("opentype") ?: obj.opt("openType")) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: 1
            else -> 1
        }
        return ForumHeader(
            title = title.ifBlank { "版头" },
            openType = openType,
            openData = openData,
        )
    }

    /** MNGA：这些 attributes 值表示子版帖会混入父版列表。 */
    private val SELECTED_ATTRIBUTES = setOf(7L, 558L, 542L, 2606L, 2590L, 4654L)

    private fun parseSubforums(forumObj: JSONObject?): List<SubforumItem> {
        if (forumObj == null) return emptyList()
        val sub = forumObj.optJSONObject("sub_forums") ?: forumObj.optJSONObject("subforums")
            ?: return emptyList()
        val out = mutableListOf<SubforumItem>()
        val names = sub.names() ?: return emptyList()
        for (i in 0 until names.length()) {
            val key = names.optString(i)
            val child = sub.optJSONObject(key) ?: continue
            parseSubforumChild(key, child)?.let { out += it }
        }
        return out.distinctBy { it.key }
    }

    private fun parseSubforumChild(key: String, child: JSONObject): SubforumItem? {
        val name = HtmlEntities.decode(
            child.optString("name").trim()
                .ifBlank { pairField(child, 1).orEmpty() },
        ).trim()
        if (name.isBlank()) return null
        val id0 = scalar(child, "fid")
            ?: scalar(child, "stid")
            ?: pairField(child, 0)
            ?: key.takeIf { it.isNotBlank() && it != "item" }
        if (id0.isNullOrBlank()) return null

        // 键「item」或整数 fid（含负 fid 如 -61154375）→ 子版；txxx / 仅 stid → 合集
        val isCollection = when {
            child.has("stid") && !child.has("fid") -> true
            key.equals("item", ignoreCase = true) -> false
            looksLikeSignedInt(key) -> false
            key.startsWith("t", ignoreCase = true) -> true
            !looksLikeSignedInt(id0) -> true
            else -> child.has("stid")
        }
        val fid = if (isCollection) {
            scalar(child, "fid")
        } else {
            id0
        }
        val stid = if (isCollection) {
            (scalar(child, "stid") ?: id0.removePrefix("t").removePrefix("T"))
                .takeIf { it.isNotBlank() && it != "0" }
        } else {
            scalar(child, "stid")?.takeIf { it != "0" }
        }
        if (fid.isNullOrBlank() && stid.isNullOrBlank()) return null

        val filterId = scalar(child, "tid")
            ?: pairField(child, 3)
            ?: ""
        val attributes = when (val v = child.opt("attributes") ?: child.opt("4") ?: child.opt("_4")) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: 0L
            else -> pairField(child, 4)?.toLongOrNull() ?: 0L
        }
        val allowChecked = when (val v = child.opt("allow_checked")) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v == "1" || v.equals("true", ignoreCase = true)
            else -> null
        }
        val checked = when (val v = child.opt("checked")) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v == "1" || v.equals("true", ignoreCase = true)
            else -> null
        }
        val filterable = when {
            isCollection -> false
            allowChecked != null -> allowChecked && filterId.isNotBlank()
            else -> attributes > 40 && filterId.isNotBlank()
        }
        val selected = when {
            checked != null -> checked
            else -> attributes in SELECTED_ATTRIBUTES
        }

        val iconId = ForumIcons.resolveIconId(
            icon = child.optString("icon").trim().takeIf { it.isNotEmpty() },
            id = id0,
            fid = fid,
            stid = stid,
        )
        val info = HtmlEntities.decode(
            child.optString("info").trim()
                .ifBlank { pairField(child, 2).orEmpty() },
        ).trim()
        return SubforumItem(
            forum = Forum(
                fid = fid?.takeIf { it.isNotBlank() },
                stid = stid,
                name = name,
                info = info,
                iconUrl = ForumIcons.urlOrPlaceholder(iconId),
            ),
            filterId = filterId,
            attributes = attributes,
            selected = selected,
            filterable = filterable,
            isCollection = isCollection,
        )
    }

    /** 兼容数组式子版字段：0/_0/「0」。 */
    private fun pairField(obj: JSONObject, index: Int): String? {
        return scalar(obj, index.toString())
            ?: scalar(obj, "_$index")
            ?: obj.optString(index.toString()).trim().takeIf { it.isNotEmpty() }
    }

    /** 整数 fid 键：274 / -61154375；排除 t18112805 这类合集键。 */
    private fun looksLikeSignedInt(raw: String): Boolean {
        val s = raw.trim()
        if (s.isEmpty()) return false
        val body = if (s[0] == '-') s.substring(1) else s
        return body.isNotEmpty() && body.all { it.isDigit() }
    }

    private fun parseTopic(
        obj: JSONObject,
        attachBase: String,
        toppedTopicId: String,
    ): TopicSummary? {
        val rawTid = scalar(obj, "tid") ?: return null
        // 镜像空壳帖：列表 tid 是壳，真帖在 quote_from（非空且非 0）
        val quoteFrom = scalar(obj, "quote_from")
            ?.takeIf { it.isNotBlank() && it != "0" }
        val tid = quoteFrom ?: rawTid
        val title = obj.optString("subject").trim()
            .ifBlank { obj.optString("title").trim() }
        if (title.isBlank()) return null

        val style = parseTitleStyle(obj)
        val typeBits = when (val v = obj.opt("type")) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: 0L
            else -> 0L
        }
        // 0x400：常见置顶位；另与版块 topped_topic 对齐（壳 id / 真 id 都认）
        val pinned = rawTid == toppedTopicId || tid == toppedTopicId ||
            (typeBits and 0x400L) != 0L
        val decodedTitle = decodeHtmlLite(title)
        // 版面捷径仍用列表原始 tid（0x8000 时 tid 即 stid）
        val shortcut = parseShortcutForum(obj, rawTid, typeBits, decodedTitle)
        // lite=js：版块名在 parent.2；官方 __output 才有 forumname
        val parentObj = obj.optJSONObject("parent")
        val forumName = decodeHtmlLite(
            obj.optString("forumname").trim()
                .ifBlank { obj.optString("forum_name").trim() }
                .ifBlank { parentObj?.optString("name").orEmpty().trim() }
                .ifBlank { parentObj?.let { pairField(it, 2) }.orEmpty() },
        )
        // lite=js 用户回复正文在 __P；部分接口用 post
        val postObj = obj.optJSONObject("__P") ?: obj.optJSONObject("post")
        val pid = scalar(postObj, "pid").orEmpty()
            .ifBlank { scalar(obj, "pid").orEmpty() }
            .takeIf { it != "0" }
            .orEmpty()
        val rawContent = postObj?.optString("content").orEmpty().trim()
            .ifBlank { obj.optString("content").trim() }
        val replyPreview = stripToPreview(rawContent)
        val replyPostDate = when (val v = postObj?.opt("postdate")) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull() ?: 0L
            else -> 0L
        }

        val listKey = when {
            pid.isNotBlank() -> "$rawTid:$pid"
            else -> rawTid
        }
        return TopicSummary(
            tid = tid,
            title = decodedTitle,
            author = obj.optString("author").trim(),
            authorId = scalar(obj, "authorid").orEmpty(),
            replies = obj.optInt("replies", 0),
            lastPoster = obj.optString("lastposter").trim(),
            lastPostSec = obj.optLong("lastpost", 0L),
            postDateSec = when {
                replyPostDate > 0L -> replyPostDate
                obj.optLong("postdate", 0L) > 0L -> obj.optLong("postdate", 0L)
                else -> 0L
            },
            recommend = obj.optInt("recommend", 0),
            typeBits = typeBits,
            pinned = pinned,
            shortcutForum = shortcut,
            listKey = listKey,
            previewUrls = if (shortcut != null) {
                emptyList()
            } else {
                parsePreviewUrls(obj.optJSONObject("attachs"), attachBase)
            },
            titleBold = style.bold || shortcut != null,
            titleItalic = style.italic,
            titleUnderline = style.underline,
            titleColor = style.color,
            forumName = forumName,
            pid = pid,
            replyPreview = replyPreview,
        )
    }

    /** 回复摘要：先收「回复 xxx：」，再去 UBB/HTML，压空白，供最多两行展示。 */
    private fun stripToPreview(raw: String): String {
        if (raw.isBlank()) return ""
        var text = HtmlEntities.decode(raw)
        text = PostContentParser.rewriteReplyMeta(text)
        text = text.replace(Regex("""\[quote[^\]]*][\s\S]*?\[/quote]""", RegexOption.IGNORE_CASE), " ")
        text = text.replace(Regex("""\[collapse[^\]]*][\s\S]*?\[/collapse]""", RegexOption.IGNORE_CASE), " ")
        text = text.replace(Regex("""\[img][\s\S]*?\[/img]""", RegexOption.IGNORE_CASE), " ")
        text = text.replace(Regex("""\[s:[^\]]+]""", RegexOption.IGNORE_CASE), " ")
        text = text.replace(Regex("""\[[^\]]+]"""), " ")
        text = text.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), " ")
        text = text.replace(Regex("""<[^>]+>"""), " ")
        text = text.replace(Regex("""\s+"""), " ").trim()
        // 摘要单行：冒号后留一空格，避免「回复名：正文」粘连
        return text.replace(Regex("""(回复[^：]*：)\s*"""), "$1 ").trim()
    }

    /**
     * 版面镜像识别：
     * - type & 0x8000：tid 即合集 stid
     * - type & 0x200000：fid 在 topic_misc_var
     * - forum_as_set / is_forum + as_forum_fid：接口直出字段
     */
    private fun parseShortcutForum(
        obj: JSONObject,
        tid: String,
        typeBits: Long,
        title: String,
    ): Forum? {
        val forumName = title
            .removePrefix("[版面镜像]")
            .removePrefix("［版面镜像］")
            .trim()
            .ifBlank { title }

        val forumAsSet = when (val v = obj.opt("forum_as_set")) {
            is Number -> v.toLong().takeIf { it != 0L }?.toString()
            is String -> v.trim().takeIf { it.isNotEmpty() && it != "0" }
            else -> null
        }
        val asForumFid = obj.optString("as_forum_fid").trim()
            .ifBlank { obj.optString("asForumFid").trim() }
            .takeIf { it.isNotEmpty() && it != "0" }
        val isForumFlag = when (val v = obj.opt("is_forum")) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v == "1" || v.equals("true", ignoreCase = true)
            else -> false
        }

        return when {
            (typeBits and TYPE_SHORTCUT_STID) != 0L -> Forum(
                stid = tid,
                name = forumName,
            )
            (typeBits and TYPE_SHORTCUT_FID) != 0L -> {
                val fid = shortcutFidFromMiscVar(obj) ?: asForumFid ?: forumAsSet
                if (fid.isNullOrBlank()) null
                else Forum(fid = fid, name = forumName)
            }
            forumAsSet != null -> Forum(fid = forumAsSet, name = forumName)
            isForumFlag && asForumFid != null -> Forum(fid = asForumFid, name = forumName)
            else -> null
        }
    }

    /**
     * lite=js 下 topic_misc_var 形如 `{"3":fid,"1":styleBits}`：
     * 键 3 才是镜像 fid；键 1（及 topic_misc_var_bit1）是标题样式位（如 32=加粗），绝不能当 fid。
     */
    private fun shortcutFidFromMiscVar(obj: JSONObject): String? {
        when (val raw = obj.opt("topic_misc_var")) {
            is JSONObject -> {
                scalar(raw, "3")?.let { return it }
                when (val item = raw.opt("item")) {
                    is Number -> return item.toLong().takeIf { it != 0L }?.toString()
                    is String -> return item.trim().takeIf { it.isNotEmpty() && it != "0" }
                    is JSONArray -> {
                        for (i in item.length() - 1 downTo 0) {
                            miscScalar(item.opt(i))?.let { return it }
                        }
                    }
                }
            }
            is JSONArray -> {
                for (i in raw.length() - 1 downTo 0) {
                    miscScalar(raw.opt(i))?.let { return it }
                }
            }
            else -> miscScalar(raw)?.let { return it }
        }
        return null
    }

    /** 数组回退时丢掉明显是标题样式位的值。 */
    private fun miscScalar(value: Any?): String? = when (value) {
        is Number -> {
            val n = value.toLong()
            when (n) {
                0L, 32L, 64L, 128L -> null
                else -> n.toString()
            }
        }
        is String -> {
            val s = value.trim()
            if (s.isEmpty() || s == "0") null
            else s.toLongOrNull()?.let { miscScalar(it) } ?: s
        }
        else -> null
    }

    private data class TitleStyle(
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val color: TopicTitleColor = TopicTitleColor.NONE,
    )

    private fun parseTitleStyle(obj: JSONObject): TitleStyle {
        var bold = false
        var italic = false
        var underline = false
        var color = TopicTitleColor.NONE

        val bits = parseTopicMiscBits(obj.optString("topic_misc", "").trim())
        if (bits != null) {
            bold = bits and BIT_BOLD != 0
            italic = bits and BIT_ITALIC != 0
            underline = bits and BIT_UNDERLINE != 0
            color = when {
                bits and BIT_RED != 0 -> TopicTitleColor.RED
                bits and BIT_BLUE != 0 -> TopicTitleColor.BLUE
                bits and BIT_GREEN != 0 -> TopicTitleColor.GREEN
                bits and BIT_ORANGE != 0 -> TopicTitleColor.ORANGE
                bits and BIT_SILVER != 0 -> TopicTitleColor.SILVER
                else -> TopicTitleColor.NONE
            }
        }

        val titleFont = obj.optJSONObject("titlefont")
            ?: obj.optJSONObject("titleFont")
        if (titleFont != null) {
            if (titleFont.optBoolean("bold", false)) bold = true
            if (titleFont.optBoolean("italic", false)) italic = true
            if (titleFont.optBoolean("underline", false)) underline = true
            val named = colorFromName(titleFont.optString("color", ""))
            if (named != TopicTitleColor.NONE) color = named
        }

        return TitleStyle(bold = bold, italic = italic, underline = underline, color = color)
    }

    private fun colorFromName(raw: String): TopicTitleColor {
        val name = raw.lowercase()
        return when {
            name.contains("red") -> TopicTitleColor.RED
            name.contains("blue") -> TopicTitleColor.BLUE
            name.contains("green") -> TopicTitleColor.GREEN
            name.contains("orange") -> TopicTitleColor.ORANGE
            name.contains("silver") -> TopicTitleColor.SILVER
            else -> TopicTitleColor.NONE
        }
    }

    /** topic_misc：Base64 包，type=1 后跟 4 字节大端字体位。 */
    private fun parseTopicMiscBits(raw: String): Int? {
        if (raw.isBlank()) return null
        val bytes = decodeBase64Flexible(raw) ?: return null
        var cursor = 0
        while (cursor < bytes.size) {
            val dataType = bytes[cursor].toInt() and 0xFF
            cursor += 1
            if (cursor + 4 > bytes.size) break
            val value = ((bytes[cursor].toInt() and 0xFF) shl 24) or
                ((bytes[cursor + 1].toInt() and 0xFF) shl 16) or
                ((bytes[cursor + 2].toInt() and 0xFF) shl 8) or
                (bytes[cursor + 3].toInt() and 0xFF)
            cursor += 4
            when (dataType) {
                1 -> return value
                2 -> continue
                else -> break
            }
        }
        return null
    }

    private fun decodeBase64Flexible(raw: String): ByteArray? {
        val cleaned = raw.trim().replace('-', '+').replace('_', '/')
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return runCatching {
            Base64.decode(padded, Base64.DEFAULT)
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun parsePreviewUrls(attachs: JSONObject?, attachBase: String): List<String> {
        if (attachs == null) return emptyList()
        val names = attachs.names() ?: return emptyList()
        val out = ArrayList<String>(MAX_PREVIEW)
        for (i in 0 until names.length()) {
            if (out.size >= MAX_PREVIEW) break
            val item = attachs.optJSONObject(names.optString(i)) ?: continue
            val path = item.optString("attachurl").trim()
                .ifBlank { item.optString("url").trim() }
            if (path.isBlank() || !IMAGE_EXT.containsMatchIn(path)) continue
            val full = resolveAttachUrl(path, attachBase) ?: continue
            out += NgaUrls.toThumbJpg(full)
        }
        return out
    }

    private fun resolveAttachUrl(path: String, attachBase: String): String? =
        NgaUrls.resolveAttachmentUrl(path, attachBase)

    private fun scalar(obj: JSONObject?, key: String): String? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        return when (val v = obj.get(key)) {
            is Number -> v.toLong().toString()
            is String -> v.trim().takeIf { it.isNotEmpty() }
            else -> v.toString().trim().takeIf { it.isNotEmpty() }
        }
    }

    private fun decodeHtmlLite(text: String): String = HtmlEntities.decode(text)
}
