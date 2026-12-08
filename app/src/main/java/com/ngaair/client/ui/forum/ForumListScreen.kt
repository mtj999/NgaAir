package com.ngaair.client.ui.forum

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ngaair.client.NgaAirApp
import com.ngaair.client.R
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.settings.ForumBrowseLayout
import com.ngaair.client.data.settings.ForumNavKeys
import com.ngaair.client.ui.common.NgaActionSheet
import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuDivider
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumListScreen(
    onLoginClick: () -> Unit,
    onForumClick: (Forum) -> Unit,
    onOpenSearch: () -> Unit,
    onEditFavorites: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForumListViewModel = viewModel(factory = ForumListViewModel.factory()),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = NgaAirApp.instance.settingsRepository
    val layout by settings.forumBrowseLayout
        .collectAsStateWithLifecycle(initialValue = settings.forumBrowseLayout.value)
    val enabledKeys by settings.forumNavEnabledKeys
        .collectAsStateWithLifecycle(initialValue = settings.forumNavEnabledKeys.value)
    val collapsedKeys by settings.forumNavCollapsedKeys
        .collectAsStateWithLifecycle(initialValue = settings.forumNavCollapsedKeys.value)
    val recentStore = NgaAirApp.instance.recentForumStore.items
    val recentRaw by recentStore.collectAsStateWithLifecycle(initialValue = recentStore.value)
    // 最近未开启时不 enrich，少做无用功
    val recent = remember(recentRaw, state.catalog, enabledKeys) {
        if (ForumNavKeys.RECENT !in enabledKeys) emptyList()
        else recentRaw.map { it.enrichFrom(state.catalog) }
    }
    val scope = rememberCoroutineScope()
    var layoutMenuOpen by remember { mutableStateOf(false) }
    var navSheetOpen by remember { mutableStateOf(false) }
    var confirmClearRecent by remember { mutableStateOf(false) }

    val navRows = remember(state.catalog) {
        buildList {
            add(ForumNavKeys.FAV to "我的收藏")
            add(ForumNavKeys.RECENT to "最近访问")
            state.catalog?.categories?.forEachIndexed { index, cat ->
                add(ForumNavKeys.category(index, cat.navKey) to cat.name)
            }
        }
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        modifier = modifier,
        topBar = {
            NgaTopAppBar(
                title = { Text("社区") },
                actions = {
                    IconButton(onClick = { navSheetOpen = true }) {
                        Icon(Icons.Outlined.Category, contentDescription = "分类显示")
                    }
                    Box {
                        IconButton(onClick = { layoutMenuOpen = true }) {
                            Icon(Icons.Filled.GridView, contentDescription = "菜单")
                        }
                        NgaDropdownMenu(
                            expanded = layoutMenuOpen,
                            onDismissRequest = { layoutMenuOpen = false },
                        ) {
                            NgaDropdownMenuItem(
                                text = { Text("列表") },
                                onClick = {
                                    layoutMenuOpen = false
                                    scope.launch {
                                        settings.setForumBrowseLayout(ForumBrowseLayout.LIST)
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (layout == ForumBrowseLayout.LIST) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                    }
                                },
                            )
                            NgaDropdownMenuItem(
                                text = { Text("网格") },
                                onClick = {
                                    layoutMenuOpen = false
                                    scope.launch {
                                        settings.setForumBrowseLayout(ForumBrowseLayout.GRID)
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.GridView, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (layout == ForumBrowseLayout.GRID) {
                                        Icon(Icons.Filled.Check, contentDescription = null)
                                    }
                                },
                            )
                            NgaDropdownMenuDivider()
                            NgaDropdownMenuItem(
                                text = { Text("编辑收藏") },
                                onClick = {
                                    layoutMenuOpen = false
                                    if (state.loggedIn) onEditFavorites()
                                    else viewModel.notifyNeedLoginForEdit()
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Edit, contentDescription = null)
                                },
                            )
                        }
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Filled.Search, contentDescription = "搜索")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.loading && state.catalog != null,
            onRefresh = { viewModel.refresh(force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.loading && state.catalog == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                state.error != null && state.catalog == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { viewModel.refresh(force = true) }) {
                            Text("重试")
                        }
                    }
                }

                else -> {
                    ForumHome(
                        layout = layout,
                        enabledKeys = enabledKeys,
                        collapsedKeys = collapsedKeys,
                        favorites = if (ForumNavKeys.FAV in enabledKeys) state.favorites else emptyList(),
                        recent = recent,
                        categories = state.catalog?.categories.orEmpty(),
                        favoriteKeys = state.favoriteKeys,
                        onToggleCollapse = { key, collapsed ->
                            scope.launch {
                                settings.setForumNavCollapsed(key, collapsed)
                            }
                        },
                        onForumClick = onForumClick,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onRemoveRecent = { f ->
                            scope.launch { NgaAirApp.instance.recentForumStore.remove(f.key) }
                        },
                        onClearRecent = { confirmClearRecent = true },
                        loggedIn = state.loggedIn,
                        onLoginClick = onLoginClick,
                        favorLoading = state.favorLoading,
                        favorError = state.favorError,
                        onRetryFavorites = { viewModel.refresh(force = true) },
                        actionMessage = state.actionMessage,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    if (confirmClearRecent) {
        AlertDialog(
            onDismissRequest = { confirmClearRecent = false },
            title = { Text("清空最近访问") },
            text = { Text("确定清空全部最近访问的版块吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearRecent = false
                        scope.launch { NgaAirApp.instance.recentForumStore.clear() }
                    },
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearRecent = false }) { Text("取消") }
            },
        )
    }

    if (navSheetOpen) {
        // 与全 App 底部菜单一致：Dialog 贴底瞬时显隐，无拖条、无上滑盖顶栏动画
        NgaActionSheet(
            onDismissRequest = { navSheetOpen = false },
            title = "分类显示",
        ) {
            Text(
                text = "打开后在社区页显示该分类及版块；关闭则不加载。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.ngaExtra.meta,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            navRows.forEach { (key, title) ->
                val checked = key in enabledKeys
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = checked,
                        onCheckedChange = { on ->
                            scope.launch {
                                settings.setForumNavEnabled(key, on)
                            }
                        },
                    )
                }
                HorizontalDivider(
                    thickness = NgaDimens.hairline,
                    color = MaterialTheme.ngaExtra.separator,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }
}

/**
 * 版块图标：只读本地 `files/forum_icons`；没有就占位。
 * 缺图下载由收藏同步 / 手动刷新触发预取，打开社区本身不主动打网。
 * [decodeDp] 控制 Coil 解码边长，避免原图进内存。
 */
@Composable
internal fun ForumIconImage(
    url: String,
    modifier: Modifier = Modifier,
    decodeDp: Int = 48,
) {
    val placeholder = painterResource(R.drawable.forum_icon_placeholder)
    val isGeneric = remember(url) {
        val name = url.substringAfterLast('/').substringBefore('?')
        name == "0.png" || name.isBlank()
    }
    if (isGeneric) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Image(
                painter = placeholder,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        return
    }

    val store = NgaAirApp.instance.forumIconStore
    // 预取落盘后 revision 变，重读本地，避免一直卡占位
    val revision by store.revision.collectAsStateWithLifecycle(initialValue = 0)
    val localFile = remember(url, revision) { store.localFile(url) }
    val decodePx = with(LocalDensity.current) {
        decodeDp.dp.roundToPx().coerceIn(32, 96)
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val file = localFile
        if (file != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(file)
                    .size(decodePx)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                placeholder = placeholder,
                error = placeholder,
                fallback = placeholder,
            )
        } else {
            Image(
                painter = placeholder,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
