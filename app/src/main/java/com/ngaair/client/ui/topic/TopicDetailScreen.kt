package com.ngaair.client.ui.topic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ngaair.client.NgaAirApp
import com.ngaair.client.R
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
import com.ngaair.client.ui.editor.PostEditorSheet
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
    // 左滑引用进行中关掉列表滚动（Compose 列表互斥，不是位移兜底）
    var listScrollEnabled by remember { mutableStateOf(true) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var editorTarget by remember { mutableStateOf<PostEditorTarget?>(null) }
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
            editorTarget = target
        }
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
                            userScrollEnabled = listScrollEnabled,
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
                                        onQuoteSwipeActiveChange = { active ->
                                            listScrollEnabled = !active
                                        },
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

    editorTarget?.let { target ->
        PostEditorSheet(
            target = target,
            onDismiss = { editorTarget = null },
            onSubmitted = {
                editorTarget = null
                viewModel.refresh()
                scope.launch { snackbar.showSnackbar("发送成功") }
            },
        )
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

@Composable
private fun FloorCommentSection(
    title: String,
    items: List<FloorComment>,
    fontScale: Float,
    onOpenPid: (String) -> Unit,
    onOpenCommentUser: (uid: String, name: String) -> Unit,
) {
    if (items.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val muted = MaterialTheme.ngaExtra.secondaryLabel
    Spacer(Modifier.height(6.dp))
    Text(
        text = if (expanded) "收起$title (${items.size})" else "查看$title (${items.size})",
        style = MaterialTheme.typography.labelMedium.scaled(fontScale),
        color = muted,
        modifier = Modifier.clickable { expanded = !expanded },
    )
    if (expanded) {
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            items.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (item.pid.isNotBlank() && item.pid != "0") onOpenPid(item.pid)
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = displayAuthorName(item.authorName),
                        style = MaterialTheme.typography.labelMedium.scaled(fontScale),
                        color = muted,
                        modifier = Modifier.clickable {
                            if (item.authorId.isNotBlank() && item.authorId != "0") {
                                onOpenCommentUser(item.authorId, item.authorName)
                            }
                        },
                    )
                    Text(
                        text = item.content,
                        style = MaterialTheme.typography.bodySmall.scaled(fontScale),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.postDate.isNotBlank()) {
                        Text(
                            text = item.postDate,
                            style = MaterialTheme.typography.labelSmall.scaled(fontScale),
                            color = muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedFloorStub(
    floor: TopicFloor,
    fontScale: Float,
    onReveal: () -> Unit,
    onOpenUser: () -> Unit,
) {
    val muted = MaterialTheme.ngaExtra.secondaryLabel
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = "已屏蔽：${displayAuthorName(floor.authorName).ifBlank { "UID${floor.authorId}" }}",
            style = MaterialTheme.typography.bodyMedium.scaled(fontScale),
            color = muted,
            modifier = Modifier.clickable(onClick = onOpenUser),
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onReveal) {
            Text("显示此楼", style = MaterialTheme.typography.labelLarge.scaled(fontScale))
        }
    }
}

/** 读帖字号：只乘字号/行高，不改主题。 */
private fun TextStyle.scaled(scale: Float): TextStyle {
    if (scale == 1f) return this
    return copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
}

@Composable
internal fun FloorRow(
    tid: String,
    floor: TopicFloor,
    isOp: Boolean,
    canEdit: Boolean,
    fontScale: Float,
    contentActions: PostContentActions,
    onOpenUser: () -> Unit,
    onEdit: () -> Unit,
    onReply: () -> Unit,
    onQuote: () -> Unit,
    onOnlyAuthor: () -> Unit,
    onVote: (up: Boolean) -> Unit,
    onGift: () -> Unit,
    onCopyReplyLink: () -> Unit,
    onCopyText: () -> Unit,
    onReport: () -> Unit,
    onCommentPid: (String) -> Unit,
    replyEnabled: Boolean = true,
    /** 左滑引用锁定/结束时回调，供外层关开 LazyColumn.userScrollEnabled。 */
    onQuoteSwipeActiveChange: (Boolean) -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showRawDebug by remember { mutableStateOf(false) }
    var punishRevealed by remember(floor.pid, floor.lou) { mutableStateOf(false) }
    // A 正文 onSurface；B 用户名；C 时间/楼主/设备/楼层/底栏
    val muteB = MaterialTheme.ngaExtra.secondaryLabel
    val muteC = MaterialTheme.ngaExtra.tertiaryLabel
    val scoreTint = when (floor.voteState) {
        FloorVoteState.UP -> MaterialTheme.colorScheme.primary
        FloorVoteState.DOWN -> MaterialTheme.colorScheme.error
        else -> muteC
    }
    val device = parsePostClientDevice(floor.fromClient)
    val showPunishStub = floor.punished && !punishRevealed
    val density = LocalDensity.current
    val swipeScope = rememberCoroutineScope()
    // 跟手用 FloatState（pointer 受限协程里不能 Animatable.snapTo）；松手再动画回弹
    var offsetX by remember(floor.pid, floor.lou) { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(density) { 72.dp.toPx() }
    val swipeMaxPx = with(density) { 100.dp.toPx() }
    val edgeExcludePx = with(density) { 25.dp.toPx() }
    // 手指从右往左滑：楼层左移，右侧露出「引用」
    val revealQuote = offsetX < -8f

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.ngaExtra.cardFill),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = if (replyEnabled) "引用" else "已锁",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (revealQuote) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.ngaExtra.tertiaryLabel
                },
                modifier = Modifier.padding(end = 20.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(
                    floor.pid,
                    replyEnabled,
                    swipeThresholdPx,
                    swipeMaxPx,
                    edgeExcludePx,
                ) {
                    // 左滑引用 ↔ 上下滚：谁先过 touchSlop 谁独占；边缘留给系统返回
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val x = down.position.x
                        if (x < edgeExcludePx || x > size.width - edgeExcludePx) {
                            return@awaitEachGesture
                        }
                        val touchSlop = viewConfiguration.touchSlop
                        var acceptedLeft = false
                        // 方向未定不 consume，列表仍可竖滑
                        while (!acceptedLeft) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: return@awaitEachGesture
                            if (change.changedToUpIgnoreConsumed()) return@awaitEachGesture
                            if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                            val total = change.position - down.position
                            val ax = abs(total.x)
                            val ay = abs(total.y)
                            when {
                                ay >= touchSlop && ay > ax -> {
                                    // 上下滚先成立，本手势放弃
                                    return@awaitEachGesture
                                }
                                ax >= touchSlop && total.x < 0f && ax >= ay -> {
                                    change.consume()
                                    acceptedLeft = true
                                    offsetX = total.x.coerceIn(-swipeMaxPx, 0f)
                                }
                                ax >= touchSlop && total.x >= 0f && ax >= ay -> {
                                    // 右滑不接
                                    return@awaitEachGesture
                                }
                            }
                        }
                        // 左滑锁定：关列表滚动；后续在 Initial 通道消费，列表收不到这次滑动
                        onQuoteSwipeActiveChange(true)
                        var cancelled = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: break
                                if (change.changedToUpIgnoreConsumed()) break
                                if (event.changes.count { it.pressed } > 1) {
                                    cancelled = true
                                }
                                val dx = change.positionChange().x
                                change.consume()
                                if (!cancelled) {
                                    offsetX = (offsetX + dx).coerceIn(-swipeMaxPx, 0f)
                                }
                            }
                        } finally {
                            onQuoteSwipeActiveChange(false)
                        }
                        val end = offsetX
                        val trigger = !cancelled &&
                            end <= -swipeThresholdPx &&
                            replyEnabled
                        if (trigger) {
                            swipeScope.launch { onQuote() }
                        }
                        if (end != 0f) {
                            swipeScope.launch {
                                val anim = Animatable(end)
                                anim.animateTo(0f, tween(160)) {
                                    offsetX = value
                                }
                            }
                        }
                    }
                }
                // 菜单只走底栏 ⋮，去掉整层长按，避免和竖滑/左滑抢手势
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 5.dp),
        ) {
        val showFloorAvatar by NgaAirApp.instance.settingsRepository.showPostAvatarStickers
            .collectAsStateWithLifecycle(
                initialValue = NgaAirApp.instance.settingsRepository.showPostAvatarStickers.value,
            )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            if (showFloorAvatar) {
                Avatar(floor = floor, size = (35f * fontScale).dp, onClick = onOpenUser)
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayAuthorName(floor.authorName),
                        style = MaterialTheme.typography.bodySmall.scaled(fontScale),
                        color = muteB,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable(onClick = onOpenUser),
                    )
                    if (isOp) {
                        Text(
                            text = "楼主",
                            style = MaterialTheme.typography.labelSmall.scaled(fontScale),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatPostDetailTime(floor.postDateSec, floor.postDate),
                    style = MaterialTheme.typography.bodySmall.scaled(fontScale),
                    color = muteC,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (device) {
                        PostClientDevice.ANDROID -> Icons.Outlined.PhoneAndroid
                        PostClientDevice.IOS -> Icons.Outlined.PhoneIphone
                        PostClientDevice.WINDOWS_PHONE -> Icons.Outlined.DevicesOther
                        PostClientDevice.DESKTOP -> Icons.Outlined.Computer
                    },
                    contentDescription = null,
                    modifier = Modifier.size((12f * fontScale).dp),
                    tint = muteC,
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "#${floor.lou}",
                    style = MaterialTheme.typography.bodySmall.scaled(fontScale),
                    color = muteC,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        // 处罚楼：对齐官网 warningBtn，默认折叠，点开再显正文
        if (showPunishStub) {
            Text(
                text = "用户因此帖中的发言被处罚 点击查看",
                style = MaterialTheme.typography.bodyMedium.scaled(fontScale),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { punishRevealed = true }
                    .padding(vertical = 4.dp),
            )
        } else {
            // 每楼同款：用户信息 → 本楼标题(有则显示) → 正文
            if (floor.subject.isNotBlank()) {
                Text(
                    text = floor.subject,
                    style = MaterialTheme.typography.bodyLarge.scaled(fontScale),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
            }
            // 正文：点链接仍有效；从右往左滑引用，回复走底栏
            PostContentColumn(
                blocks = floor.blocks,
                fontScale = fontScale,
                actions = contentActions,
                onContentClick = null,
            )
        }
        FloorCommentSection(
            title = "热评",
            items = floor.hotReplies,
            fontScale = fontScale,
            onOpenPid = onCommentPid,
            onOpenCommentUser = contentActions.onUid,
        )
        FloorCommentSection(
            title = "评论",
            items = floor.comments,
            fontScale = fontScale,
            onOpenPid = onCommentPid,
            onOpenCommentUser = contentActions.onUid,
        )

        // 关掉 Material 默认 48dp 最小触控，否则 IconButton 会撑出底空白
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // 有赞只显赞+数字，有踩只显踩+数字；0 分不占位；未投票时分数也淡
                val scoreIcon = (18f * fontScale).dp
                when {
                    floor.score > 0 -> {
                        Icon(
                            Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint = scoreTint,
                            modifier = Modifier.size(scoreIcon),
                        )
                        Text(
                            text = floor.score.toString(),
                            style = MaterialTheme.typography.labelMedium.scaled(fontScale),
                            color = scoreTint,
                        )
                    }
                    floor.score < 0 -> {
                        Icon(
                            Icons.Outlined.ThumbDown,
                            contentDescription = null,
                            tint = scoreTint,
                            modifier = Modifier.size(scoreIcon),
                        )
                        Text(
                            text = floor.score.toString(),
                            style = MaterialTheme.typography.labelMedium.scaled(fontScale),
                            color = scoreTint,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "菜单",
                        tint = muteC,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        }
    }
    if (menuOpen) {
        val authorLabel = displayAuthorName(floor.authorName).ifBlank { "该用户" }
        NgaActionSheet(
            onDismissRequest = { menuOpen = false },
            title = "#${floor.lou} · $authorLabel",
        ) {
            NgaActionSheetGrid(
                items = buildList {
                    // 3×3：赞/只看作者/回复 · 踩/复制地址/引用 · 复制文本/举报/送礼
                    add(
                        NgaActionSheetGridItem(
                            label = if (floor.voteState == FloorVoteState.UP) "赞 ✓" else "赞",
                            icon = Icons.Outlined.ThumbUp,
                            onClick = {
                                menuOpen = false
                                onVote(true)
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = "只看作者",
                            icon = Icons.Outlined.PersonSearch,
                            onClick = {
                                menuOpen = false
                                onOnlyAuthor()
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = if (replyEnabled) "回复" else "已锁帖",
                            icon = Icons.Outlined.ChatBubbleOutline,
                            enabled = replyEnabled,
                            onClick = {
                                menuOpen = false
                                onReply()
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = if (floor.voteState == FloorVoteState.DOWN) "踩 ✓" else "踩",
                            icon = Icons.Outlined.ThumbDown,
                            onClick = {
                                menuOpen = false
                                onVote(false)
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = "复制地址",
                            icon = Icons.Outlined.ContentCopy,
                            enabled = floor.pid.isNotBlank() && floor.pid != "0",
                            onClick = {
                                menuOpen = false
                                onCopyReplyLink()
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = if (replyEnabled) "引用" else "已锁帖",
                            icon = Icons.Outlined.FormatQuote,
                            enabled = replyEnabled,
                            onClick = {
                                menuOpen = false
                                onQuote()
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = "复制文本",
                            icon = Icons.Outlined.TextFields,
                            onClick = {
                                menuOpen = false
                                onCopyText()
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = "举报",
                            icon = Icons.Outlined.Flag,
                            enabled = floor.pid.isNotBlank() && floor.pid != "0",
                            destructive = true,
                            onClick = {
                                menuOpen = false
                                onReport()
                            },
                        ),
                    )
                    add(
                        NgaActionSheetGridItem(
                            label = "送礼",
                            icon = Icons.Outlined.Redeem,
                            onClick = {
                                menuOpen = false
                                onGift()
                            },
                        ),
                    )
                    if (canEdit) {
                        add(
                            NgaActionSheetGridItem(
                                label = "编辑本楼",
                                icon = Icons.Outlined.Edit,
                                onClick = {
                                    menuOpen = false
                                    onEdit()
                                },
                            ),
                        )
                    }
                },
            )
            // TEMP_DEBUG_RAW_DUMP — 临时菜单，正文稳定后删除本项与下方对话框
            NgaActionSheetDivider()
            NgaActionSheetItem(
                label = "保存转码正文",
                onClick = {
                    menuOpen = false
                    showRawDebug = true
                },
            )
        }
    }
    if (showRawDebug) {
        FloorRawDebugDialog(
            tid = tid,
            floor = floor,
            onDismiss = { showRawDebug = false },
        )
    }
}

/**
 * TEMP_DEBUG_RAW_DUMP — 临时对话框，正文稳定后删除。
 * 显示位置/文件名（可复制）；不展示正文。可连存多楼。
 */
@Composable
private fun FloorRawDebugDialog(
    tid: String,
    floor: TopicFloor,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var location by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val chatLine = remember(tid, floor.lou, fileName) {
        "tid=${tid.ifBlank { "—" }} #${floor.lou} $fileName"
    }
    fun copyText(label: String, text: String) {
        if (text.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
    LaunchedEffect(tid, floor.pid, floor.lou, floor.contentRaw) {
        runCatching {
            val result = FloorRawDebugStore.save(context, tid, floor)
            location = result.file.parentFile?.absolutePath.orEmpty()
            fileName = result.file.name
            count = result.count
            error = null
        }.onFailure {
            error = it.message ?: "未知错误"
            location = ""
            fileName = ""
            count = 0
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("转码正文已保存") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (error != null) {
                    Text(
                        text = "保存失败：$error",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = "位置\n${location.ifBlank { "…" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "本机已攒 $count 份，可继续转其它楼。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "文件名\n${fileName.ifBlank { "…" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row {
                        TextButton(
                            onClick = { copyText("nga-raw-name", fileName) },
                            enabled = fileName.isNotBlank(),
                        ) { Text("复制文件名") }
                        TextButton(
                            onClick = { copyText("nga-raw-chat", chatLine) },
                            enabled = fileName.isNotBlank(),
                        ) { Text("复制对话用") }
                    }
                    Text(
                        text = "对话用：$chatLine",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportFloorDialog(
    tid: String,
    floor: TopicFloor,
    onDismiss: () -> Unit,
    onReported: (String) -> Unit,
) {
    val api = remember { ReportApi() }
    val scope = rememberCoroutineScope()
    var selectedType by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("举报") },
        text = {
            Column {
                Text(
                    text = "举报 ${displayAuthorName(floor.authorName).ifBlank { "该用户" }} 的回复",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.ngaExtra.secondaryLabel,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "举报类型 *",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ReportApi.TYPES.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                if (error != null) error = null
                            },
                            enabled = !submitting,
                            label = {
                                Text(
                                    text = type,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = reason,
                    onValueChange = {
                        reason = it.take(200)
                        if (error != null) error = null
                    },
                    label = { Text("举报理由") },
                    placeholder = { Text("可补充说明（选填）") },
                    enabled = !submitting,
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = NgaCardShape,
                    colors = ngaFilledFieldColors(),
                )
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting && selectedType != null,
                onClick = {
                    val type = selectedType ?: return@TextButton
                    scope.launch {
                        submitting = true
                        error = null
                        try {
                            val msg = api.report(
                                tid = tid,
                                pid = floor.pid,
                                type = type,
                                reason = reason,
                            )
                            onReported(msg)
                        } catch (e: Exception) {
                            error = e.message ?: "举报失败"
                        } finally {
                            submitting = false
                        }
                    }
                },
            ) {
                Text(
                    text = if (submitting) "提交中…" else "提交",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun Avatar(
    floor: TopicFloor,
    size: Dp = 35.dp,
    onClick: () -> Unit = {},
) {
    val placeholder = painterResource(R.drawable.default_avatar)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (floor.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = floor.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                placeholder = placeholder,
                error = placeholder,
                fallback = placeholder,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = placeholder,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
