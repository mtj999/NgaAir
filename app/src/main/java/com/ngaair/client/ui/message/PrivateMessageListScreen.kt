package com.ngaair.client.ui.message

import com.ngaair.client.ui.common.NgaDropdownMenu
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.message.MessageApi
import com.ngaair.client.data.message.MessageSessionPage
import com.ngaair.client.data.message.PrivateMessageSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateMessageListScreen(
    onBack: () -> Unit,
    onOpen: (mid: String, title: String) -> Unit,
    onCompose: () -> Unit,
) {
    MessageSessionListScreen(
        title = "私聊消息",
        emptyText = "暂无私信",
        allowCompose = true,
        allowLeave = true,
        loadPage = { page -> MessageApi().fetchPrivateList(page = page) },
        onBack = onBack,
        onOpen = onOpen,
        onCompose = onCompose,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemMessageListScreen(
    onBack: () -> Unit,
    onOpen: (mid: String, title: String) -> Unit,
) {
    MessageSessionListScreen(
        title = "系统消息",
        emptyText = "暂无系统消息",
        allowCompose = false,
        allowLeave = false,
        loadPage = { page -> MessageApi().fetchSystemList(page = page) },
        onBack = onBack,
        onOpen = onOpen,
        onCompose = {},
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageSessionListScreen(
    title: String,
    emptyText: String,
    allowCompose: Boolean,
    allowLeave: Boolean,
    loadPage: suspend (page: Int) -> MessageSessionPage,
    onBack: () -> Unit,
    onOpen: (mid: String, title: String) -> Unit,
    onCompose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val api = remember { MessageApi() }

    var items by remember { mutableStateOf<List<PrivateMessageSummary>>(emptyList()) }
    var page by remember { mutableStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selfUid by remember { mutableStateOf("") }
    var selfName by remember { mutableStateOf("") }
    var menuMid by remember { mutableStateOf<String?>(null) }
    var pendingLeave by remember { mutableStateOf<PrivateMessageSummary?>(null) }
    var leaving by remember { mutableStateOf(false) }

    fun reload(force: Boolean = false) {
        scope.launch {
            if (force) refreshing = true else loading = items.isEmpty()
            error = null
            try {
                val session = NgaAirApp.instance.sessionRepository.session.first()
                selfUid = session.uid
                selfName = session.userName
                val result = loadPage(1)
                items = result.items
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
                val result = loadPage(next)
                val seen = items.map { it.mid }.toHashSet()
                items = items + result.items.filter { it.mid !in seen }
                page = result.page
                hasMore = result.hasMore
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "加载失败", Toast.LENGTH_SHORT).show()
            } finally {
                loadingMore = false
            }
        }
    }

    fun confirmLeave(pm: PrivateMessageSummary) {
        if (pm.isSystem || !allowLeave) {
            Toast.makeText(context, "系统管理员消息不允许删除", Toast.LENGTH_SHORT).show()
            return
        }
        pendingLeave = pm
    }

    fun doLeave(pm: PrivateMessageSummary) {
        if (leaving) return
        scope.launch {
            leaving = true
            try {
                api.leave(pm.mid)
                items = items.filterNot { it.mid == pm.mid }
                Toast.makeText(context, "已退出对话", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "退出失败", Toast.LENGTH_SHORT).show()
            } finally {
                leaving = false
                pendingLeave = null
            }
        }
    }

    LaunchedEffect(title) { reload() }

    if (pendingLeave != null) {
        AlertDialog(
            onDismissRequest = { if (!leaving) pendingLeave = null },
            title = { Text("退出对话") },
            text = { Text("确定退出此对话吗？退出后列表中将不再显示。") },
            confirmButton = {
                TextButton(
                    onClick = { pendingLeave?.let { doLeave(it) } },
                    enabled = !leaving,
                ) { Text("退出") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingLeave = null },
                    enabled = !leaving,
                ) { Text("取消") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        floatingActionButton = {
            if (allowCompose) {
                FloatingActionButton(
                    onClick = onCompose,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "新建私信")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { reload(force = true) },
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

                error != null && items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { reload() }) { Text("重试") }
                    }
                }

                items.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = emptyText,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = if (allowCompose) 88.dp else 24.dp),
                    ) {
                        items(items, key = { it.mid }) { pm ->
                            val peer = pm.rowTitle(selfUid, selfName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpen(pm.mid, peer) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = peer,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            fontWeight = if (pm.unread) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Medium
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (pm.unread) {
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
                                        text = pm.subject,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground.copy(
                                            alpha = 0.65f,
                                        ),
                                        fontWeight = if (pm.unread) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Normal
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = pm.rowTime(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground.copy(
                                            alpha = 0.45f,
                                        ),
                                    )
                                }
                                if (allowLeave) {
                                    Box {
                                        IconButton(onClick = { menuMid = pm.mid }) {
                                            Icon(
                                                Icons.Filled.MoreVert,
                                                contentDescription = "更多",
                                            )
                                        }
                                        NgaDropdownMenu(
                                            expanded = menuMid == pm.mid,
                                            onDismissRequest = { menuMid = null },
                                        ) {
                                            NgaDropdownMenuItem(
                                                text = { Text("退出对话") },
                                                onClick = {
                                                    menuMid = null
                                                    confirmLeave(pm)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                thickness = NgaDimens.hairline,
                                color = MaterialTheme.ngaExtra.separator,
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
