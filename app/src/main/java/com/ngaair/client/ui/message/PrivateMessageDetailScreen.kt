package com.ngaair.client.ui.message

import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.message.MessageApi
import com.ngaair.client.data.message.PrivateMessageDetail
import com.ngaair.client.data.message.PrivateMessagePost
import com.ngaair.client.data.topic.ContentBlock
import com.ngaair.client.data.topic.PostContentParser
import com.ngaair.client.ui.util.formatRelativeTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateMessageDetailScreen(
    mid: String,
    title: String,
    canReply: Boolean,
    onBack: () -> Unit,
    onLeft: () -> Unit = onBack,
) {
    val api = remember { MessageApi() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var detail by remember { mutableStateOf<PrivateMessageDetail?>(null) }
    var page by remember { mutableStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var draftTitle by remember { mutableStateOf("") }
    var draftBody by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    // 系统入口 canReply=false → 楼层新上旧下；私聊保持旧上新下
    val newestFirst = !canReply

    fun load(force: Boolean = false) {
        scope.launch {
            if (force) refreshing = true else loading = detail == null
            error = null
            try {
                val result = api.fetchDetail(mid, page = 1, newestFirst = newestFirst)
                detail = result.detail
                page = result.page
                hasMore = result.hasMore
            } catch (e: Exception) {
                error = e.message ?: "加载失败"
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    fun loadMore() {
        if (!hasMore || loadingMore || loading || refreshing) return
        scope.launch {
            loadingMore = true
            try {
                val next = page + 1
                val result = api.fetchDetail(mid, page = next, newestFirst = newestFirst)
                val prev = detail
                if (prev == null) {
                    detail = result.detail
                } else {
                    val seen = prev.posts.map { it.id }.toHashSet()
                    val mergedPosts = (prev.posts + result.detail.posts.filter { it.id !in seen })
                        .let { list ->
                            if (newestFirst) list.sortedByDescending { it.timeSec }
                            else list.sortedBy { it.timeSec }
                        }
                    detail = prev.copy(
                        posts = mergedPosts,
                        userNames = prev.userNames + result.detail.userNames,
                    )
                }
                page = result.page
                hasMore = result.hasMore
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "加载失败", Toast.LENGTH_SHORT).show()
            } finally {
                loadingMore = false
            }
        }
    }

    fun sendReply() {
        if (!canReply || sending) return
        val subject = draftTitle.trim()
        val text = draftBody.trim()
        if (subject.isEmpty()) {
            sendError = "请填写标题"
            return
        }
        if (text.isEmpty()) {
            sendError = "请填写内容"
            return
        }
        scope.launch {
            sending = true
            sendError = null
            try {
                api.reply(mid = mid, subject = subject, content = text)
                draftBody = ""
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                val result = api.fetchDetail(mid, page = 1, newestFirst = newestFirst)
                detail = result.detail
                page = result.page
                hasMore = result.hasMore
                val last = (detail?.posts?.size ?: 1) - 1
                if (last >= 0) listState.animateScrollToItem(last)
            } catch (e: Exception) {
                sendError = e.message ?: "发送失败"
            } finally {
                sending = false
            }
        }
    }

    fun doLeave() {
        if (!canReply) {
            Toast.makeText(context, "系统管理员消息不允许删除", Toast.LENGTH_SHORT).show()
            confirmLeave = false
            return
        }
        if (leaving) return
        scope.launch {
            leaving = true
            try {
                api.leave(mid)
                Toast.makeText(context, "已退出对话", Toast.LENGTH_SHORT).show()
                onLeft()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "退出失败", Toast.LENGTH_SHORT).show()
            } finally {
                leaving = false
                confirmLeave = false
            }
        }
    }

    LaunchedEffect(mid) { load() }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { if (!leaving) confirmLeave = false },
            title = { Text("退出对话") },
            text = { Text("确定退出此对话吗？退出后列表中将不再显示。") },
            confirmButton = {
                TextButton(onClick = ::doLeave, enabled = !leaving) { Text("退出") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmLeave = false },
                    enabled = !leaving,
                ) { Text("取消") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = {
                    Text(
                        text = title.ifBlank { "消息" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (canReply) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                            }
                            NgaDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                NgaDropdownMenuItem(
                                    text = { Text("退出对话") },
                                    onClick = {
                                        menuOpen = false
                                        confirmLeave = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (canReply) {
                ReplyComposer(
                    title = draftTitle,
                    onTitleChange = { draftTitle = it },
                    body = draftBody,
                    onBodyChange = { draftBody = it },
                    sending = sending,
                    error = sendError,
                    onSend = { sendReply() },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { load(force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                error != null && detail == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { load() }) { Text("重试") }
                    }
                }

                else -> {
                    val posts = detail?.posts.orEmpty()
                    if (posts.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "暂无内容",
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            )
                        }
                    } else {
                        var selfUid by remember { mutableStateOf("") }
                        LaunchedEffect(Unit) {
                            selfUid =
                                NgaAirApp.instance.sessionRepository.session.first().uid.trim()
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(posts, key = { it.id }) { post ->
                                MessagePostRow(
                                    post = post,
                                    authorName = detail?.userNames?.get(post.fromUid)
                                        .orEmpty()
                                        .ifBlank { if (post.fromUid == "0") "系统" else "用户" },
                                    isMine = selfUid.isNotEmpty() &&
                                        post.fromUid.trim() == selfUid,
                                )
                            }
                            if (hasMore) {
                                item(key = "load_more") {
                                    MessageLoadMoreRow(
                                        loading = loadingMore,
                                        onClick = { loadMore() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessagePostRow(
    post: PrivateMessagePost,
    authorName: String,
    isMine: Boolean,
) {
    val blocks = remember(post.content) { PostContentParser.parse(post.content) }
    val bubbleColor = if (isMine) {
        MaterialTheme.ngaExtra.bubbleMine
    } else {
        MaterialTheme.ngaExtra.bubblePeer
    }
    val align = if (isMine) Alignment.End else Alignment.Start
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(0.92f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        ) {
            if (!isMine) {
                Text(
                    text = authorName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.ngaExtra.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = formatRelativeTime(post.timeSec),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.ngaExtra.tertiaryLabel,
            )
            if (isMine) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "我",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.ngaExtra.secondaryLabel,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(14.dp))
                .background(bubbleColor)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (post.subject.isNotBlank()) {
                Text(
                    text = post.subject,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
            }
            if (blocks.isEmpty()) {
                Text(
                    text = " ",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                com.ngaair.client.ui.topic.PostContentColumn(blocks = blocks)
            }
        }
    }
}

@Composable
private fun ReplyComposer(
    title: String,
    onTitleChange: (String) -> Unit,
    body: String,
    onBodyChange: (String) -> Unit,
    sending: Boolean,
    error: String?,
    onSend: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        ComposerField(
            value = title,
            onValueChange = onTitleChange,
            placeholder = "标题",
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(
            thickness = NgaDimens.hairline,
            color = MaterialTheme.ngaExtra.separator,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            ComposerField(
                value = body,
                onValueChange = onBodyChange,
                placeholder = "内容",
                singleLine = false,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp, max = 120.dp),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onSend,
                enabled = !sending && title.isNotBlank() && body.isNotBlank(),
            ) {
                if (sending) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp).width(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                        tint = if (title.isNotBlank() && body.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ComposerField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .background(
                MaterialTheme.colorScheme.background,
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onBackground,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                )
            }
            inner()
        },
    )
}
