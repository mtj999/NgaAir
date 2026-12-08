package com.ngaair.client.ui.user

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ngaair.client.NgaAirApp
import com.ngaair.client.R
import com.ngaair.client.ui.common.rememberSizedImageRequest
import com.ngaair.client.data.settings.ReadingFontScale
import com.ngaair.client.data.topic.PostContentParser
import com.ngaair.client.data.topic.TopicSummary
import com.ngaair.client.data.topic.TopicTitleColor
import com.ngaair.client.data.topic.UserTopicKind
import com.ngaair.client.data.user.UserProfile
import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.PageJumpBar
import com.ngaair.client.ui.common.PageJumpBarStyle
import com.ngaair.client.ui.common.ngaClickable
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.topic.PostContentColumn
import com.ngaair.client.ui.topic.TopicRow
import com.ngaair.client.ui.util.formatTopicTime
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    uid: String,
    hintName: String = "",
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onTopicClick: (TopicSummary) -> Unit,
    /** 预填收件人打开新建私信。 */
    onOpenPm: (to: String) -> Unit = {},
    /** 仅本人资料：点「关注 / 被关注」进列表。 */
    onOpenFollowing: () -> Unit = {},
    onOpenFans: () -> Unit = {},
    viewModel: UserProfileViewModel = viewModel(
        key = "user:$uid",
        factory = UserProfileViewModel.factory(uid, hintName),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fontScale by NgaAirApp.instance.settingsRepository.readingFontScale
        .collectAsStateWithLifecycle(initialValue = ReadingFontScale.DEFAULT)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val profile = state.profile
    var menuOpen by remember { mutableStateOf(false) }

    // 翻页 / 切换发帖·回复后滚回顶部（否则仍停在上一页底部）
    LaunchedEffect(state.topicPage, state.topicKind) {
        listState.scrollToItem(0)
    }

    fun runRelationAction(block: ((Boolean, String) -> Unit) -> Unit) {
        block { ok, msg ->
            scope.launch {
                if (!ok && msg == "请先登录") onNeedLogin()
                if (msg.isNotBlank()) snackbar.showSnackbar(msg)
            }
        }
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text(profile?.userName?.ifBlank { "用户" } ?: "用户") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (!state.isSelf) {
                        // DropdownMenu 锚在父布局；须与按钮同 Box，否则会落到 actions 行左侧
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "菜单")
                            }
                            NgaDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                NgaDropdownMenuItem(
                                    text = {
                                        Text(if (state.following) "取消关注" else "关注")
                                    },
                                    enabled = !state.actionBusy,
                                    onClick = {
                                        menuOpen = false
                                        runRelationAction(viewModel::toggleFollow)
                                    },
                                )
                                NgaDropdownMenuItem(
                                    text = {
                                        Text(if (state.blocked) "移出黑名单" else "拉黑")
                                    },
                                    enabled = !state.actionBusy,
                                    onClick = {
                                        menuOpen = false
                                        runRelationAction(viewModel::toggleBlock)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (state.topicTotalPages > 1 || state.topics.isNotEmpty()) {
                PageJumpBar(
                    page = state.topicPage,
                    totalPages = state.topicTotalPages.coerceAtLeast(1),
                    style = PageJumpBarStyle.TOPIC_LIST,
                    onPrev = { viewModel.loadTopicPage(state.topicPage - 1) },
                    onNext = { viewModel.loadTopicPage(state.topicPage + 1) },
                    onJump = { viewModel.loadTopicPage(it) },
                    onRefresh = { viewModel.loadTopicPage(state.topicPage) },
                    enabled = !state.topicsLoading && !state.loading,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            state.loading && profile == null -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            state.error != null && profile == null -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(state.error.orEmpty())
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { viewModel.refresh() }) {
                        Text("重试")
                    }
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    item {
                        ProfileHeader(
                            profile = profile,
                            uid = uid,
                            isSelf = state.isSelf,
                            onPm = {
                                val to = profile?.userName?.takeIf { it.isNotBlank() } ?: uid
                                if (!NgaAirApp.instance.sessionRepository.session.value.isLoggedIn) {
                                    onNeedLogin()
                                } else {
                                    onOpenPm(to)
                                }
                            },
                            onOpenFollowing = if (state.isSelf) onOpenFollowing else null,
                            onOpenFans = if (state.isSelf) onOpenFans else null,
                        )
                    }
                    item {
                        UserTopicTabs(
                            kind = state.topicKind,
                            onSelect = viewModel::setTopicKind,
                        )
                    }
                    when {
                        state.topicsLoading && state.topics.isEmpty() -> {
                            item {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp)
                                }
                            }
                        }
                        state.topicsError != null && state.topics.isEmpty() -> {
                            item {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(state.topicsError.orEmpty())
                                    TextButton(onClick = { viewModel.loadTopicPage(1) }) {
                                        Text("重试")
                                    }
                                }
                            }
                        }
                        state.topics.isEmpty() -> {
                            item {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (state.topicKind == UserTopicKind.POSTS) {
                                            "暂无发帖"
                                        } else {
                                            "暂无回复"
                                        },
                                        color = MaterialTheme.ngaExtra.meta,
                                    )
                                }
                            }
                        }
                        else -> {
                            // 回复列表同一帖可能多条，不能只用 tid 当 key
                            itemsIndexed(
                                state.topics,
                                key = { index, topic ->
                                    "${topic.tid}-${topic.pid}-$index"
                                },
                            ) { _, topic ->
                                when (state.topicKind) {
                                    UserTopicKind.POSTS -> TopicRow(
                                        topic = topic,
                                        showImages = false,
                                        fontScale = fontScale,
                                        onClick = { onTopicClick(topic) },
                                    )
                                    UserTopicKind.REPLIES -> ProfileReplyRow(
                                        topic = topic,
                                        onClick = { onTopicClick(topic) },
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
}

@Composable
private fun ProfileHeader(
    profile: UserProfile?,
    uid: String,
    isSelf: Boolean,
    onPm: () -> Unit,
    onOpenFollowing: (() -> Unit)? = null,
    onOpenFans: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(url = profile?.avatarUrl.orEmpty())
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile?.userName?.ifBlank { "UID$uid" } ?: "UID$uid",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (profile?.isVip == true) {
                        Spacer(Modifier.width(6.dp))
                        MiniBadge("会员")
                    }
                    if (profile?.isAdmin == true) {
                        Spacer(Modifier.width(4.dp))
                        MiniBadge("管理")
                    }
                    if (profile?.muted == true) {
                        Spacer(Modifier.width(4.dp))
                        MiniBadge("禁言")
                    }
                }
                Text(
                    text = "UID $uid",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
            if (!isSelf) {
                Spacer(Modifier.width(8.dp))
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides 32.dp,
                ) {
                    Button(
                        onClick = onPm,
                        shape = NgaCardShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("私信", maxLines = 1)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                InfoLine("级别", profile?.group?.ifBlank { "—" } ?: "—")
                InfoLine(
                    "威望",
                    profile?.fame?.let { f ->
                        if (f == f.toLong().toFloat()) f.toLong().toString() else f.toString()
                    } ?: "—",
                )
                InfoLine("发帖", profile?.postCount?.toString() ?: "—")
                InfoLine("金钱", profile?.money?.let { formatNgaMoney(it) } ?: "—")
                if (!profile?.title.isNullOrBlank()) {
                    InfoLine("头衔", profile?.title.orEmpty())
                }
                if ((profile?.regDateSec ?: 0L) > 0L) {
                    InfoLine("注册", formatRegDate(profile!!.regDateSec))
                }
            }
            Column(Modifier.weight(1f)) {
                InfoLine("IP属地", profile?.ipLoc?.ifBlank { "—" } ?: "—")
                InfoLine(
                    "被关注",
                    profile?.followByNum?.toString() ?: "—",
                    onClick = onOpenFans,
                )
                InfoLine(
                    "关注",
                    profile?.followNum?.toString() ?: "—",
                    onClick = onOpenFollowing,
                )
                InfoLine("获赞", profile?.likeCount?.toString() ?: "—")
                InfoLine("礼物", profile?.giftCount?.toString() ?: "—")
            }
        }

        val sign = profile?.signature.orEmpty()
        if (sign.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "签名",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.ngaExtra.meta,
            )
            Spacer(Modifier.height(4.dp))
            val blocks = remember(sign) { PostContentParser.parse(sign) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
            ) {
                PostContentColumn(blocks = blocks, fontScale = 0.92f)
            }
        }
    }
}

@Composable
private fun UserTopicTabs(
    kind: UserTopicKind,
    onSelect: (UserTopicKind) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        ) {
            listOf(
                UserTopicKind.POSTS to "Ta 的发帖",
                UserTopicKind.REPLIES to "Ta 的回复",
            ).forEach { (item, label) ->
                val selected = kind == item
                Text(
                    text = label,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(item) }
                        .padding(vertical = 10.dp),
                    textAlign = TextAlign.Center,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.ngaExtra.meta
                    },
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(MaterialTheme.ngaExtra.separator),
        )
    }
}

@Composable
private fun ProfileReplyRow(
    topic: TopicSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = MaterialTheme.ngaExtra
    // 与帖子列表 meta 同色；标题跟列表标题样式，透明度压低以免抢回复正文
    val metaMute = extra.secondaryLabel.copy(alpha = 0.5f)
    val titleBase = when (topic.titleColor) {
        TopicTitleColor.RED -> extra.titleRed
        TopicTitleColor.BLUE -> extra.titleBlue
        TopicTitleColor.GREEN -> extra.titleGreen
        TopicTitleColor.ORANGE -> extra.titleOrange
        TopicTitleColor.SILVER -> extra.titleSilver
        TopicTitleColor.NONE -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier
            .fillMaxWidth()
            .ngaClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            text = topic.title,
            style = MaterialTheme.typography.titleMedium,
            color = titleBase.copy(alpha = 0.32f),
            fontWeight = if (topic.titleBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (topic.titleItalic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (topic.titleUnderline) {
                TextDecoration.Underline
            } else {
                TextDecoration.None
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (topic.replyPreview.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = topic.replyPreview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NgaCardShape)
                    .background(extra.cardFill)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        val time = formatTopicTime(topic.postDateSec.takeIf { it > 0 } ?: topic.lastPostSec)
        Text(
            text = time.ifBlank { "—" },
            style = MaterialTheme.typography.labelMedium,
            color = metaMute,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileAvatar(url: String) {
    val placeholder = painterResource(R.drawable.default_avatar)
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = rememberSizedImageRequest(url, 56.dp, maxPx = 256),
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

@Composable
private fun MiniBadge(text: String) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 固定宽够「IP属地」四字，避免换行把左右两列挤错位
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.width(56.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = if (onClick != null) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatRegDate(sec: Long): String {
    if (sec <= 0L) return "—"
    return SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(sec * 1000L))
}

/** 站点 money 为铜币总数：1金=100银=10000铜；0 档省略。 */
private fun formatNgaMoney(copperTotal: Int): String {
    val total = copperTotal.coerceAtLeast(0)
    if (total == 0) return "0铜"
    val gold = total / 10000
    val silver = (total / 100) % 100
    val copper = total % 100
    return buildString {
        if (gold > 0) append("${gold}金")
        if (silver > 0) append("${silver}银")
        if (copper > 0) append("${copper}铜")
    }
}
