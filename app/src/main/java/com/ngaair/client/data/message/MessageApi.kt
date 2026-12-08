package com.ngaair.client.data.message

import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.network.NgaHttp
import com.ngaair.client.data.network.NgaJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

class MessageApi {

    /** 未读计数（noti if）。不会清未读。 */
    suspend fun fetchUnreadStatus(): NotiUnreadStatus = withContext(Dispatchers.IO) {
        val text = nuke(
            query = listOf(
                "__lib" to "noti",
                "__act" to "if",
            ),
        )
        MessageInboxParser.parseNotiStatus(text)
    }

    /**
     * @param withNotiList true：拉 get_all（会清提醒未读）并填互动列表；
     * false：只探红点 + 短消息预览，不清未读。
     */
    suspend fun fetchInbox(withNotiList: Boolean = true): MessageInbox =
        withContext(Dispatchers.IO) {
            val session = NgaAirApp.instance.sessionRepository.session.first()
            val status = fetchUnreadStatus()

            var interactions = emptyList<InteractionItem>()
            var pmNotiPreview = ""
            if (withNotiList) {
                val notiText = nuke(
                    query = listOf(
                        "__lib" to "noti",
                        "__act" to "get_all",
                        "raw" to "3",
                    ),
                )
                val parsed = MessageInboxParser.parseNoti(notiText)
                interactions = parsed.first
                pmNotiPreview = parsed.second
            }

            val all = fetchMessageList(page = 1).items
            val system = all.filter { it.isSystem }
            val priv = all.filterNot { it.isSystem }
            val privatePreview = when {
                priv.isNotEmpty() -> {
                    val first = priv.first()
                    "${first.peerName(session.uid, session.userName)}：${first.subject}"
                }
                pmNotiPreview.isNotBlank() -> pmNotiPreview
                else -> if (withNotiList) "暂无私信" else ""
            }
            val systemPreview = when {
                system.isNotEmpty() -> system.first().subject
                withNotiList -> "暂无系统消息"
                else -> ""
            }

            val withUnread = if (withNotiList) {
                NgaAirApp.instance.interactionReadStore.applyUnread(
                    uid = session.uid,
                    items = interactions,
                    serverReplyUnread = status.replyUnread,
                )
            } else {
                interactions
            }
            val interactionUnread = if (withNotiList) {
                withUnread.any { it.unread }
            } else {
                status.replyUnread > 0
            }
            MessageInbox(
                interactions = withUnread,
                privatePreview = privatePreview,
                systemPreview = systemPreview,
                privateUnread = priv.any { it.unread } || status.msgUnread > 0,
                systemUnread = system.any { it.unread } || status.sysUnread > 0,
                interactionUnread = interactionUnread,
            )
        }

    suspend fun fetchPrivateList(page: Int = 1): MessageSessionPage {
        val raw = fetchMessageList(page)
        return raw.copy(items = raw.items.filterNot { it.isSystem })
    }

    suspend fun fetchSystemList(page: Int = 1): MessageSessionPage {
        val raw = fetchMessageList(page)
        return raw.copy(items = raw.items.filter { it.isSystem })
    }

    /**
     * @param newestFirst 系统会话楼层新上旧下；私聊默认旧上新下。
     */
    suspend fun fetchDetail(
        mid: String,
        page: Int = 1,
        newestFirst: Boolean = false,
    ): MessageDetailPage =
        withContext(Dispatchers.IO) {
            val safePage = page.coerceAtLeast(1)
            val text = nuke(
                query = listOf(
                    "__lib" to "message",
                    "__act" to "message",
                    "act" to "read",
                    "mid" to mid,
                    "page" to safePage.toString(),
                ),
            )
            MessageInboxParser.parsePrivateDetail(
                text,
                mid,
                page = safePage,
                newestFirst = newestFirst,
            )
        }

    suspend fun reply(mid: String, subject: String, content: String) = withContext(Dispatchers.IO) {
        val body = content.trim()
        if (body.isEmpty()) throw IllegalArgumentException("请输入回复内容")
        val title = subject.trim().ifBlank { "Re" }
        nuke(
            query = listOf(
                "__lib" to "message",
                "__act" to "message",
                "act" to "reply",
                "mid" to mid,
            ),
            form = listOf(
                "subject" to title,
                "content" to body,
            ),
        )
    }

    /** 新建私信：to 为用户名或 uid，多人空格/逗号分隔。 */
    suspend fun sendNew(to: String, subject: String, content: String) = withContext(Dispatchers.IO) {
        val target = to.trim().replace(',', ' ').replace(Regex("\\s+"), " ")
        if (target.isEmpty()) throw IllegalArgumentException("请填写收件人")
        val title = subject.trim()
        if (title.isEmpty()) throw IllegalArgumentException("请填写标题")
        val body = content.trim()
        if (body.isEmpty()) throw IllegalArgumentException("请填写内容")
        nuke(
            query = listOf(
                "__lib" to "message",
                "__act" to "message",
                "act" to "new",
            ),
            form = listOf(
                "to" to target,
                "subject" to title,
                "content" to body,
            ),
        )
    }

    /**
     * 退出对话（列表中消失）。系统会话不可退。
     * luid 传本人 uid。
     */
    suspend fun leave(mid: String) = withContext(Dispatchers.IO) {
        val uid = NgaAirApp.instance.sessionRepository.session.first().uid
        if (uid.isBlank()) throw IllegalStateException("未登录")
        nuke(
            query = listOf(
                "__lib" to "message",
                "__act" to "message",
                "act" to "leave_topic",
                "mid" to mid,
                "luid" to uid,
            ),
        )
    }

    /**
     * 一键已读：get_all 清提醒未读计数 + 阅读未读短消息清 bit。
     */
    suspend fun markAllRead() = withContext(Dispatchers.IO) {
        nuke(
            query = listOf(
                "__lib" to "noti",
                "__act" to "get_all",
                "raw" to "3",
            ),
        )
        val unread = fetchMessageList(page = 1).items.filter { it.unread }
        for (pm in unread) {
            runCatching { fetchDetail(pm.mid, page = 1) }
        }
    }

    /** 清空提醒列表（互动等），对应 noti del。 */
    suspend fun clearNotiList() = withContext(Dispatchers.IO) {
        nuke(
            query = listOf(
                "__lib" to "noti",
                "__act" to "del",
                "raw" to "3",
            ),
        )
    }

    private suspend fun fetchMessageList(page: Int): MessageSessionPage =
        withContext(Dispatchers.IO) {
            val safePage = page.coerceAtLeast(1)
            val text = nuke(
                query = listOf(
                    "__lib" to "message",
                    "__act" to "message",
                    "act" to "list",
                    "page" to safePage.toString(),
                ),
            )
            MessageInboxParser.parsePrivateList(text, page = safePage)
        }

    /** nuke：POST；查询参数放 URL，正文类字段放 form。 */
    private fun nuke(
        query: List<Pair<String, String>>,
        form: List<Pair<String, String>> = emptyList(),
    ): String {
        val url = NgaUrls.NUKE.toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> addQueryParameter(k, v) }
            addQueryParameter("__output", "8")
            addQueryParameter("__inchst", "UTF8")
        }.build()

        val bodyBuilder = FormBody.Builder()
        form.forEach { (k, v) -> bodyBuilder.add(k, v) }

        val request = Request.Builder()
            .url(url)
            .post(bodyBuilder.build())
            .header("Referer", NgaUrls.BASE)
            .header("Accept", "*/*")
            .build()

        NgaHttp.client.newCall(request).execute().use { response ->
            val text = NgaJson.decodeBytes(response.body?.bytes() ?: ByteArray(0))
            if (text.isBlank()) {
                throw IllegalStateException(
                    if (response.isSuccessful) "消息为空"
                    else "消息请求失败 HTTP ${response.code}",
                )
            }
            if (!response.isSuccessful) {
                val root = runCatching { NgaJson.parseObject(text) }.getOrNull()
                val msg = root?.let { NgaJson.firstErrorMessage(it) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.ifBlank { null }
                throw IllegalStateException(msg ?: "消息请求失败 HTTP ${response.code}")
            }
            val root = runCatching { NgaJson.parseObject(text) }.getOrNull()
            NgaJson.firstErrorMessage(root ?: return text)?.let {
                throw IllegalStateException(it.substringAfter(':').trim().ifBlank { it })
            }
            return text
        }
    }
}
