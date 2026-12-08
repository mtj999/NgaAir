package com.ngaair.client.ui.me

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ngaair.client.data.topic.TopicSummary
import com.ngaair.client.ui.common.InitialLoadingPane
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.PageJumpBar
import com.ngaair.client.ui.common.PageJumpBarStyle
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.util.formatTopicTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoriteTopicsScreen(
    onBack: () -> Unit,
    onOpenTopic: (tid: String, title: String) -> Unit,
    viewModel: FavoriteTopicsViewModel = viewModel(factory = FavoriteTopicsViewModel.factory()),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("收藏的主题") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreate = true }) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "新建收藏夹")
                    }
                },
            )
        },
        bottomBar = {
            if (state.topics.isNotEmpty() || state.totalPages > 1) {
                PageJumpBar(
                    page = state.page,
                    totalPages = state.totalPages,
                    style = PageJumpBarStyle.TOPIC_LIST,
                    onPrev = { viewModel.loadPage(state.page - 1) },
                    onNext = { viewModel.loadPage(state.page + 1) },
                    onJump = { viewModel.loadPage(it) },
                    onRefresh = { viewModel.refresh() },
                    enabled = !state.loading && !state.refreshing,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.folders.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    state.folders.forEach { folder ->
                        FilterChip(
                            selected = state.folderId == folder.id,
                            onClick = { viewModel.selectFolder(folder.id) },
                            label = {
                                Text(
                                    text = if (folder.topicCount > 0) {
                                        "${folder.name} (${folder.topicCount})"
                                    } else {
                                        folder.name
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
                HorizontalDivider(
                    thickness = NgaDimens.hairline,
                    color = MaterialTheme.ngaExtra.separator,
                )
            }
            when {
                state.loading && state.topics.isEmpty() -> {
                    Box(Modifier.fillMaxSize()) {
                        InitialLoadingPane(onRefresh = { viewModel.refresh() })
                    }
                }
                state.error != null && state.topics.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.error.orEmpty(), color = MaterialTheme.ngaExtra.meta)
                            TextButton(onClick = { viewModel.refresh() }) {
                                Text("重试")
                            }
                        }
                    }
                }
                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.refreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (state.topics.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("暂无收藏主题", color = MaterialTheme.ngaExtra.meta)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 0.dp),
                            ) {
                                items(state.topics, key = { "${it.listKey}#${it.tid}" }) { topic ->
                                    FavoriteTopicRow(
                                        topic = topic,
                                        busy = state.actionBusyTid == topic.tid,
                                        onClick = { onOpenTopic(topic.tid, topic.title) },
                                        onUnfavor = {
                                            viewModel.unfavor(topic.tid) { _, msg ->
                                                scope.launch { snackbar.showSnackbar(msg) }
                                            }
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
    }

    if (showCreate) {
        CreateFolderDialog(
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                viewModel.createFolder(name) { _, msg ->
                    scope.launch { snackbar.showSnackbar(msg) }
                }
            },
        )
    }
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建收藏夹") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("名称") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onConfirm(name.trim()) },
            ) {
                Text("创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun FavoriteTopicRow(
    topic: TopicSummary,
    busy: Boolean,
    onClick: () -> Unit,
    onUnfavor: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = topic.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val meta = buildString {
            if (topic.author.isNotBlank()) append(topic.author)
            val time = formatTopicTime(topic.lastPostSec.takeIf { it > 0 } ?: topic.postDateSec)
            if (time.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(time)
            }
            if (topic.replies > 0) {
                if (isNotEmpty()) append(" · ")
                append("${topic.replies} 回复")
            }
        }
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.ngaExtra.meta,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        TextButton(
            onClick = onUnfavor,
            enabled = !busy,
            modifier = Modifier.padding(top = 2.dp),
        ) {
            Text("取消收藏")
        }
    }
}
