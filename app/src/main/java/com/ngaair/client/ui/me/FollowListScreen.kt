package com.ngaair.client.ui.me

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ngaair.client.data.user.FollowApi
import com.ngaair.client.ui.common.InitialLoadingPane
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.PageJumpBar
import com.ngaair.client.ui.common.PageJumpBarStyle
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListScreen(
    mode: FollowListMode,
    onBack: () -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
    viewModel: FollowListViewModel = viewModel(
        key = "follow:${mode.name}",
        factory = FollowListViewModel.factory(mode),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val title = when (mode) {
        FollowListMode.FOLLOWING -> "我的关注"
        FollowListMode.FANS -> "我的粉丝"
    }
    val emptyText = when (mode) {
        FollowListMode.FOLLOWING -> "暂无关注"
        FollowListMode.FANS -> "暂无粉丝"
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
        bottomBar = {
            if (state.users.isNotEmpty() || state.page > 1 || state.totalPages > 1) {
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
        when {
            state.loading && state.users.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(padding)) {
                    InitialLoadingPane(onRefresh = { viewModel.refresh() })
                }
            }
            state.error != null && state.users.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    if (state.users.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emptyText, color = MaterialTheme.ngaExtra.meta)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(state.users, key = { it.uid }) { user ->
                                FollowUserRow(
                                    user = user,
                                    showUnfollow = mode == FollowListMode.FOLLOWING,
                                    busy = state.actionBusyUid == user.uid,
                                    onClick = { onOpenUser(user.uid, user.name) },
                                    onUnfollow = {
                                        viewModel.unfollow(user.uid) { _, msg ->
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

@Composable
private fun FollowUserRow(
    user: FollowApi.FollowUser,
    showUnfollow: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    onUnfollow: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = user.name.ifBlank { "用户 ${user.uid}" },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "UID ${user.uid}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.ngaExtra.meta,
            )
        }
        if (showUnfollow) {
            TextButton(onClick = onUnfollow, enabled = !busy) {
                Text("取消关注")
            }
        }
    }
}
