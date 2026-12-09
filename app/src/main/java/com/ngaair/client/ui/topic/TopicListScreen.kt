package com.ngaair.client.ui.topic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.ViewAgenda
import com.ngaair.client.data.NgaUrls
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.SessionSnapshot
import com.ngaair.client.data.editor.PostEditorAction
import com.ngaair.client.data.editor.PostEditorTarget
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.settings.ReadingFontScale
import com.ngaair.client.data.topic.ForumHeader
import com.ngaair.client.data.topic.TopicListMode
import com.ngaair.client.data.topic.TopicReplyOrder
import com.ngaair.client.data.topic.TopicSummary
import com.ngaair.client.data.topic.TopicTitleColor
import com.ngaair.client.ui.common.InitialLoadingPane
import com.ngaair.client.ui.common.NgaActionSheet
import com.ngaair.client.ui.common.NgaActionSheetItem
import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuDivider
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.PageJumpBar
import com.ngaair.client.ui.common.PageJumpBarStyle
import com.ngaair.client.ui.common.ReadingFontScaleSheet
import com.ngaair.client.ui.common.ngaClickable
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.util.displayAuthorName
import com.ngaair.client.ui.util.formatTopicTime
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicListScreen(
    forum: Forum,
    onBack: () -> Unit,
    onTopicClick: (TopicSummary) -> Unit,
    onNeedLogin: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSubforum: (Forum) -> Unit,
    onOpenTopicById: (String) -> Unit = {},
    onOpenEditor: (PostEditorTarget) -> Unit = {},
    postEditorSubmitted: Boolean = false,
    postEditorNewTid: String? = null,
    onPostEditorResultConsumed: () -> Unit = {},
    hasMessageUnread: Boolean = false,
    viewModel: TopicListViewModel = viewModel(
        key = forum.key,
        factory = TopicListViewModel.factory(forum),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = NgaAirApp.instance.settingsRepository
    val showListImages by settings.showListImages
        .collectAsStateWithLifecycle(initialValue = settings.showListImages.value)
    val showForumShortcuts by settings.showForumShortcuts
        .collectAsStateWithLifecycle(initialValue = settings.showForumShortcuts.value)
    val fontScale by NgaAirApp.instance.settingsRepository.readingFontScale
        .collectAsStateWithLifecycle(initialValue = ReadingFontScale.DEFAULT)
    val session by NgaAirApp.instance.sessionRepository.session
        .collectAsStateWithLifecycle(
            initialValue = NgaAirApp.instance.sessionRepository.session.value,
        )
    var menuOpen by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showSubforums by remember { mutableStateOf(false) }
    var showForumInfo by remember { mutableStateOf(false) }
    // 进帖再返回时保留列表滚动位置，避免又滚回页顶
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var handledScrollToken by rememberSaveable { mutableLongStateOf(0L) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(forum.key) {
        val catalog = NgaAirApp.instance.forumRepository.catalog.value
        NgaAirApp.instance.recentForumStore.record(forum.enrichFrom(catalog))
    }

    LaunchedEffect(showListImages) {
        viewModel.setShowListImages(showListImages)
    }

    LaunchedEffect(showForumShortcuts) {
        viewModel.setShowForumShortcuts(showForumShortcuts)
    }

    LaunchedEffect(state.scrollToTopToken) {
        val token = state.scrollToTopToken
        if (token > 0L && token != handledScrollToken) {
            handledScrollToken = token
            listState.scrollToItem(0)
        }
    }

    // 已有列表时加载失败：snackbar 透传站点提示，不整页盖掉
    LaunchedEffect(state.error) {
        val err = state.error ?: return@LaunchedEffect
        if (state.topics.isEmpty()) return@LaunchedEffect
        snackbar.showSnackbar(err)
        viewModel.clearError()
    }

    LaunchedEffect(listState, state.topics, state.showListImages) {
        snapshotFlow {
            val topics = state.topics
            listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                topics.getOrNull(info.index)?.tid
            }
        }
            .distinctUntilChanged()
            .collect { tids -> viewModel.onVisibleTopics(tids) }
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = {
                    Text(
                        text = forum.name,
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
                    // 搜索 / 铃铛 / 菜单：触控区 36dp，略收紧间距
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides 36.dp,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                scope.launch {
                                    val loggedIn =
                                        NgaAirApp.instance.sessionRepository.session.first().isLoggedIn
                                    if (!loggedIn) {
                                        snackbar.showSnackbar("请先登录")
                                        onNeedLogin()
                                    } else {
                                        onOpenSearch()
                                    }
                                }
                            }) {
                                Icon(Icons.Filled.Search, contentDescription = "搜索")
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    val loggedIn =
                                        NgaAirApp.instance.sessionRepository.session.first().isLoggedIn
                                    if (!loggedIn) {
                                        snackbar.showSnackbar("请先登录")
                                        onNeedLogin()
                                    } else {
                                        onOpenNotifications()
                                    }
                                }
                            }) {
                                if (hasMessageUnread) {
                                    BadgedBox(
                                        badge = { Badge(modifier = Modifier.size(8.dp)) },
                                    ) {
                                        Icon(Icons.Outlined.Notifications, contentDescription = "提醒")
                                    }
                                } else {
                                    Icon(Icons.Outlined.Notifications, contentDescription = "提醒")
                                }
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "菜单")
                                }
                                NgaDropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                ) {
                                    NgaDropdownMenuItem(
                                        text = { Text("发帖") },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Create, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            scope.launch {
                                                val loggedIn =
                                                    NgaAirApp.instance.sessionRepository.session.first().isLoggedIn
                                                if (!loggedIn) {
                                                    snackbar.showSnackbar("请先登录")
                                                    onNeedLogin()
                                                } else {
                                                    onOpenEditor(
                                                        PostEditorTarget(
                                                            action = PostEditorAction.NEW,
                                                            fid = forum.fid.orEmpty(),
                                                            stid = forum.stid.orEmpty(),
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                    )
                                    NgaDropdownMenuItem(
                                        text = {
                                            Text(if (state.forumFavored) "已收藏" else "收藏")
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.Star, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            scope.launch {
                                                val loggedIn =
                                                    NgaAirApp.instance.sessionRepository.session.first().isLoggedIn
                                                if (!loggedIn) {
                                                    snackbar.showSnackbar("请先登录")
                                                    onNeedLogin()
                                                    return@launch
                                                }
                                                viewModel.toggleForumFavorite { _, msg ->
                                                    scope.launch { snackbar.showSnackbar(msg) }
                                                }
                                            }
                                        },
                                    )
                                    if (state.forumInfo.isNotBlank()) {
                                        NgaDropdownMenuItem(
                                            text = { Text("版块说明") },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.Info, contentDescription = null)
                                            },
                                            onClick = {
                                                menuOpen = false
                                                showForumInfo = true
                                            },
                                        )
                                    }
                                    if (state.forumHeader != null) {
                                        NgaDropdownMenuItem(
                                            text = {
                                                Text(
                                                    state.forumHeader?.title
                                                        ?.takeIf { it.isNotBlank() }
                                                        ?: "版头",
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Outlined.ViewAgenda, contentDescription = null)
                                            },
                                            onClick = {
                                                menuOpen = false
                                                openForumHeader(
                                                    header = state.forumHeader,
                                                    context = context,
                                                    onOpenTopicById = onOpenTopicById,
                                                    onOpenSubforum = onOpenSubforum,
                                                    snackbar = snackbar,
                                                    scope = scope,
                                                )
                                            },
                                        )
                                    }
                                    if (state.subforums.isNotEmpty()) {
                                        NgaDropdownMenuItem(
                                            text = { Text("子版块 / 合集") },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Outlined.AccountTree,
                                                    contentDescription = null,
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                showSubforums = true
                                            },
                                        )
                                    }
                                    NgaDropdownMenuDivider()
                                    NgaDropdownMenuItem(
                                        text = { Text("字号 · ${ReadingFontScale.label(fontScale)}") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.FormatSize,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            showFontSheet = true
                                        },
                                    )
                                    NgaDropdownMenuDivider()
                                    NgaDropdownMenuItem(
                                        text = { Text("浏览历史") },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.History, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onOpenHistory()
                                        },
                                    )
                                    NgaDropdownMenuItem(
                                        text = { Text("打开网页版") },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            val url = forumWebUrl(forum)
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url)),
                                                )
                                            }.onFailure {
                                                scope.launch {
                                                    snackbar.showSnackbar("无法打开网页版")
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            PageJumpBar(
                page = state.page,
                totalPages = state.totalPages,
                style = PageJumpBarStyle.TOPIC_LIST,
                onPrev = { viewModel.loadPage(state.page - 1) },
                onNext = { viewModel.loadPage(state.page + 1) },
                onJump = { viewModel.loadPage(it) },
                onRefresh = viewModel::refresh,
                enabled = !state.loading && !state.refreshing,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TopicModeTabs(
                mode = state.mode,
                replyOrder = state.replyOrder,
                onSelect = viewModel::setMode,
                onToggleReplyOrder = viewModel::toggleReplyOrder,
            )
            PullToRefreshBox(
                isRefreshing = state.refreshing && !state.initialLoading,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.initialLoading -> {
                        InitialLoadingPane(onRefresh = viewModel::refresh)
                    }
                    state.error != null && state.topics.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.onBackground)
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = viewModel::refresh) { Text("重试") }
                        }
                    }
                    state.topics.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("暂无帖子", color = MaterialTheme.ngaExtra.meta)
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                horizontal = 4.dp,
                                vertical = 0.dp,
                            ),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(state.topics, key = { i, t -> "${t.listKey}#$i" }) { _, topic ->
                                TopicRow(
                                    topic = topic,
                                    showImages = state.showListImages,
                                    fontScale = fontScale,
                                    onClick = {
                                        val shortcut = topic.shortcutForum
                                        if (shortcut != null) onOpenSubforum(shortcut)
                                        else onTopicClick(topic)
                                    },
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
    }

    if (showSubforums) {
        val parentIsForum = !forum.fid.isNullOrBlank() &&
            (forum.stid.isNullOrBlank() || forum.stid == "0")
        SubforumPanelSheet(
            items = state.subforums,
            parentIsForum = parentIsForum,
            loggedIn = session.isLoggedIn,
            onDismiss = { showSubforums = false },
            onOpen = onOpenSubforum,
            onToggleShown = { item, shown ->
                viewModel.setSubforumShown(item, shown) { msg ->
                    scope.launch { snackbar.showSnackbar(msg) }
                }
            },
        )
    }

    if (showForumInfo) {
        NgaActionSheet(
            onDismissRequest = { showForumInfo = false },
            title = "版块说明",
        ) {
            Text(
                text = state.forumInfo.ifBlank { "暂无说明" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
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

    LaunchedEffect(postEditorSubmitted) {
        if (!postEditorSubmitted) return@LaunchedEffect
        val newTid = postEditorNewTid
        onPostEditorResultConsumed()
        viewModel.refresh()
        snackbar.showSnackbar("发帖成功")
        if (!newTid.isNullOrBlank()) {
            onTopicClick(
                TopicSummary(
                    tid = newTid,
                    title = "新帖",
                ),
            )
        }
    }
}

@Composable
private fun TopicModeTabs(
    mode: TopicListMode,
    replyOrder: TopicReplyOrder,
    onSelect: (TopicListMode) -> Unit,
    onToggleReplyOrder: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopicListMode.entries.forEach { item ->
                val selected = mode == item
                val label = if (item == TopicListMode.NEW_REPLY && selected) {
                    replyOrder.tabLabel
                } else {
                    item.label
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (item == TopicListMode.NEW_REPLY && selected) {
                                onToggleReplyOrder()
                            } else {
                                onSelect(item)
                            }
                        }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.ngaExtra.meta
                        },
                        textAlign = TextAlign.Center,
                    )
                    if (item == TopicListMode.NEW_REPLY && selected) {
                        Icon(
                            Icons.Filled.UnfoldMore,
                            contentDescription = replyOrder.label,
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .height(16.dp),
                            tint = MaterialTheme.ngaExtra.meta,
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MaterialTheme.ngaExtra.separator),
        )
    }
}

private fun openForumHeader(
    header: ForumHeader?,
    context: android.content.Context,
    onOpenTopicById: (String) -> Unit,
    onOpenSubforum: (Forum) -> Unit,
    snackbar: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    if (header == null) return
    val data = header.openData.trim()
    if (data.isBlank()) {
        scope.launch { snackbar.showSnackbar("版头无跳转目标") }
        return
    }
    when (header.openType) {
        0 -> onOpenSubforum(Forum(fid = data, name = header.title.ifBlank { "版块" }))
        1 -> onOpenTopicById(data)
        2 -> onOpenSubforum(Forum(stid = data, name = header.title.ifBlank { "合集" }))
        3 -> {
            val url = when {
                data.startsWith("http", ignoreCase = true) -> data
                data.startsWith("//") -> "https:$data"
                else -> "https://bbs.nga.cn/$data"
            }
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure {
                scope.launch { snackbar.showSnackbar("无法打开链接") }
            }
        }
        else -> scope.launch { snackbar.showSnackbar("暂不支持该版头类型") }
    }
}

/** 帖子列表行；用户主页「Ta 的发帖」等处复用，保证版式一致。 */
@Composable
internal fun TopicRow(
    topic: TopicSummary,
    showImages: Boolean,
    onClick: () -> Unit,
    fontScale: Float = 1f,
) {
    val extra = MaterialTheme.ngaExtra
    // 列表 meta：介于 secondaryLabel(~0.60) 与 tertiaryLabel(~0.30) 之间
    val metaMute = extra.secondaryLabel.copy(alpha = 0.5f)
    val titleColor = titleColorOf(extra, topic.titleColor)
        ?: MaterialTheme.colorScheme.onSurface
    val previews = if (showImages) topic.previewUrls else emptyList()
    val shortcut = topic.shortcutForum
    val titleParts = if (shortcut == null) splitTopicTitleTags(topic.title) else null
    val displayTitle = shortcut?.name ?: titleParts?.body?.ifBlank { topic.title } ?: topic.title
    val metaLine = buildTopicMetaLine(
        forumName = if (shortcut == null) topic.forumName else "",
        tags = titleParts?.tags.orEmpty(),
    )
    val titleStyle = MaterialTheme.typography.titleMedium.let { s ->
        s.copy(fontSize = s.fontSize * fontScale, lineHeight = s.lineHeight * fontScale)
    }
    val metaStyle = MaterialTheme.typography.labelMedium.let { s ->
        s.copy(fontSize = s.fontSize * fontScale, lineHeight = s.lineHeight * fontScale)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ngaClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (metaLine.isNotEmpty()) {
            Text(
                text = metaLine,
                style = metaStyle,
                color = metaMute,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = displayTitle,
            style = titleStyle,
            color = titleColor,
            fontWeight = if (topic.titleBold || shortcut != null) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (topic.titleItalic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (topic.titleUnderline) {
                TextDecoration.Underline
            } else {
                TextDecoration.None
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (shortcut == null && previews.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            TopicPreviewImages(urls = previews)
        }

        if (shortcut == null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val time = formatTopicTime(topic.lastPostSec.takeIf { it > 0 } ?: topic.postDateSec)
                Text(
                    text = time.ifBlank { "—" },
                    style = metaStyle,
                    color = metaMute,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "回复",
                        tint = metaMute,
                        modifier = Modifier.size((12f * fontScale).dp),
                    )
                    Text(
                        text = topic.replies.toString(),
                        style = metaStyle,
                        color = metaMute,
                        maxLines = 1,
                    )
                    Text(
                        text = " · ${displayAuthorName(topic.author)}",
                        style = metaStyle,
                        color = metaMute,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicPreviewImages(urls: List<String>) {
    val show = urls.take(3)
    val gap = 5.dp
    val thumbShape = RoundedCornerShape(6.dp)
    val thumbHeight = 110.dp
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        show.forEach { url ->
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(false)
                    .size(256)
                    .build(),
                contentDescription = null,
            ) {
                when (val painterState = painter.state) {
                    is AsyncImagePainter.State.Success -> {
                        val size = painterState.painter.intrinsicSize
                        val ratio = if (size.width > 0 && size.height > 0) {
                            (size.width / size.height).coerceIn(0.5f, 2.2f)
                        } else {
                            1f
                        }
                        SubcomposeAsyncImageContent(
                            modifier = Modifier
                                .height(thumbHeight)
                                .width(thumbHeight * ratio)
                                .clip(thumbShape),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    else -> {
                        Box(
                            modifier = Modifier
                                .height(thumbHeight)
                                .width(thumbHeight)
                                .clip(thumbShape)
                                .background(MaterialTheme.colorScheme.background),
                        )
                    }
                }
            }
        }
    }
}

private fun titleColorOf(
    extra: com.ngaair.client.ui.theme.NgaExtraColors,
    color: TopicTitleColor,
) = when (color) {
    TopicTitleColor.RED -> extra.titleRed
    TopicTitleColor.BLUE -> extra.titleBlue
    TopicTitleColor.GREEN -> extra.titleGreen
    TopicTitleColor.ORANGE -> extra.titleOrange
    TopicTitleColor.SILVER -> extra.titleSilver
    TopicTitleColor.NONE -> null
}

/** 版块网页版入口（thread.php）。 */
private fun forumWebUrl(forum: Forum): String {
    val stid = forum.stid?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
    val fid = forum.fid?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        stid != null -> "${NgaUrls.THREAD}?stid=$stid"
        fid != null -> "${NgaUrls.THREAD}?fid=$fid"
        else -> NgaUrls.THREAD
    }
}
