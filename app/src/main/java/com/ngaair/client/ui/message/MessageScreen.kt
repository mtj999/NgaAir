package com.ngaair.client.ui.message

import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuDivider
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Mail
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ngaair.client.data.message.InteractionItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 互动列表首屏条数；点「加载更多」再露一批（get_all 已整箱到手，纯 UI 截断）。 */
private const val INTERACTION_PAGE_SIZE = 30

/**
 * 消息页：系统 / 私聊收起成入口；互动消息在本页展开。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageScreen(
    onLoginClick: () -> Unit,
    onSystemClick: () -> Unit,
    onPrivateClick: () -> Unit,
    onComposeNew: () -> Unit,
    onInteractionClick: (InteractionItem) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    title: String = "消息",
    viewModel: MessageViewModel = viewModel(factory = MessageViewModel.factory()),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClearList by remember { mutableStateOf(false) }
    var interactionVisible by remember { mutableIntStateOf(INTERACTION_PAGE_SIZE) }

    LaunchedEffect(state.toast) {
        val msg = state.toast ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.consumeToast()
    }

    // 首次进入拉一次；之后只靠下拉 / 再点消息 Tab，不在 ON_RESUME 自动刷
    LaunchedEffect(state.loggedIn) {
        if (state.loggedIn) viewModel.loadInboxIfNeeded()
    }

    if (confirmClearList) {
        AlertDialog(
            onDismissRequest = { if (!state.menuBusy) confirmClearList = false },
            title = { Text("清空列表") },
            text = { Text("确定清空互动提醒列表吗？此操作不会删除私信会话。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearList = false
                        viewModel.clearNotiList()
                    },
                    enabled = !state.menuBusy,
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClearList = false },
                    enabled = !state.menuBusy,
                ) { Text("取消") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        modifier = modifier,
        topBar = {
            NgaTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "返回",
                            )
                        }
                    }
                },
                actions = {
                    if (state.loggedIn) {
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                enabled = !state.menuBusy,
                            ) {
                                if (state.menuBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "更多",
                                    )
                                }
                            }
                            NgaDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                NgaDropdownMenuItem(
                                    text = { Text("新建私信") },
                                    onClick = {
                                        menuOpen = false
                                        onComposeNew()
                                    },
                                )
                                NgaDropdownMenuItem(
                                    text = { Text("一键已读") },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.markAllRead()
                                    },
                                )
                                NgaDropdownMenuDivider()
                                NgaDropdownMenuItem(
                                    text = { Text("清空列表") },
                                    onClick = {
                                        menuOpen = false
                                        confirmClearList = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (!state.loggedIn) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "登录后查看消息",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onLoginClick) { Text("去登录") }
            }
            return@Scaffold
        }

        PullToRefreshBox(
            // 首进只用中间转圈，避免与下拉刷新指示器叠成两个
            isRefreshing = state.refreshing && !state.initialLoading,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.initialLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                state.error != null && state.interactions.isEmpty() -> {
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

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item(key = "system") {
                            CollapsedInboxRow(
                                title = "系统消息",
                                preview = state.systemPreview.ifBlank { "查看系统通知" },
                                icon = Icons.Filled.Campaign,
                                // 系统多为签到噪音，入口不亮红点
                                showDot = false,
                                onClick = onSystemClick,
                            )
                            HorizontalDivider(
                                thickness = NgaDimens.hairline,
                                    color = MaterialTheme.ngaExtra.separator,
                            )
                        }
                        item(key = "private") {
                            CollapsedInboxRow(
                                title = "私聊消息",
                                preview = state.privatePreview.ifBlank { "暂无私信" },
                                icon = Icons.Filled.Mail,
                                showDot = state.privateUnread,
                                onClick = onPrivateClick,
                            )
                            HorizontalDivider(
                                thickness = NgaDimens.hairline,
                                    color = MaterialTheme.ngaExtra.separator,
                            )
                        }
                        item(key = "interaction_header") {
                            Text(
                                text = "互动消息",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                        if (state.interactions.isEmpty()) {
                            item(key = "interaction_empty") {
                                Text(
                                    text = "暂无互动",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        } else {
                            val visible = state.interactions.take(interactionVisible)
                            items(visible, key = { it.id }) { item ->
                                InteractionRow(
                                    item = item,
                                    emphasize = item.unread,
                                    onClick = { onInteractionClick(item) },
                                )
                                HorizontalDivider(
                                    thickness = NgaDimens.hairline,
                                    color = MaterialTheme.ngaExtra.separator,
                                )
                            }
                            if (interactionVisible < state.interactions.size) {
                                item(key = "interaction_more") {
                                    MessageLoadMoreRow(
                                        loading = false,
                                        onClick = {
                                            interactionVisible =
                                                (interactionVisible + INTERACTION_PAGE_SIZE)
                                                    .coerceAtMost(state.interactions.size)
                                        },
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
private fun CollapsedInboxRow(
    title: String,
    preview: String,
    icon: ImageVector,
    showDot: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = if (showDot) FontWeight.Bold else FontWeight.Medium,
                )
                if (showDot) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = preview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f),
        )
    }
}

@Composable
private fun InteractionRow(
    item: InteractionItem,
    emphasize: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "${item.userName} ${item.kind.actionLabel}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.subject,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = formatRelativeTime(item.timestampSec),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
        )
    }
}

private fun formatRelativeTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val now = System.currentTimeMillis() / 1000
    val delta = now - epochSec
    return when {
        delta < 60 -> "刚刚"
        delta < 3600 -> "${delta / 60} 分钟前"
        delta < 86400 -> "${delta / 3600} 小时前"
        delta < 86400 * 7 -> "${delta / 86400} 天前"
        else -> SimpleDateFormat("MM-dd", Locale.CHINA).format(Date(epochSec * 1000))
    }
}
