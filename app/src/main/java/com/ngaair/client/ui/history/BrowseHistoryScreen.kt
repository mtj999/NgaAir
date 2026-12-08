package com.ngaair.client.ui.history

import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.ngaClickable

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.history.BrowseHistoryItem
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.topic.buildTopicMetaLine
import com.ngaair.client.ui.topic.splitTopicTitleTags
import com.ngaair.client.ui.util.displayAuthorName
import com.ngaair.client.ui.util.formatTopicTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseHistoryScreen(
    onBack: () -> Unit,
    onOpenTopic: (tid: String, title: String) -> Unit,
) {
    val items by NgaAirApp.instance.browseHistoryStore.items
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空浏览历史") },
            text = { Text("确定清空全部浏览记录吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        scope.launch { NgaAirApp.instance.browseHistoryStore.clear() }
                    },
                ) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("浏览历史") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { confirmClear = true },
                        enabled = items.isNotEmpty(),
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "清空")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text("暂无浏览记录", color = MaterialTheme.ngaExtra.meta)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(vertical = 0.dp),
            ) {
                items(items, key = { it.tid }) { item ->
                    HistoryRow(item = item, onClick = { onOpenTopic(item.tid, item.title) })
                    HorizontalDivider(
                        thickness = NgaDimens.hairline,
                        color = MaterialTheme.ngaExtra.separator,
                    )
                }
            }
        }
    }
}

/**
 * 对齐帖子列表已展示的信息：版块+#标签 / 标题 / 时间+用户名。
 * 不显示回复数、缩略图；数据全本地。
 */
@Composable
private fun HistoryRow(item: BrowseHistoryItem, onClick: () -> Unit) {
    val extra = MaterialTheme.ngaExtra
    val metaMute = extra.secondaryLabel.copy(alpha = 0.5f)
    val titleParts = splitTopicTitleTags(item.title)
    val displayTitle = titleParts.body.ifBlank { item.title }
    val metaLine = buildTopicMetaLine(
        forumName = item.forumName,
        tags = titleParts.tags,
    )
    val titleStyle = MaterialTheme.typography.titleMedium
    val metaStyle = MaterialTheme.typography.labelMedium
    val time = formatTopicTime(item.visitedAt / 1000L)
    // 旧记录无作者字段则空着，不占位
    val author = if (item.authorName.isBlank()) {
        ""
    } else {
        displayAuthorName(item.authorName)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .ngaClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (metaLine.isNotEmpty()) {
            Text(
                text = metaLine,
                style = metaStyle,
                color = metaMute,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = displayTitle,
            style = titleStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = time.ifBlank { "—" },
                style = metaStyle,
                color = metaMute,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (author.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = author,
                    style = metaStyle,
                    color = metaMute,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
