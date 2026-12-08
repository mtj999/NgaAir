package com.ngaair.client.ui.topic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.settings.ReadingFontScale
import com.ngaair.client.data.topic.PostContentParser
import com.ngaair.client.data.topic.TopicDetailApi
import com.ngaair.client.data.topic.TopicFloor
import com.ngaair.client.ui.common.InitialLoadingPane
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 查看回复：只展示被回复原楼 + 本条；版式与原帖楼层一致，不显示帖子标题。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplyChainScreen(
    tid: String,
    pid: String,
    sourcePid: String = "",
    title: String = "",
    onBack: () -> Unit,
    onOpenFloor: (tid: String, pid: String, page: Int) -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit = { _, _ -> },
) {
    val api = remember { TopicDetailApi() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val fontScale by NgaAirApp.instance.settingsRepository.readingFontScale
        .collectAsStateWithLifecycle(initialValue = ReadingFontScale.DEFAULT)

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var replies by remember { mutableStateOf<List<TopicFloor>>(emptyList()) }
    var resolvedTid by remember { mutableStateOf(tid) }
    var pageSize by remember { mutableStateOf(20) }
    var reloadToken by remember { mutableStateOf(0) }
    var listScrollEnabled by remember { mutableStateOf(true) }

    fun openFloor(floor: TopicFloor) {
        val openTid = resolvedTid.ifBlank { tid }
        onOpenFloor(openTid, floor.pid, estimatedPage(floor.lou, pageSize))
    }

    LaunchedEffect(tid, pid, sourcePid, reloadToken) {
        loading = true
        error = null
        try {
            val pair = loadReplyPair(api, tid, pid, sourcePid)
            resolvedTid = pair.tid.ifBlank { tid }
            pageSize = pair.pageSize.takeIf { it > 0 } ?: 20
            replies = pair.floors
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
            replies = emptyList()
        } finally {
            loading = false
        }
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            NgaTopAppBar(
                title = {
                    Text(
                        text = "查看回复",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            loading && replies.isEmpty() && error == null -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    InitialLoadingPane(onRefresh = { reloadToken++ })
                }
            }
            error != null && replies.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                        TextButton(onClick = { reloadToken++ }) {
                            Text("重试")
                        }
                    }
                }
            }
            replies.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无更多回复",
                        color = MaterialTheme.ngaExtra.meta,
                    )
                }
            }
            else -> {
                LazyColumn(
                    userScrollEnabled = listScrollEnabled,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(vertical = 0.dp),
                ) {
                    items(replies, key = { it.pid }) { floor ->
                        FloorRow(
                            tid = resolvedTid.ifBlank { tid },
                            floor = floor,
                            isOp = false,
                            canEdit = false,
                            fontScale = fontScale,
                            onQuoteSwipeActiveChange = { active ->
                                listScrollEnabled = !active
                            },
                            contentActions = PostContentActions(
                                onTid = { t -> onOpenFloor(t, "", 1) },
                                onPid = { t, p, page ->
                                    onOpenFloor(
                                        t?.takeIf { it.isNotBlank() } ?: resolvedTid.ifBlank { tid },
                                        p,
                                        page ?: 1,
                                    )
                                },
                                // 链内不再套「查看」
                                onViewReply = {},
                                onUid = { u, n -> onOpenUser(u, n) },
                            ),
                            onOpenUser = {
                                onOpenUser(floor.authorId, floor.authorName)
                            },
                            onEdit = { openFloor(floor) },
                            onReply = { openFloor(floor) },
                            onQuote = { openFloor(floor) },
                            onOnlyAuthor = { openFloor(floor) },
                            onVote = {
                                scope.launch { snackbar.showSnackbar("请在原帖中操作") }
                            },
                            onGift = {
                                scope.launch { snackbar.showSnackbar("请在原帖中操作") }
                            },
                            onCopyReplyLink = {
                                val p = floor.pid.trim()
                                if (p.isBlank() || p == "0") {
                                    scope.launch { snackbar.showSnackbar("无法复制：缺少楼层 pid") }
                                } else {
                                    clipboard.setText(
                                        AnnotatedString("${NgaUrls.BASE}read.php?pid=$p"),
                                    )
                                    scope.launch { snackbar.showSnackbar("回复地址已复制") }
                                }
                            },
                            onCopyText = {
                                val text = floor.contentRaw.trim()
                                if (text.isEmpty()) {
                                    scope.launch { snackbar.showSnackbar("本楼无文本可复制") }
                                } else {
                                    clipboard.setText(AnnotatedString(text))
                                    scope.launch { snackbar.showSnackbar("文本已复制") }
                                }
                            },
                            onReport = {
                                scope.launch { snackbar.showSnackbar("请在原帖中操作") }
                            },
                            onCommentPid = { commentPid ->
                                if (commentPid.isNotBlank() && commentPid != "0") {
                                    onOpenFloor(
                                        resolvedTid.ifBlank { tid },
                                        commentPid,
                                        1,
                                    )
                                }
                            },
                            replyEnabled = true,
                        )
                        HorizontalDivider(
                            thickness = NgaDimens.hairline,
                            color = MaterialTheme.ngaExtra.separator,
                        )
                    }
                }
            }
        }
    }
}

private data class ReplyPairResult(
    val tid: String,
    val pageSize: Int,
    val floors: List<TopicFloor>,
)

/** 拉被回复原楼 + 本楼；固定顺序：原楼在前、本条在后。 */
private suspend fun loadReplyPair(
    api: TopicDetailApi,
    tid: String,
    currentPid: String,
    sourcePidHint: String,
): ReplyPairResult = coroutineScope {
    val currentKey = currentPid.trim()
    require(currentKey.isNotBlank() && currentKey != "0") { "缺少楼层 pid" }

    val hint = sourcePidHint.trim().let { if (it.isBlank() || it == "0" || it == currentKey) "" else it }
    val currentDeferred = async { api.fetchFloorByPid(tid, currentKey) }
    val sourceDeferred = if (hint.isNotEmpty()) {
        async { api.fetchFloorByPid(tid, hint) }
    } else {
        null
    }

    val current = currentDeferred.await()
        ?: throw IllegalStateException("本楼加载失败")
    var source = sourceDeferred?.await()
    if (source == null) {
        val fromBody = PostContentParser.findReplySource(current.blocks)?.pid?.trim().orEmpty()
        if (fromBody.isNotBlank() && fromBody != "0" && fromBody != currentKey) {
            source = api.fetchFloorByPid(tid, fromBody)
        }
    }

    val floors = buildList {
        if (source != null) add(source)
        add(current)
    }.distinctBy { it.pid.trim() }

    ReplyPairResult(
        tid = tid,
        pageSize = 20,
        floors = floors,
    )
}

private fun estimatedPage(lou: Int, pageSize: Int): Int {
    if (lou <= 0 || pageSize <= 0) return 1
    return ((lou - 1) / pageSize) + 1
}
