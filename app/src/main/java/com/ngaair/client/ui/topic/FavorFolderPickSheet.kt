package com.ngaair.client.ui.topic

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ngaair.client.data.topic.TopicFavorApi
import com.ngaair.client.data.topic.TopicFavorFolder
import com.ngaair.client.ui.common.NgaActionSheet
import com.ngaair.client.ui.common.NgaActionSheetDivider
import com.ngaair.client.ui.common.NgaActionSheetItem
import com.ngaair.client.ui.theme.ngaExtra
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.launch

/** 「收藏到」：选收藏夹；可新建。 */
@Composable
fun FavorFolderPickSheet(
    onDismiss: () -> Unit,
    onPicked: (folderId: String, folderName: String) -> Unit,
    api: TopicFavorApi = remember { TopicFavorApi() },
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var folders by remember { mutableStateOf<List<TopicFavorFolder>>(emptyList()) }
    var showCreate by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            loading = true
            error = null
            try {
                folders = api.listFolders()
            } catch (e: Exception) {
                error = e.message ?: "加载收藏夹失败"
                folders = listOf(TopicFavorFolder(id = "", name = "默认收藏夹", isDefault = true))
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { reload() }

    NgaActionSheet(
        onDismissRequest = onDismiss,
        title = "收藏到",
        showClose = true,
    ) {
        when {
            loading -> {
                Text(
                    text = "加载中…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.ngaExtra.secondaryLabel,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
            else -> {
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                folders.forEach { folder ->
                    NgaActionSheetItem(
                        label = folder.name,
                        onClick = {
                            onDismiss()
                            onPicked(folder.id, folder.name)
                        },
                    )
                }
                NgaActionSheetDivider()
                NgaActionSheetItem(
                    label = "新建收藏夹…",
                    onClick = { showCreate = true },
                )
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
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
                    onClick = {
                        val n = name.trim()
                        showCreate = false
                        scope.launch {
                            try {
                                val id = api.createFolder(n)
                                onDismiss()
                                onPicked(id, n)
                            } catch (e: Exception) {
                                error = e.message ?: "创建失败"
                                reload()
                            }
                        }
                    },
                ) {
                    Text("创建并收藏")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("取消") }
            },
        )
    }
}
