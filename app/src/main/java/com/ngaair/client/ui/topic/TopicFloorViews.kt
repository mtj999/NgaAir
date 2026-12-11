package com.ngaair.client.ui.topic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ngaair.client.NgaAirApp
import com.ngaair.client.R
import com.ngaair.client.data.topic.FloorComment
import com.ngaair.client.data.topic.FloorRawDebugStore
import com.ngaair.client.data.topic.FloorVoteState
import com.ngaair.client.data.topic.PostClientDevice
import com.ngaair.client.data.topic.PostContentParser
import com.ngaair.client.data.topic.ReportApi
import com.ngaair.client.data.topic.TopicFloor
import com.ngaair.client.data.topic.parsePostClientDevice
import com.ngaair.client.ui.common.NgaActionSheet
import com.ngaair.client.ui.common.NgaActionSheetDivider
import com.ngaair.client.ui.common.NgaActionSheetGrid
import com.ngaair.client.ui.common.NgaActionSheetGridItem
import com.ngaair.client.ui.common.NgaActionSheetItem
import com.ngaair.client.ui.common.ngaFilledFieldColors
import com.ngaair.client.ui.common.rememberSizedImageRequest
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.util.displayAuthorName
import com.ngaair.client.ui.util.formatPostDetailTime
import kotlinx.coroutines.launch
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
internal fun BlockedFloorStub(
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
internal fun TextStyle.scaled(scale: Float): TextStyle {
    if (scale == 1f) return this
    return copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
}

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showRawDebug by remember { mutableStateOf(false) }
    var punishRevealed by remember(floor.pid, floor.lou) { mutableStateOf(false) }
    val rawDumpEnabled by NgaAirApp.instance.settingsRepository.contentRawDumpEnabled
        .collectAsStateWithLifecycle(
            initialValue = NgaAirApp.instance.settingsRepository.contentRawDumpEnabled.value,
        )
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
    val quoteThresholdPx = with(density) { 45.dp.toPx() }
    // 官方行级侧滑：左滑露出引用；confirm 后回弹，不真删除行
    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { quoteThresholdPx },
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && replyEnabled) {
                onQuote()
            }
            false
        },
    )
    val revealQuote =
        dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                // 菜单只走底栏 ⋮，去掉整层长按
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
                // 仅头像下移，昵称/时间行不动
                Box(Modifier.padding(top = 3.dp)) {
                    Avatar(floor = floor, size = (30f * fontScale).dp, onClick = onOpenUser)
                }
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
            // TEMP_DEBUG_RAW_DUMP — 隐私设置「正文排查」打开后显示；作者说「不用转码正文了」后整段删除
            if (rawDumpEnabled) {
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
    }
    if (rawDumpEnabled && showRawDebug) {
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
internal fun ReportFloorDialog(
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
    size: Dp = 30.dp,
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
                model = rememberSizedImageRequest(floor.avatarUrl, size, maxPx = 192),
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
