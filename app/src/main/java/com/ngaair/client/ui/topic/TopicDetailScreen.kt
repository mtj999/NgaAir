package com.ngaair.client.ui.topic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.imageLoader
import com.ngaair.client.BuildConfig
import com.ngaair.client.NgaAirApp
import com.ngaair.client.R
import com.ngaair.client.ui.common.rememberSizedImageRequest
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.editor.PostEditorAction
import com.ngaair.client.data.editor.PostEditorTarget
import com.ngaair.client.data.settings.ReadingFontScale
import com.ngaair.client.data.topic.FloorComment
import com.ngaair.client.data.topic.FloorRawDebugStore
import com.ngaair.client.data.topic.FloorVoteState
import com.ngaair.client.data.topic.PostClientDevice
import com.ngaair.client.data.topic.PostContentParser
import com.ngaair.client.data.topic.ReportApi
import com.ngaair.client.data.topic.TopicFloor
import com.ngaair.client.data.topic.parsePostClientDevice
import com.ngaair.client.ui.common.InitialLoadingPane
import com.ngaair.client.ui.common.NgaActionSheet
import com.ngaair.client.ui.common.NgaActionSheetDivider
import com.ngaair.client.ui.common.NgaActionSheetGrid
import com.ngaair.client.ui.common.NgaActionSheetGridItem
import com.ngaair.client.ui.common.NgaActionSheetItem
import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuDivider
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.ReadingFontScaleSheet
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.PageJumpBar
import com.ngaair.client.ui.common.PageJumpBarStyle
import com.ngaair.client.ui.common.ngaFilledFieldColors
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.util.displayAuthorName
import com.ngaair.client.ui.util.formatPostDetailTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicDetailScreen(
    tid: String,
    title: String,
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenTopic: (tid: String, title: String, pid: String, page: Int) -> Unit = { _, _, _, _ -> },
    /** 正文 read.php?pid=：开单楼页。 */
    onOpenPidFloor: (tid: String, pid: String) -> Unit = { _, _ -> },
    onOpenUser: (uid: String, name: String) -> Unit = { _, _ -> },
    /** 正文私信链：打开新建私信并预填收件人。 */
    onOpenPm: (to: String) -> Unit = {},
    /** pid=本楼；sourcePid=被回复原楼（可空，仅本楼）。 */
    onOpenReplyChain: (tid: String, pid: String, sourcePid: String, title: String) -> Unit =
        { _, _, _, _ -> },
    onOpenEditor: (PostEditorTarget) -> Unit = {},
    postEditorSubmitted: Boolean = false,
    onPostEditorResultConsumed: () -> Unit = {},
    anchorPid: String = "",
    anchorPage: Int = 1,
    /** 版头入口：只显示 0 楼。 */
    headerOnly: Boolean = false,
    /** read.php?pid= 单楼页。 */
    pidOnly: Boolean = false,
    viewModel: TopicDetailViewModel = viewModel(
        key = "$tid:${anchorPid.ifBlank { "_" }}:$anchorPage:$headerOnly:$pidOnly",
        factory = TopicDetailViewModel.factory(
            tid = tid,
            title = title,
            anchorPid = anchorPid,
            anchorPage = anchorPage,
            headerOnly = headerOnly,
            pidOnly = pidOnly,
        ),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fontScale by NgaAirApp.instance.settingsRepository.readingFontScale
        .collectAsStateWithLifecycle(initialValue = ReadingFontScale.DEFAULT)
    val blockedUids by NgaAirApp.instance.blocklistStore.blockedUids
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val session by NgaAirApp.instance.sessionRepository.session
        .collectAsStateWithLifecycle(
            initialValue = NgaAirApp.instance.sessionRepository.session.value,
        )
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // 离开详情丢解码图缓存，避免连开几帖后 Coil 常驻抬运存
    DisposableEffect(Unit) {
        onDispose { context.imageLoader.memoryCache?.clear() }
    }
    var giftTarget by remember { mutableStateOf<TopicFloor?>(null) }
    var showFavorPick by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<TopicFloor?>(null) }
    var topMenuOpen by remember { mutableStateOf(false) }
    var revealedBlocked by remember { mutableStateOf(setOf<String>()) }

    fun openUser(uid: String, name: String) {
        if (uid.isBlank() || uid == "0") return
        onOpenUser(uid, name)
    }

    fun topicLink(withPid: String = ""): String {
        val base = "${NgaUrls.BASE}read.php?tid=${state.tid.ifBlank { tid }}"
        return if (withPid.isNotBlank() && withPid != "0") "$base&pid=$withPid" else base
    }

    /** 单楼回复地址：read.php?pid=…（与官方一致，不带 tid） */
    fun floorReplyLink(pid: String): String =
        "${NgaUrls.BASE}read.php?pid=${pid.trim()}"

    fun copyLink(url: String, toast: String = "链接已复制") {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("nga", url))
        scope.launch { snackbar.showSnackbar(toast) }
    }

    fun shareLink(url: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, state.title.ifBlank { "NGA 帖子" })
        }
        context.startActivity(Intent.createChooser(send, "分享帖子"))
    }

    fun openWebVersion(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            scope.launch { snackbar.showSnackbar("无法打开网页版") }
        }
    }

    LaunchedEffect(state.scrollToTopToken) {
        if (state.scrollToTopToken <= 0L) return@LaunchedEffect
        listState.scrollToItem(0)
        viewModel.consumeScrollToTopToken()
    }

    LaunchedEffect(state.scrollToPid, state.visibleFloors, state.title, title) {
        val pid = state.scrollToPid?.trim()?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        val floorIndex = state.visibleFloors.indexOfFirst { it.pid.trim() == pid }
        if (floorIndex < 0) return@LaunchedEffect
        // LazyColumn 在楼层前可能有标题 item，滚楼下标要对齐
        val titleOffset =
            if (state.title.ifBlank { title }.trim().isNotBlank()) 1 else 0
        val listIndex = floorIndex + titleOffset
        // 等 LazyColumn 真正挂上目标项后再滚，避免首帧 layout 未就绪滚空
        snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { it > listIndex }
        listState.animateScrollToItem(listIndex)
        viewModel.consumeScrollToPid()
    }

    suspend fun ensureLoggedIn(): Boolean {
        val loggedIn = NgaAirApp.instance.sessionRepository.session.first().isLoggedIn
        if (!loggedIn) {
            snackbar.showSnackbar("请先登录")
            onNeedLogin()
        }
        return loggedIn
    }

    fun openEditor(target: PostEditorTarget) {
        scope.launch {
            if (!ensureLoggedIn()) return@launch
            onOpenEditor(target)
        }
    }

    LaunchedEffect(postEditorSubmitted) {
        if (!postEditorSubmitted) return@LaunchedEffect
        onPostEditorResultConsumed()
        viewModel.refresh()
        snackbar.showSnackbar("发送成功")
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = {
                    Text(
                        text = state.forumName.ifBlank { "帖子" },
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
                    Box {
                        IconButton(onClick = { topMenuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "菜单")
                        }
                        NgaDropdownMenu(
                            expanded = topMenuOpen,
                            onDismissRequest = { topMenuOpen = false },
                        ) {
                            NgaDropdownMenuItem(
                                text = {
                                    Text(if (state.topicFavored) "取消收藏本帖" else "收藏到…")
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Star, contentDescription = null)
                                },
                                onClick = {
                                    topMenuOpen = false
                                    scope.launch {
                                        if (!ensureLoggedIn()) return@launch
                                        if (state.topicFavored) {
                                            viewModel.unfavorTopic { _, msg ->
                                                scope.launch { snackbar.showSnackbar(msg) }
                                            }
                                        } else {
                                            showFavorPick = true
                                        }
                                    }
                                },
                            )
                            NgaDropdownMenuDivider()
                            NgaDropdownMenuItem(
                                text = { Text("字号 · ${ReadingFontScale.label(fontScale)}") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.FormatSize, contentDescription = null)
                                },
                                onClick = {
                                    topMenuOpen = false
                                    showFontSheet = true
                                },
                            )
                            NgaDropdownMenuDivider()
                            NgaDropdownMenuItem(
                                text = {
                                    Text(
                                        if (state.filterAuthorId != null &&
                                            state.filterAuthorId == state.topicAuthorId
                                        ) {
                                            "取消只看楼主回帖"
                                        } else {
                                            "只看楼主回帖"
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.PersonSearch, contentDescription = null)
                                },
                                onClick = {
                                    topMenuOpen = false
                                    viewModel.filterOnlyOp()
                                },
                            )
                            NgaDropdownMenuItem(
                                text = { Text("复制本贴链接") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Link, contentDescription = null)
                                },
                                onClick = {
                                    topMenuOpen = false
                                    copyLink(topicLink())
                                },
                            )
                            NgaDropdownMenuItem(
                                text = { Text("分享") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Share, contentDescription = null)
                                },
                                onClick = {
                                    topMenuOpen = false
                                    shareLink(topicLink())
                                },
                            )
                            NgaDropdownMenuItem(
                                text = { Text("打开网页版") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = null)
                                },
                                onClick = {
                                    topMenuOpen = false
                                    openWebVersion(topicLink())
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            PageJumpBar(
                page = state.page,
                totalPages = state.totalPages,
                style = PageJumpBarStyle.TOPIC_DETAIL,
                onPrev = { if (!state.lockPaging) viewModel.loadPage(state.page - 1) },
                onNext = { if (!state.lockPaging) viewModel.loadPage(state.page + 1) },
                onJump = { if (!state.lockPaging) viewModel.loadPage(it) },
                onJumpFloor = { lou ->
                    if (!state.lockPaging) viewModel.jumpToLou(lou)
                },
                pageSize = state.pageSize,
                maxLou = if (state.lockPaging) {
                    state.visibleFloors.firstOrNull()?.lou?.coerceAtLeast(0) ?: 0
                } else {
                    state.totalRows.takeIf { it > 0 }?.minus(1)?.coerceAtLeast(0)
                },
                onRefresh = viewModel::refresh,
                onReply = {
                    openEditor(
                        PostEditorTarget(
                            action = PostEditorAction.REPLY,
                            fid = state.fid,
                            stid = state.stid,
                            tid = state.tid,
                        ),
                    )
                },
                replyEnabled = !state.locked,
                onReplyDisabled = {
                    scope.launch { snackbar.showSnackbar("帖子已锁定，无法回帖") }
                },
                enabled = !state.loading && !state.refreshing,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing && !state.initialLoading,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.initialLoading -> {
                    InitialLoadingPane(onRefresh = viewModel::refresh)
                }
                state.error != null && state.floors.isEmpty() -> {
                    val errText = state.error.orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(errText, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = viewModel::refresh) { Text("重试") }
                            TextButton(
                                onClick = {
                                    val tidPart = state.tid.ifBlank { tid }
                                    val clip = buildString {
                                        append(errText)
                                        if (tidPart.isNotBlank()) {
                                            append('\n')
                                            append("${NgaUrls.BASE}read.php?tid=$tidPart")
                                        }
                                    }
                                    copyLink(clip, "错误信息已复制")
                                },
                            ) { Text("复制") }
                        }
                    }
                }
                state.floors.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "暂无楼层",
                            color = MaterialTheme.ngaExtra.secondaryLabel,
                        )
                    }
                }
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        if (state.filterAuthorId != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilterChip(
                                    selected = true,
                                    onClick = viewModel::clearAuthorFilter,
                                    label = { Text("只看该作者 · 点此取消") },
                                )
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = 0.dp,
                                vertical = 0.dp,
                            ),
                        ) {
                            val topicTitle = state.title.ifBlank { title }.trim()
                            if (topicTitle.isNotBlank()) {
                                item(key = "topic_title") {
                                    Text(
                                        text = topicTitle,
                                        style = MaterialTheme.typography.titleMedium.scaled(fontScale),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(
                                            start = 14.dp,
                                            end = 14.dp,
                                            top = 12.dp,
                                            bottom = 8.dp,
                                        ),
                                    )
                                }
                            }
                            itemsIndexed(
                                state.visibleFloors,
                                key = { _, floor -> "${floor.pid}:${floor.lou}" },
                            ) { _, floor ->
                                val blocked = floor.authorId.isNotBlank() &&
                                    floor.authorId in blockedUids
                                val revealed = floor.pid in revealedBlocked
                                if (blocked && !revealed) {
                                    BlockedFloorStub(
                                        floor = floor,
                                        fontScale = fontScale,
                                        onReveal = {
                                            revealedBlocked = revealedBlocked + floor.pid
                                        },
                                        onOpenUser = {
                                            openUser(floor.authorId, floor.authorName)
                                        },
                                    )
                                } else {
                                    FloorRow(
                                        tid = state.tid.ifBlank { tid },
                                        floor = floor,
                                        isOp = floor.authorId.isNotBlank() &&
                                            floor.authorId == state.topicAuthorId,
                                        canEdit = session.uid.isNotBlank() &&
                                            floor.authorId == session.uid,
                                        fontScale = fontScale,
                                        replyEnabled = !state.locked,
                                        contentActions = PostContentActions(
                                            onTid = { t -> onOpenTopic(t, "", "", 1) },
                                            onPid = { t, p, _ ->
                                                // read.php?pid= → 单楼页（非本帖滚楼）
                                                val targetTid = t?.takeIf { it.isNotBlank() }
                                                    ?: state.tid.ifBlank { tid }
                                                onOpenPidFloor(targetTid, p)
                                            },
                                            onViewReply = { sourcePid ->
                                                val openTid = state.tid.ifBlank { tid }
                                                val openPid = floor.pid.trim()
                                                val src = sourcePid.trim()
                                                    .ifBlank {
                                                        PostContentParser.findReplySource(floor.blocks)
                                                            ?.pid.orEmpty()
                                                    }
                                                if (openPid.isNotBlank() && openPid != "0") {
                                                    onOpenReplyChain(
                                                        openTid,
                                                        openPid,
                                                        src,
                                                        state.title.ifBlank { title },
                                                    )
                                                }
                                            },
                                            onUid = { u, n -> openUser(u, n) },
                                            onPm = { to -> onOpenPm(to) },
                                        ),
                                        onOpenUser = {
                                            openUser(floor.authorId, floor.authorName)
                                        },
                                        onEdit = {
                                            openEditor(
                                                PostEditorTarget(
                                                    action = PostEditorAction.MODIFY,
                                                    fid = state.fid,
                                                    stid = state.stid,
                                                    tid = state.tid,
                                                    pid = floor.pid,
                                                ),
                                            )
                                        },
                                        onReply = {
                                            if (state.locked) {
                                                scope.launch {
                                                    snackbar.showSnackbar("帖子已锁定，无法回帖")
                                                }
                                                return@FloorRow
                                            }
                                            openEditor(
                                                PostEditorTarget(
                                                    action = PostEditorAction.REPLY,
                                                    fid = state.fid,
                                                    stid = state.stid,
                                                    tid = state.tid,
                                                    pid = floor.pid,
                                                    quoteAuthor = floor.authorName,
                                                    quoteAuthorId = floor.authorId,
                                                    quoteLou = floor.lou,
                                                ),
                                            )
                                        },
                                        onQuote = {
                                            if (state.locked) {
                                                scope.launch {
                                                    snackbar.showSnackbar("帖子已锁定，无法回帖")
                                                }
                                                return@FloorRow
                                            }
                                            openEditor(
                                                PostEditorTarget(
                                                    action = PostEditorAction.QUOTE,
                                                    fid = state.fid,
                                                    stid = state.stid,
                                                    tid = state.tid,
                                                    pid = floor.pid,
                                                    quoteAuthor = floor.authorName,
                                                    quoteAuthorId = floor.authorId,
                                                    quoteContent = floor.contentRaw,
                                                    quoteDate = floor.postDate,
                                                    quoteLou = floor.lou,
                                                ),
                                            )
                                        },
                                        onOnlyAuthor = {
                                            viewModel.toggleAuthorFilter(floor.authorId)
                                        },
                                        onVote = { up ->
                                            scope.launch {
                                                if (!ensureLoggedIn()) return@launch
                                                viewModel.voteFloor(floor.pid, up) { ok, msg ->
                                                    if (!ok && msg.isNotBlank()) {
                                                        scope.launch {
                                                            snackbar.showSnackbar(msg)
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                        onGift = {
                                            scope.launch {
                                                if (!ensureLoggedIn()) return@launch
                                                giftTarget = floor
                                            }
                                        },
                                        onCopyReplyLink = {
                                            val pid = floor.pid.trim()
                                            if (pid.isBlank() || pid == "0") {
                                                scope.launch {
                                                    snackbar.showSnackbar("无法复制：缺少楼层 pid")
                                                }
                                            } else {
                                                copyLink(floorReplyLink(pid), "回复地址已复制")
                                            }
                                        },
                                        onCopyText = {
                                            val text = floor.contentRaw.trim()
                                            if (text.isEmpty()) {
                                                scope.launch {
                                                    snackbar.showSnackbar("本楼无文本可复制")
                                                }
                                            } else {
                                                copyLink(text, "文本已复制")
                                            }
                                        },
                                        onReport = {
                                            scope.launch {
                                                if (!ensureLoggedIn()) return@launch
                                                reportTarget = floor
                                            }
                                        },
                                        onCommentPid = { commentPid ->
                                            if (commentPid.isNotBlank() && commentPid != "0") {
                                                onOpenPidFloor(
                                                    state.tid.ifBlank { tid },
                                                    commentPid,
                                                )
                                            }
                                        },
                                    )
                                }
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
    }

    if (showFavorPick) {
        FavorFolderPickSheet(
            onDismiss = { showFavorPick = false },
            onPicked = { folderId, folderName ->
                viewModel.favorTopicTo(folderId, folderName) { _, msg ->
                    scope.launch { snackbar.showSnackbar(msg) }
                }
            },
        )
    }

    if (showFontSheet) {
        ReadingFontScaleSheet(
            selected = fontScale,
            onDismiss = { showFontSheet = false },
            onSelect = { scale ->
                scope.launch {
                    NgaAirApp.instance.settingsRepository.setReadingFontScale(scale)
                }
            },
        )
    }

    giftTarget?.let { floor ->
        GiftSheet(
            tid = state.tid.ifBlank { tid },
            pid = floor.pid,
            toUid = floor.authorId,
            toUserName = floor.authorName,
            onDismiss = { giftTarget = null },
            onSent = { msg ->
                giftTarget = null
                scope.launch { snackbar.showSnackbar(msg) }
            },
        )
    }

    reportTarget?.let { floor ->
        ReportFloorDialog(
            tid = state.tid.ifBlank { tid },
            floor = floor,
            onDismiss = { reportTarget = null },
            onReported = { msg ->
                reportTarget = null
                scope.launch { snackbar.showSnackbar(msg) }
            },
        )
    }
}
