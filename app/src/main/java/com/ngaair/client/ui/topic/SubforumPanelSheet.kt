package com.ngaair.client.ui.topic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ngaair.client.data.forum.Forum
import com.ngaair.client.data.topic.SubforumItem
import com.ngaair.client.ui.common.NgaActionSheet
import com.ngaair.client.ui.common.ngaFilledFieldColors
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

/**
 * 子版块 / 合集：底部弹出菜单（与社区「分类显示」同套路），限制高度，不当整页。
 * 筛选默认隐藏，点标题栏关闭左侧的搜索图标再展开。
 */
@Composable
fun SubforumPanelSheet(
    items: List<SubforumItem>,
    parentIsForum: Boolean,
    loggedIn: Boolean,
    onDismiss: () -> Unit,
    onOpen: (Forum) -> Unit,
    onToggleShown: (SubforumItem, Boolean) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    val filtered = remember(items, query) {
        val q = query.trim()
        if (q.isEmpty()) items else items.filter { it.name.contains(q, ignoreCase = true) }
    }
    val subforums = remember(filtered) { filtered.filterNot { it.isCollection } }
    val collections = remember(filtered) { filtered.filter { it.isCollection } }

    NgaActionSheet(
        onDismissRequest = onDismiss,
        title = "子版块 / 合集",
        showClose = true,
        headerActions = {
            IconButton(
                onClick = {
                    if (searchOpen) {
                        searchOpen = false
                        query = ""
                    } else {
                        searchOpen = true
                    }
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = if (searchOpen) "收起筛选" else "筛选",
                    // 展开时用主题色，避免再摆一个 × 和「关闭」抢位
                    tint = if (searchOpen) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        },
    ) {
        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("筛选子版块") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = NgaCardShape,
                colors = ngaFilledFieldColors(),
            )
        }
        when {
            items.isEmpty() -> {
                HintText("暂无子版块或合集")
            }
            filtered.isEmpty() -> {
                HintText("没有匹配的子版块")
            }
            else -> {
                // 分组小标题不要：行尾已有「子版块/合集」标签
                subforums.forEach { item ->
                    SubforumRow(
                        item = item,
                        switchEnabled = parentIsForum && loggedIn && item.filterable,
                        showSwitch = parentIsForum && item.filterable,
                        onOpen = {
                            onDismiss()
                            onOpen(item.forum)
                        },
                        onToggle = { shown -> onToggleShown(item, shown) },
                    )
                }
                collections.forEach { item ->
                    SubforumRow(
                        item = item,
                        switchEnabled = false,
                        showSwitch = false,
                        onOpen = {
                            onDismiss()
                            onOpen(item.forum)
                        },
                        onToggle = {},
                    )
                }
                val hint = when {
                    !loggedIn && parentIsForum && subforums.any { it.filterable } ->
                        "登录后可设置本版显示哪些子版帖"
                    parentIsForum && subforums.any { it.filterable } ->
                        "开关控制本版是否显示该子板块的帖子"
                    else -> null
                }
                if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.ngaExtra.secondaryLabel,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.ngaExtra.secondaryLabel,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
    )
}

@Composable
private fun SubforumRow(
    item: SubforumItem,
    switchEnabled: Boolean,
    showSwitch: Boolean,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KindTag(isCollection = item.isCollection)
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (item.forum.info.isNotBlank() && !item.isCollection) {
                    Text(
                        text = item.forum.info,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.ngaExtra.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (showSwitch) {
                Switch(
                    checked = item.selected,
                    onCheckedChange = onToggle,
                    enabled = switchEnabled,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        HorizontalDivider(
            thickness = NgaDimens.hairline,
            color = MaterialTheme.ngaExtra.separator,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun KindTag(isCollection: Boolean) {
    // 护眼低饱和：子版块偏青灰，合集偏暖杏；深浅色各一套
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fg: Color
    val bg: Color
    if (isCollection) {
        fg = if (dark) Color(0xFFD2B48C) else Color(0xFF7A5C2E)
        bg = if (dark) Color(0xFFD2B48C).copy(alpha = 0.16f) else Color(0xFFE8D4A8).copy(alpha = 0.55f)
    } else {
        fg = if (dark) Color(0xFF9BB8C4) else Color(0xFF3F6575)
        bg = if (dark) Color(0xFF9BB8C4).copy(alpha = 0.16f) else Color(0xFFC5D9E3).copy(alpha = 0.55f)
    }
    Text(
        text = if (isCollection) "合集" else "子版块",
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        modifier = Modifier
            .background(color = bg, shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
