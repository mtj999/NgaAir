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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.user.BlocklistApi
import com.ngaair.client.ui.common.InitialLoadingPane
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlocklistScreen(
    onBack: () -> Unit,
    onOpenUser: (uid: String, name: String) -> Unit,
) {
    val api = remember { BlocklistApi() }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var users by remember { mutableStateOf<List<BlocklistApi.BlockedUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyUid by remember { mutableStateOf<String?>(null) }
    var selfUid by remember { mutableStateOf("") }

    fun reload(force: Boolean = false) {
        scope.launch {
            if (force) refreshing = true else loading = users.isEmpty()
            error = null
            try {
                NgaAirApp.instance.awaitSessionReady()
                val session = NgaAirApp.instance.sessionRepository.session.first()
                selfUid = session.uid
                if (!session.isLoggedIn || session.uid.isBlank()) {
                    users = emptyList()
                    error = "请先登录"
                    return@launch
                }
                val cfg = api.fetch(session.uid)
                users = cfg.users
                NgaAirApp.instance.blocklistStore.replaceAll(cfg.users.map { it.uid }.toSet())
            } catch (e: Exception) {
                error = e.message ?: "加载失败"
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    fun removeUser(user: BlocklistApi.BlockedUser) {
        val uid = selfUid
        if (uid.isBlank() || user.uid.isBlank()) return
        scope.launch {
            busyUid = user.uid
            try {
                api.removeUser(uid, user.uid)
                NgaAirApp.instance.blocklistStore.remove(user.uid)
                users = users.filterNot { it.uid == user.uid }
                snackbar.showSnackbar("已移除屏蔽")
            } catch (e: Exception) {
                snackbar.showSnackbar(e.message ?: "移除失败")
            } finally {
                busyUid = null
            }
        }
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("黑名单") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            loading && users.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(padding)) {
                    InitialLoadingPane(onRefresh = { reload() })
                }
            }
            error != null && users.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error.orEmpty(), color = MaterialTheme.ngaExtra.meta)
                        TextButton(onClick = { reload() }) { Text("重试") }
                    }
                }
            }
            else -> {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { reload(force = true) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    if (users.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("暂无屏蔽用户", color = MaterialTheme.ngaExtra.meta)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(users, key = { it.uid }) { user ->
                                BlocklistRow(
                                    user = user,
                                    busy = busyUid == user.uid,
                                    onClick = { onOpenUser(user.uid, user.name) },
                                    onRemove = { removeUser(user) },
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
private fun BlocklistRow(
    user: BlocklistApi.BlockedUser,
    busy: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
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
        TextButton(onClick = onRemove, enabled = !busy) {
            Text("移除")
        }
    }
}
