package com.ngaair.client.ui.forum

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumIcons
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditForumFavoritesScreen(
    onBack: () -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditForumFavoritesViewModel = viewModel(factory = EditForumFavoritesViewModel.factory()),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        modifier = modifier,
        topBar = {
            NgaTopAppBar(
                title = {
                    Text(if (state.adding) "添加收藏版块" else "编辑收藏")
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.adding) viewModel.setAdding(false) else onBack()
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (!state.adding) {
                        TextButton(onClick = onBack, enabled = !state.busy) {
                            Text("完成")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            !state.loggedIn -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("登录后编辑收藏版块")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onLoginClick) { Text("去登录") }
                }
            }

            state.adding -> {
                AddFavoritesPane(
                    filter = state.addFilter,
                    onFilterChange = viewModel::setAddFilter,
                    candidates = state.catalogCandidates,
                    busy = state.busy,
                    onAdd = viewModel::add,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                )
            }

            else -> {
                EditFavoritesPane(
                    favorites = state.favorites,
                    busy = state.busy,
                    onAddClick = { viewModel.setAdding(true) },
                    onResync = viewModel::resync,
                    onMove = viewModel::move,
                    onRemove = viewModel::remove,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                )
            }
        }
    }
}

@Composable
private fun EditFavoritesPane(
    favorites: List<Forum>,
    busy: Boolean,
    onAddClick: () -> Unit,
    onResync: () -> Unit,
    onMove: (String, Int) -> Unit,
    onRemove: (Forum) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = "收藏与 NGA 同步；排序只保存在本地",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.ngaExtra.meta,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onAddClick,
                enabled = !busy,
                modifier = Modifier.weight(1f),
                shape = NgaCardShape,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("添加版块")
            }
            OutlinedButton(
                onClick = onResync,
                enabled = !busy,
                modifier = Modifier.weight(1f),
                shape = NgaCardShape,
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("同步收藏")
            }
        }
        if (favorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "还没有收藏版块，点上方「添加版块」开始。",
                    color = MaterialTheme.ngaExtra.meta,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(favorites, key = { _, f -> f.key }) { index, forum ->
                    EditFavoriteRow(
                        forum = forum,
                        canUp = index > 0,
                        canDown = index < favorites.lastIndex,
                        enabled = !busy,
                        onUp = { onMove(forum.key, -1) },
                        onDown = { onMove(forum.key, 1) },
                        onRemove = { onRemove(forum) },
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

@Composable
private fun EditFavoriteRow(
    forum: Forum,
    canUp: Boolean,
    canDown: Boolean,
    enabled: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ForumIconImage(
            url = forum.iconUrl?.takeIf { it.isNotBlank() } ?: ForumIcons.placeholderUrl(),
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = forum.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onUp, enabled = enabled && canUp) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "上移")
        }
        IconButton(onClick = onDown, enabled = enabled && canDown) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "下移")
        }
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(
                Icons.Filled.RemoveCircle,
                contentDescription = "取消收藏",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun AddFavoritesPane(
    filter: String,
    onFilterChange: (String) -> Unit,
    candidates: List<Forum>,
    busy: Boolean,
    onAdd: (Forum) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = filter,
            onValueChange = onFilterChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            placeholder = { Text("筛选版块") },
            shape = NgaCardShape,
        )
        if (candidates.isEmpty()) {
            Text(
                text = if (filter.isBlank()) "没有可添加的版块" else "没有匹配的版块",
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.ngaExtra.meta,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(candidates, key = { _, f -> f.key }) { _, forum ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ForumIconImage(
                            url = forum.iconUrl?.takeIf { it.isNotBlank() }
                                ?: ForumIcons.placeholderUrl(),
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = forum.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (forum.info.isNotBlank()) {
                                Text(
                                    text = forum.info,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.ngaExtra.meta,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        TextButton(
                            onClick = { onAdd(forum) },
                            enabled = !busy,
                        ) { Text("添加") }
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
