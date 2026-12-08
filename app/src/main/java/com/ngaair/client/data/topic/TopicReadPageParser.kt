package com.ngaair.client.data.topic

import com.ngaair.client.data.HtmlBreaks
import com.ngaair.client.data.HtmlEntities
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHtmlMessage
import com.ngaair.client.data.user.AvatarUrls
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * 把 read.php 返回的整页 HTML 收成 [TopicDetailPage]。
 * 站点楼层在 DOM，用户名/赞踩等在页面脚本里，这里一次性抽齐再交给现有正文解析。
 */
object TopicReadPageParser {

    /** postArg.proc type：锁定（不允许编辑/回复）。 */
    private const val TYPE_LOCKED = 1024L
    /** postArg.proc type：本楼发言被处罚（网页折叠正文）。 */
    private const val TYPE_PUNISHED = 2048L

    private val reUid = Regex("""[?&]uid=(\d+)""", RegexOption.IGNORE_CASE)
    private val reTid = Regex("""[?&]tid=(\d+)""", RegexOption.IGNORE_CASE)
    private val reFid = Regex("""thread\.php\?fid=(-?\d+)""", RegexOption.IGNORE_CASE)
    private val rePageBag = Regex(
        """var\s+__PAGE\s*=\s*\{([^}]+)\}""",
        RegexOption.IGNORE_CASE,
    )
    private val rePageSlot = Regex(
        """(\d+)\s*:\s*(?:'([^']*)'|"([^"]*)"|(-?\d+))""",
    )
    private val reTag = Regex("""<[^>]+>""")
    private val reAttachField = Regex("""(\w+)\s*:\s*'((?:\\'|[^'])*)'""")
    private val rePostAttach = Regex("""postattach(\d+)""", RegexOption.IGNORE_CASE)

    /**
     * @param onlyLouZero 版头等场景：只解析 0 楼正文，其余楼层跳过（仍下整页 HTML）。
     */
    fun parse(
        html: String,
        page: Int,
        tidHint: String = "",
        onlyLouZero: Boolean = false,
    ): TopicDetailPage {
        val source = html.trim()
        if (source.isEmpty()) throw IllegalStateException("帖子内容为空")
        ensureReadableThread(source)

        val doc = Jsoup.parse(source)
        // 避免 prettyPrint 在 <br> 后再插字面换行，叠成双空行
        doc.outputSettings().prettyPrint(false)
        val scripts = doc.select("script").joinToString("\n") { it.data() }
        val profiles = loadProfiles(scripts.ifBlank { source })
        val metaByLou = loadFloorScriptMeta(scripts)
        val attachByLou = loadAttachmentsByLou(scripts, NgaUrls.ATTACH_BASE)
        val paging = readPaging(scripts.ifBlank { source }, page)

        val floorNodes = doc.select("tr.postrow")
        if (floorNodes.isEmpty()) {
            throw IllegalStateException("帖子楼层为空或页面结构已变")
        }

        val floors = ArrayList<TopicFloor>(if (onlyLouZero) 1 else floorNodes.size)
        for ((index, node) in floorNodes.withIndex()) {
            val floor = buildFloor(
                node = node,
                index = index,
                profiles = profiles,
                metaByLou = metaByLou,
                attachByLou = attachByLou,
                onlyLouZero = onlyLouZero,
            ) ?: continue
            floors += floor
            if (onlyLouZero && floor.lou == 0) break
        }
        if (floors.isEmpty()) throw IllegalStateException("帖子楼层解析失败")

        val title = pickTitle(doc, floors)
        // 0 楼 subject 就是帖子总标题：已进 title，楼内清空，UI 统一「有 subject 就画」不重复
        val floorsOut = floors.map { f ->
            if (f.lou == 0 && f.subject.isNotBlank()) f.copy(subject = "") else f
        }
        val tid = tidHint.ifBlank { reTid.find(source)?.groupValues?.getOrNull(1).orEmpty() }
        val fid = reFid.find(source)?.groupValues?.getOrNull(1).orEmpty()
        val forumName = doc.select("a[href*=thread.php?fid=]")
            .asSequence()
            .map { it.text().trim() }
            .firstOrNull { it.isNotEmpty() && it != title }
            .orEmpty()

        val pageSize = paging.pageSize.takeIf { it > 0 } ?: 20
        // 版头 onlyLouZero：totalRows=本页楼数 → totalPages 自然为 1，UI 不必再裁
        val totalRows = when {
            onlyLouZero -> floorsOut.size
            paging.totalPages > 0 ->
                ((paging.totalPages - 1) * pageSize + floorsOut.size).coerceAtLeast(floorsOut.size)
            else -> floorsOut.size
        }

        // 楼主只认 0 楼；第 2 页起没有 0 楼时留空，避免把本页首楼当成楼主
        val opFloor = floorsOut.firstOrNull { it.lou == 0 }
        val lockedByType = floorsOut.any { (it.typeBits and TYPE_LOCKED) != 0L }
        return TopicDetailPage(
            tid = tid,
            fid = fid,
            stid = "",
            title = title,
            forumName = forumName,
            authorId = opFloor?.authorId.orEmpty(),
            authorName = opFloor?.authorName.orEmpty(),
            floors = floorsOut,
            page = if (onlyLouZero) 1 else paging.current.coerceAtLeast(1),
            pageSize = pageSize,
            totalRows = totalRows,
            attachBase = NgaUrls.ATTACH_BASE,
            locked = looksLocked(source) || lockedByType,
        )
    }

    private fun ensureReadableThread(html: String) {
        val hasFloor = html.contains("postcontent", ignoreCase = true) ||
            html.contains("postrow", ignoreCase = true)
        if (hasFloor) return
        // 短错误页（锁定不可视 / 无权限等）优先用站点原文
        NgaHtmlMessage.firstErrorInfo(html)?.let { throw IllegalStateException(it) }
        when {
            html.contains("此帖子被锁定") || html.contains("帖子被锁定") ->
                throw IllegalStateException("此帖子被锁定")
            html.contains("访客不能直接访问") ||
                html.contains("需要登录") ||
                html.contains("没有权限") ->
                throw IllegalStateException("没有权限或需要登录")
            else -> throw IllegalStateException("帖子打开失败")
        }
    }

    private fun looksLocked(html: String): Boolean {
        return html.contains("主题已锁定") ||
            (html.contains("已锁定") && (html.contains("不能回复") || html.contains("禁止回复")))
    }

    private fun pickTitle(doc: Document, floors: List<TopicFloor>): String {
        doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        // 只用 0 楼 subject，勿拿本页首楼（第 2 页起可能是回复标题）
        floors.firstOrNull { it.lou == 0 }?.subject?.takeIf { it.isNotEmpty() }?.let { return it }
        val fromTag = doc.title()
            .substringBefore(" NGA")
            .substringBefore("论坛")
            .trim()
        return fromTag.ifBlank { "帖子" }
    }

    private fun buildFloor(
        node: Element,
        index: Int,
        profiles: Map<String, Profile>,
        metaByLou: Map<Int, FloorScriptMeta>,
        attachByLou: Map<Int, ContentBlock.Attachments>,
        onlyLouZero: Boolean = false,
    ): TopicFloor? {
        val louHint = node.selectFirst("a[name^=l]")?.attr("name")
            ?.removePrefix("l")
            ?.toIntOrNull()
        val scriptMeta = metaByLou[louHint ?: index] ?: metaByLou[index]
        val lou = scriptMeta?.lou ?: louHint ?: index
        // 版头：在抽正文/UBB 解析前就丢掉非 0 楼
        if (onlyLouZero && lou != 0) return null

        val authorNode = node.selectFirst("[id^=postauthor]")
        val uid = readUid(authorNode)
            .ifBlank { readUid(node.selectFirst("[id^=posterinfo] a[href*=uid=]")) }
        // 勿用 [id^=postcontent]：会先命中外层 postcontentandsubject，把标题并进正文
        val contentNode = node.selectFirst(".postcontent.ubbcode")
            ?: node.selectFirst("[id^=postcontent]:not([id*=andsubject])")
            ?: return null
        val subject = node.selectFirst("[id^=postsubject]")?.text()?.trim().orEmpty()
        val body = stripMarkupKeepUbb(contentNode.html())
        if (body.isBlank() && subject.isBlank()) return null

        val profile = profiles[uid]
        val rawBody = body
        val typeBits = scriptMeta?.typeBits ?: 0L
        val blocks = PostContentParser.parse(rawBody, NgaUrls.ATTACH_BASE)
            .ifEmpty {
                listOf(ContentBlock.Text(HtmlEntities.decode(rawBody).ifBlank { " " }))
            }
            .let { parsed ->
                val attach = attachByLou[lou]
                if (attach == null) parsed else parsed + attach
            }

        return TopicFloor(
            pid = scriptMeta?.pid?.takeIf { it.isNotBlank() && it != "0" } ?: "0",
            lou = lou.coerceAtLeast(0),
            authorId = uid,
            authorName = displayName(authorNode, uid, profile),
            avatarUrl = AvatarUrls.resolve(profile?.avatar.orEmpty(), uid),
            fromClient = scriptMeta?.fromClient.orEmpty(),
            postDate = node.selectFirst("[id^=postdate]")?.text()?.trim().orEmpty(),
            postDateSec = scriptMeta?.postedAt ?: 0L,
            subject = HtmlEntities.decode(subject).trim(),
            contentRaw = rawBody,
            blocks = blocks,
            score = scriptMeta?.score ?: 0,
            typeBits = typeBits,
            punished = (typeBits and TYPE_PUNISHED) != 0L,
        )
    }

    private fun readUid(node: Element?): String {
        if (node == null) return ""
        val href = node.attr("href").ifBlank {
            node.selectFirst("a[href]")?.attr("href").orEmpty()
        }
        return reUid.find(href)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun displayName(authorNode: Element?, uid: String, profile: Profile?): String {
        val fromProfile = profile?.name?.trim().orEmpty()
        if (fromProfile.isNotEmpty() && !fromProfile.startsWith("UID:", ignoreCase = true)) {
            return fromProfile
        }
        authorNode?.attr("data-name")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        authorNode?.text()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        if (fromProfile.isNotEmpty()) return fromProfile
        return if (uid.isNotEmpty()) "UID:$uid" else "匿名"
    }

    /**
     * 从 `ubbcode.attach.load('postattachN', …, [ {...}, ... ], …)` 抽出各楼附件，
     * 供正文末「展开全部附件(N)」使用（HTML 主路径不再有 JSON attachs）。
     */
    private fun loadAttachmentsByLou(
        scripts: String,
        attachBase: String,
    ): Map<Int, ContentBlock.Attachments> {
        if (!scripts.contains("ubbcode.attach.load", ignoreCase = true)) return emptyMap()
        val out = LinkedHashMap<Int, ContentBlock.Attachments>()
        var from = 0
        while (true) {
            val loadAt = scripts.indexOf("ubbcode.attach.load", from, ignoreCase = true)
            if (loadAt < 0) break
            val slice = scripts.substring(loadAt)
            val louMatch = rePostAttach.find(slice)
            val lou = louMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            val arrayStart = if (louMatch != null) slice.indexOf('[', louMatch.range.last) else -1
            val arrayEnd = if (arrayStart >= 0) indexOfMatchingBracket(slice, arrayStart) else null
            if (lou == null || arrayEnd == null) {
                from = loadAt + 1
                continue
            }
            val items = parseAttachObjects(slice.substring(arrayStart + 1, arrayEnd), attachBase)
            if (items.isNotEmpty()) out[lou] = ContentBlock.Attachments(items)
            from = loadAt + arrayEnd + 1
        }
        return out
    }

    private fun indexOfMatchingBracket(text: String, openIndex: Int): Int? {
        var depth = 0
        var quote: Char? = null
        var i = openIndex
        while (i < text.length) {
            val c = text[i]
            if (quote != null) {
                if (c == '\\' && i + 1 < text.length) {
                    i += 2
                    continue
                }
                if (c == quote) quote = null
                i++
                continue
            }
            when (c) {
                '\'' -> quote = c
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
            i++
        }
        return null
    }

    private fun parseAttachObjects(body: String, attachBase: String): List<AttachmentItem> {
        val items = ArrayList<AttachmentItem>()
        var inObj = false
        val cur = StringBuilder()
        for (c in body) {
            when {
                c == '{' && !inObj -> {
                    inObj = true
                    cur.clear()
                }
                c == '}' && inObj -> {
                    parseOneAttach(cur.toString(), attachBase)?.let { items += it }
                    inObj = false
                    cur.clear()
                }
                inObj -> cur.append(c)
            }
        }
        return items
    }

    private fun parseOneAttach(raw: String, attachBase: String): AttachmentItem? {
        var url = ""
        var type = ""
        for (m in reAttachField.findAll(raw)) {
            when (m.groupValues[1]) {
                "url" -> url = m.groupValues[2]
                "type" -> type = m.groupValues[2]
            }
        }
        if (url.isBlank()) return null
        val full = resolveAttachUrl(url, attachBase)
        val ext = full.substringAfterLast('.', "").substringBefore('?').lowercase()
        return AttachmentItem(url = full, isImage = type.equals("img", ignoreCase = true), ext = ext)
    }

    private fun resolveAttachUrl(path: String, attachBase: String): String =
        NgaUrls.resolveAttachmentUrl(path, attachBase) ?: path.trim()

    /** 只把站点 `<br>` 收成换行（[HtmlBreaks] 保证 1br=1n）；不自造空行。 */
    private fun stripMarkupKeepUbb(html: String): String {
        // 优先用 DOM 抽 img，避免属性顺序/换行导致正则漏网
        val withImgUbb = replaceHtmlImagesWithUbb(html)
        return HtmlBreaks.brToNewlines(withImgUbb)
            .replace(reTag, "")
            .replace("&nbsp;", " ")
            .let(HtmlEntities::decode)
            // NBSP/emsp 等 trim 去不掉，收成普通空格再 trim，避免行首缩进
            .replace('\u00A0', ' ')
            .replace('\u2002', ' ')
            .replace('\u2003', ' ')
            .replace('\u2009', ' ')
            .trim()
    }

    private fun replaceHtmlImagesWithUbb(html: String): String {
        if (html.indexOf("<img", ignoreCase = true) < 0) return html
        val frag = Jsoup.parseBodyFragment(html)
        // 片段文档默认 prettyPrint，会搅乱 br/空白；与整页解析一致关掉
        frag.outputSettings().prettyPrint(false)
        frag.select("img").forEach { img ->
            val src = img.attr("src").trim()
                .ifBlank { img.attr("data-src").trim() }
                .ifBlank { img.attr("data-srclazy").trim() }
            val resolved = NgaUrls.resolveAttachmentUrl(src)
            if (resolved == null) {
                img.remove()
            } else {
                img.replaceWith(org.jsoup.nodes.TextNode("[img]$resolved[/img]"))
            }
        }
        return frag.body().html()
    }

    private data class Paging(val current: Int, val pageSize: Int, val totalPages: Int)

    private fun readPaging(scriptOrHtml: String, fallbackPage: Int): Paging {
        val body = rePageBag.find(scriptOrHtml)?.groupValues?.getOrNull(1) ?: return Paging(
            current = fallbackPage.coerceAtLeast(1),
            pageSize = 20,
            totalPages = 0,
        )
        var totalPages = 0
        var current = fallbackPage.coerceAtLeast(1)
        var pageSize = 20
        rePageSlot.findAll(body).forEach { m ->
            val key = m.groupValues[1].toIntOrNull() ?: return@forEach
            val value = m.groupValues[2]
                .ifEmpty { m.groupValues[3] }
                .ifEmpty { m.groupValues[4] }
                .toIntOrNull()
                ?: return@forEach
            when (key) {
                1 -> totalPages = value
                2 -> current = value.coerceAtLeast(1)
                3 -> pageSize = value.coerceAtLeast(1)
            }
        }
        return Paging(current = current, pageSize = pageSize, totalPages = totalPages)
    }

    /** 楼层头只需名与头像；级别/威望/发帖不解析。 */
    private data class Profile(
        val name: String,
        val avatar: String,
    )

    /** 从 userInfo.setAll({...}) 里按花括号配对抽出每位用户。 */
    private fun loadProfiles(source: String): Map<String, Profile> {
        val marker = source.indexOf("userInfo.setAll")
        if (marker < 0) return emptyMap()
        val brace = source.indexOf('{', marker)
        if (brace < 0) return emptyMap()
        val table = sliceBalancedObject(source, brace) ?: return emptyMap()
        val out = LinkedHashMap<String, Profile>()
        var i = 1
        while (i < table.lastIndex) {
            while (i < table.lastIndex && table[i] != '"') i++
            if (i >= table.lastIndex) break
            val keyEnd = table.indexOf('"', i + 1)
            if (keyEnd < 0) break
            val key = table.substring(i + 1, keyEnd)
            var j = keyEnd + 1
            while (j < table.lastIndex && table[j].isWhitespace()) j++
            if (j >= table.lastIndex || table[j] != ':') {
                i = keyEnd + 1
                continue
            }
            j++
            while (j < table.lastIndex && table[j].isWhitespace()) j++
            if (j >= table.lastIndex || table[j] != '{') {
                i = keyEnd + 1
                continue
            }
            val obj = sliceBalancedObject(table, j)
            if (obj == null) break
            if (key.all(Char::isDigit)) {
                val fields = readJsonFields(obj)
                out[key] = Profile(
                    name = fields["username"].orEmpty().ifBlank { fields["nickname"].orEmpty() },
                    avatar = fields["avatar"].orEmpty(),
                )
            }
            i = j + obj.length
        }
        return out
    }

    private data class FloorScriptMeta(
        val lou: Int,
        val pid: String,
        val typeBits: Long,
        val postedAt: Long,
        val score: Int,
        val fromClient: String,
    )

    /**
     * 页面每个楼层后会跟一段 `commonui.postArg.proc(...)`。
     * 先整页扫脚本，按楼层号建表，避免逐行在 DOM 里爬兄弟节点。
     * args[11] = type（1024 锁 / 2048 处罚），与官网 postArg 一致。
     */
    private fun loadFloorScriptMeta(scripts: String): Map<Int, FloorScriptMeta> {
        if (scripts.isEmpty()) return emptyMap()
        val out = LinkedHashMap<Int, FloorScriptMeta>()
        var from = 0
        while (true) {
            val hit = scripts.indexOf("postArg.proc(", from)
            if (hit < 0) break
            val open = hit + "postArg.proc(".length
            val close = indexOfMatchingParen(scripts, open - 1) ?: break
            val inside = scripts.substring(open, close)
            val args = splitTopLevelArgs(inside)
            val lou = args.getOrNull(0)?.trim()?.toIntOrNull()
            if (lou != null) {
                out[lou] = FloorScriptMeta(
                    lou = lou,
                    pid = cleanArg(args.getOrNull(10)),
                    typeBits = cleanArg(args.getOrNull(11)).toLongOrNull() ?: 0L,
                    postedAt = cleanArg(args.getOrNull(14)).toLongOrNull() ?: 0L,
                    score = scoreFromRecommendArg(cleanArg(args.getOrNull(15))),
                    fromClient = cleanArg(args.getOrNull(19)),
                )
            }
            from = close + 1
        }
        return out
    }

    private fun cleanArg(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty() || value == "null") return ""
        return value.trim('\'', '"')
    }

    private fun scoreFromRecommendArg(raw: String): Int {
        if (raw.isEmpty()) return 0
        val parts = raw.split(',')
        if (parts.size >= 3) {
            parts[0].trim().toIntOrNull()?.takeIf { it != 0 }?.let { return it }
            val up = parts[1].trim().toIntOrNull() ?: 0
            val down = parts[2].trim().toIntOrNull() ?: 0
            return up - down
        }
        return raw.toIntOrNull() ?: 0
    }

    private fun splitTopLevelArgs(text: String): List<String> {
        val out = ArrayList<String>(24)
        val buf = StringBuilder()
        var depth = 0
        var quote: Char? = null
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quote != null) {
                buf.append(c)
                if (c == '\\' && i + 1 < text.length) {
                    buf.append(text[i + 1])
                    i += 2
                    continue
                }
                if (c == quote) quote = null
                i++
                continue
            }
            when (c) {
                '\'', '"' -> {
                    quote = c
                    buf.append(c)
                }
                '(', '[', '{' -> {
                    depth++
                    buf.append(c)
                }
                ')', ']', '}' -> {
                    depth--
                    buf.append(c)
                }
                ',' -> if (depth == 0) {
                    out += buf.toString().trim()
                    buf.setLength(0)
                } else {
                    buf.append(c)
                }
                else -> buf.append(c)
            }
            i++
        }
        if (buf.isNotEmpty() || out.isNotEmpty()) out += buf.toString().trim()
        return out
    }

    private fun indexOfMatchingParen(text: String, openIndex: Int): Int? {
        if (openIndex !in text.indices || text[openIndex] != '(') return null
        var depth = 0
        var quote: Char? = null
        var i = openIndex
        while (i < text.length) {
            val c = text[i]
            if (quote != null) {
                if (c == '\\' && i + 1 < text.length) {
                    i += 2
                    continue
                }
                if (c == quote) quote = null
                i++
                continue
            }
            when (c) {
                '\'', '"' -> quote = c
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
            i++
        }
        return null
    }

    private fun sliceBalancedObject(text: String, openBrace: Int): String? {
        if (openBrace !in text.indices || text[openBrace] != '{') return null
        var depth = 0
        var quote: Char? = null
        var i = openBrace
        while (i < text.length) {
            val c = text[i]
            if (quote != null) {
                if (c == '\\' && i + 1 < text.length) {
                    i += 2
                    continue
                }
                if (c == quote) quote = null
                i++
                continue
            }
            when (c) {
                '\'', '"' -> quote = c
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(openBrace, i + 1)
                }
            }
            i++
        }
        return null
    }

    private fun readJsonFields(objectLiteral: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val reStr = Regex("""["'](\w+)["']\s*:\s*"((?:\\.|[^"\\])*)"""")
        val reNum = Regex("""["'](\w+)["']\s*:\s*(-?\d+(?:\.\d+)?)""")
        reStr.findAll(objectLiteral).forEach {
            out[it.groupValues[1]] = unescapeJsonString(it.groupValues[2])
        }
        reNum.findAll(objectLiteral).forEach {
            out.putIfAbsent(it.groupValues[1], it.groupValues[2])
        }
        return out
    }

    private fun unescapeJsonString(text: String): String {
        if (text.indexOf('\\') < 0) return text
        return buildString(text.length) {
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c == '\\' && i + 1 < text.length) {
                    when (val n = text[i + 1]) {
                        'n' -> append('\n')
                        'r' -> append('\r')
                        't' -> append('\t')
                        '"', '\'', '\\', '/' -> append(n)
                        'u' -> if (i + 5 < text.length) {
                            append(text.substring(i + 2, i + 6).toIntOrNull(16)?.toChar() ?: '?')
                            i += 6
                            continue
                        } else append(n)
                        else -> append(n)
                    }
                    i += 2
                } else {
                    append(c)
                    i++
                }
            }
        }
    }
}
