package com.ngaair.client.ui.forum

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.forum.ForumCategory
import com.ngaair.client.data.forum.ForumGroup
import com.ngaair.client.data.forum.ForumIcons
import com.ngaair.client.data.settings.ForumBrowseLayout
import com.ngaair.client.data.settings.ForumNavKeys
import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuDivider
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

private const val GRID_COLUMNS = 4

/** 列表 / 宫格共用：外卡片、内图标。 */
private val HomeIconCardSize = 48.dp
private val HomeIconSize = 42.dp
private val HomeIconCardPadding = (HomeIconCardSize - HomeIconSize) / 2

private data class EnabledCategoryBlock(
    val key: String,
    val name: String,
    val groups: List<ForumGroup>,
)

/**
 * 社区首页：只渲染 [enabledKeys] 开启的分区；未开启的不扁平化、不建 item、不解码图标。
 * 官方大类按本地 [ForumGroup] 子分类分段；折叠后不挂版块行。
 * [layout] 只切换列表行 / 每行 4 图标。
 */
@Composable
fun ForumHome(
    layout: ForumBrowseLayout,
    enabledKeys: Set<String>,
    collapsedKeys: Set<String>,
    favorites: List<Forum>,
    recent: List<Forum>,
    categories: List<ForumCategory>,
    favoriteKeys: Set<String>,
    onToggleCollapse: (key: String, collapsed: Boolean) -> Unit,
    onForumClick: (Forum) -> Unit,
    onToggleFavorite: (Forum) -> Unit,
    onRemoveRecent: (Forum) -> Unit,
    onClearRecent: () -> Unit,
    loggedIn: Boolean,
    onLoginClick: () -> Unit,
    favorLoading: Boolean,
    favorError: String?,
    onRetryFavorites: () -> Unit,
    actionMessage: String?,
    modifier: Modifier = Modifier,
) {
    val isGrid = layout == ForumBrowseLayout.GRID
    val showFav = ForumNavKeys.FAV in enabledKeys
    val showRecentSec = ForumNavKeys.RECENT in enabledKeys
    val favCollapsed = ForumNavKeys.FAV in collapsedKeys
    val recentCollapsed = ForumNavKeys.RECENT in collapsedKeys
    val recentKeys = remember(recent) { recent.mapTo(LinkedHashSet()) { it.key } }
    // 仅已开启大类：保留 groups，不把子分类挤扁
    val enabledCategoryBlocks = remember(categories, enabledKeys) {
        categories.mapIndexedNotNull { index, cat ->
            val key = ForumNavKeys.category(index, cat.navKey)
            if (key !in enabledKeys) return@mapIndexedNotNull null
            val groups = cat.groups.mapNotNull { g ->
                val forums = g.forums.distinctBy { it.key }
                if (forums.isEmpty()) null else ForumGroup(name = g.name, forums = forums)
            }
            EnabledCategoryBlock(key = key, name = cat.name, groups = groups)
        }
    }
    val favGridRows = remember(favorites, isGrid, showFav, favCollapsed) {
        if (showFav && isGrid && !favCollapsed) {
            favorites.distinctBy { it.key }.chunked(GRID_COLUMNS)
        } else {
            emptyList()
        }
    }
    val recentGridRows = remember(recent, isGrid, showRecentSec, recentCollapsed) {
        if (showRecentSec && isGrid && !recentCollapsed) {
            recent.distinctBy { it.key }.chunked(GRID_COLUMNS)
        } else {
            emptyList()
        }
    }

    Column(modifier.fillMaxSize()) {
        actionMessage?.let { msg ->
            Text(
                text = msg,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            if (showFav) {
                item(key = "sec_fav") {
                    SectionTitle(
                        title = "我的收藏",
                        collapsed = favCollapsed,
                        onToggleCollapse = {
                            onToggleCollapse(ForumNavKeys.FAV, !favCollapsed)
                        },
                        trailing = null,
                    )
                }
                if (!favCollapsed) {
                    when {
                        // 已有本地收藏时直接展示，勿因 loggedIn 首帧未就绪藏起来
                        !loggedIn && favorites.isEmpty() -> item(key = "sec_fav_body") {
                            TextButton(
                                onClick = onLoginClick,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            ) { Text("登录后同步收藏") }
                        }
                        favorLoading && favorites.isEmpty() -> item(key = "sec_fav_body") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        favorError != null && favorites.isEmpty() -> item(key = "sec_fav_body") {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Text(favorError, color = MaterialTheme.colorScheme.onBackground)
                                TextButton(onClick = onRetryFavorites) { Text("重试") }
                            }
                        }
                        favorites.isEmpty() -> item(key = "sec_fav_body") {
                            SectionHint("暂无收藏版块，长按版块可收藏")
                        }
                        else -> forumRows(
                            keyPrefix = "sec_fav",
                            forums = favorites,
                            isGrid = isGrid,
                            gridRows = favGridRows,
                            favoriteKeys = favoriteKeys,
                            recentKeys = recentKeys,
                            onForumClick = onForumClick,
                            onToggleFavorite = onToggleFavorite,
                            onRemoveRecent = onRemoveRecent,
                        )
                    }
                }
            }

            if (showRecentSec) {
                item(key = "sec_recent") {
                    SectionTitle(
                        title = "最近访问",
                        collapsed = recentCollapsed,
                        onToggleCollapse = {
                            onToggleCollapse(ForumNavKeys.RECENT, !recentCollapsed)
                        },
                        trailing = {
                            if (recent.isNotEmpty()) {
                                TextButton(onClick = onClearRecent) { Text("清空") }
                            }
                        },
                    )
                }
                if (!recentCollapsed) {
                    when {
                        recent.isEmpty() -> item(key = "sec_recent_body") {
                            SectionHint("暂无最近访问")
                        }
                        else -> forumRows(
                            keyPrefix = "sec_recent",
                            forums = recent,
                            isGrid = isGrid,
                            gridRows = recentGridRows,
                            favoriteKeys = favoriteKeys,
                            recentKeys = recentKeys,
                            forceInRecent = true,
                            onForumClick = onForumClick,
                            onToggleFavorite = onToggleFavorite,
                            onRemoveRecent = onRemoveRecent,
                        )
                    }
                }
            }

            enabledCategoryBlocks.forEach { block ->
                val catCollapsed = block.key in collapsedKeys
                item(key = "sec_${block.key}") {
                    SectionTitle(
                        title = block.name,
                        collapsed = catCollapsed,
                        onToggleCollapse = {
                            onToggleCollapse(block.key, !catCollapsed)
                        },
                        trailing = null,
                    )
                }
                if (catCollapsed) return@forEach
                if (block.groups.isEmpty()) {
                    item(key = "sec_${block.key}_body") {
                        SectionHint("暂无版块")
                    }
                    return@forEach
                }
                block.groups.forEachIndexed { gIndex, group ->
                    item(key = "sec_${block.key}_g${gIndex}_title") {
                        GroupTitle(title = group.name)
                    }
                    forumRows(
                        keyPrefix = "sec_${block.key}_g$gIndex",
                        forums = group.forums,
                        isGrid = isGrid,
                        gridRows = if (isGrid) {
                            group.forums.chunked(GRID_COLUMNS)
                        } else {
                            emptyList()
                        },
                        favoriteKeys = favoriteKeys,
                        recentKeys = recentKeys,
                        onForumClick = onForumClick,
                        onToggleFavorite = onToggleFavorite,
                        onRemoveRecent = onRemoveRecent,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.forumRows(
    keyPrefix: String,
    forums: List<Forum>,
    isGrid: Boolean,
    gridRows: List<List<Forum>>,
    favoriteKeys: Set<String>,
    recentKeys: Set<String>,
    forceInRecent: Boolean = false,
    onForumClick: (Forum) -> Unit,
    onToggleFavorite: (Forum) -> Unit,
    onRemoveRecent: (Forum) -> Unit,
) {
    if (isGrid) {
        // 行 key 用版块 id，不用行号：顺序变化时 LazyColumn 按身份移动，避免整行内容对不上号
        itemsIndexed(
            items = gridRows,
            key = { _, row -> "${keyPrefix}_r_${row.joinToString(",") { it.key }}" },
        ) { _, row ->
            ForumIconGridRow(
                rowForums = row,
                favoriteKeys = favoriteKeys,
                recentKeys = recentKeys,
                onForumClick = onForumClick,
                onToggleFavorite = onToggleFavorite,
                onRemoveRecent = onRemoveRecent,
            )
        }
    } else {
        items(
            items = forums,
            key = { "${keyPrefix}_${it.key}" },
        ) { forum ->
            ForumListRowItem(
                forum = forum,
                favorited = forum.key in favoriteKeys,
                inRecent = forceInRecent || forum.key in recentKeys,
                onForumClick = onForumClick,
                onToggleFavorite = onToggleFavorite,
                onRemoveRecent = onRemoveRecent,
            )
        }
    }
}

@Composable
private fun SectionTitle(
    title: String,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    trailing: @Composable (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleCollapse)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
        )
        trailing?.invoke()
        IconButton(onClick = onToggleCollapse) {
            Icon(
                imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                contentDescription = if (collapsed) "展开" else "收起",
            )
        }
    }
}

@Composable
private fun GroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

@Composable
private fun SectionHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.ngaExtra.meta,
    )
}

@Composable
private fun ForumListRowItem(
    forum: Forum,
    favorited: Boolean,
    inRecent: Boolean,
    onForumClick: (Forum) -> Unit,
    onToggleFavorite: (Forum) -> Unit,
    onRemoveRecent: (Forum) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp)) {
        ForumHomeRow(
            forum = forum,
            favorited = favorited,
            inRecent = inRecent,
            onClick = { onForumClick(forum) },
            onToggleFavorite = { onToggleFavorite(forum) },
            onRemoveRecent = { onRemoveRecent(forum) },
        )
        HorizontalDivider(
            thickness = NgaDimens.hairline,
            color = MaterialTheme.ngaExtra.separator,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumHomeRow(
    forum: Forum,
    favorited: Boolean,
    inRecent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRemoveRecent: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuOpen = true },
                )
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ForumIconCard {
                ForumIconImage(
                    url = forum.iconUrl?.takeIf { it.isNotBlank() } ?: ForumIcons.placeholderUrl(),
                    modifier = Modifier.size(HomeIconSize),
                    decodeDp = HomeIconSize.value.toInt(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = forum.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (forum.info.isNotBlank()) {
                    Text(
                        text = forum.info,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        ForumItemMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            favorited = favorited,
            inRecent = inRecent,
            onToggleFavorite = {
                menuOpen = false
                onToggleFavorite()
            },
            onRemoveRecent = {
                menuOpen = false
                onRemoveRecent()
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForumIconGridRow(
    rowForums: List<Forum>,
    favoriteKeys: Set<String>,
    recentKeys: Set<String>,
    onForumClick: (Forum) -> Unit,
    onToggleFavorite: (Forum) -> Unit,
    onRemoveRecent: (Forum) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rowForums.forEach { forum ->
            var menuOpen by remember(forum.key) { mutableStateOf(false) }
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onForumClick(forum) },
                            onLongClick = { menuOpen = true },
                        )
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ForumIconCard {
                        ForumIconImage(
                            url = forum.iconUrl?.takeIf { it.isNotBlank() }
                                ?: ForumIcons.placeholderUrl(),
                            modifier = Modifier.size(HomeIconSize),
                            decodeDp = HomeIconSize.value.toInt(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = forum.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                ForumItemMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    favorited = forum.key in favoriteKeys,
                    inRecent = forum.key in recentKeys,
                    onToggleFavorite = {
                        menuOpen = false
                        onToggleFavorite(forum)
                    },
                    onRemoveRecent = {
                        menuOpen = false
                        onRemoveRecent(forum)
                    },
                )
            }
        }
        repeat(GRID_COLUMNS - rowForums.size) {
            Spacer(Modifier.weight(1f))
        }
    }
}

/** 版块图标底：主题色圆角面；列表/宫格同为 [HomeIconCardSize]。 */
@Composable
private fun ForumIconCard(
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.size(HomeIconCardSize),
        shape = NgaCardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(HomeIconCardPadding),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
internal fun ForumItemMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    favorited: Boolean,
    inRecent: Boolean = false,
    onToggleFavorite: () -> Unit,
    onRemoveRecent: () -> Unit = {},
) {
    NgaDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        NgaDropdownMenuItem(
            text = { Text(if (favorited) "取消收藏" else "收藏版块") },
            onClick = onToggleFavorite,
            leadingIcon = {
                Icon(
                    imageVector = if (favorited) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = null,
                )
            },
        )
        if (inRecent) {
            NgaDropdownMenuDivider()
            NgaDropdownMenuItem(
                text = { Text("从最近访问中移除") },
                onClick = onRemoveRecent,
                leadingIcon = {
                    Icon(Icons.Outlined.History, contentDescription = null)
                },
            )
        }
    }
}
