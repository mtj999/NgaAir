package com.ngaair.client.ui.topic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ngaair.client.data.topic.GiftApi
import com.ngaair.client.data.topic.GiftItem
import com.ngaair.client.ui.common.rememberSizedImageRequest
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftSheet(
    tid: String,
    pid: String,
    toUid: String,
    toUserName: String,
    onDismiss: () -> Unit,
    onSent: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val api = remember { GiftApi() }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var gifts by remember { mutableStateOf<List<GiftItem>>(emptyList()) }
    var pending by remember { mutableStateOf<GiftItem?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        error = null
        try {
            gifts = api.listGifts()
            if (gifts.isEmpty()) error = "暂无可用礼物"
        } catch (e: Exception) {
            error = e.message ?: "加载礼物失败"
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = {},
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "送礼给 ${toUserName.ifBlank { "UID$toUid" }}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(12.dp))
            when {
                loading -> {
                    CircularProgressIndicator(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(24.dp),
                    )
                }
                error != null && gifts.isEmpty() -> {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentPadding = PaddingValues(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(gifts, key = { it.id }) { gift ->
                            GiftCell(gift = gift, enabled = !sending) {
                                pending = gift
                            }
                        }
                    }
                    error?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }

    pending?.let { gift ->
        val currency = if (gift.currencyType == 1) "铜币" else "N币"
        AlertDialog(
            onDismissRequest = { if (!sending) pending = null },
            title = { Text("确认送礼") },
            text = {
                Text("向 ${toUserName.ifBlank { toUid }} 赠送「${gift.name}」？\n价格：${gift.price}$currency")
            },
            confirmButton = {
                TextButton(
                    enabled = !sending,
                    onClick = {
                        scope.launch {
                            sending = true
                            error = null
                            try {
                                api.send(
                                    tid = tid,
                                    pid = pid,
                                    giftId = gift.id,
                                    toUid = toUid,
                                    toUserName = toUserName,
                                )
                                pending = null
                                onSent("已送出「${gift.name}」")
                            } catch (e: Exception) {
                                error = e.message ?: "送礼失败"
                                pending = null
                            } finally {
                                sending = false
                            }
                        }
                    },
                ) {
                    Text(if (sending) "发送中…" else "确认")
                }
            },
            dismissButton = {
                TextButton(enabled = !sending, onClick = { pending = null }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun GiftCell(
    gift: GiftItem,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(4.dp),
    ) {
        if (gift.icon.isNotBlank()) {
            val iconUrl = when {
                gift.icon.startsWith("http") -> gift.icon
                else -> "https://img4.nga.cn/ngabbs/items/${gift.icon.trimStart('/')}"
            }
            AsyncImage(
                model = rememberSizedImageRequest(iconUrl, 40.dp, maxPx = 160),
                contentDescription = gift.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(40.dp),
            )
        } else {
            Text(
                text = "礼",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = gift.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val currency = if (gift.currencyType == 1) "铜" else "N"
        Text(
            text = "${gift.price}$currency",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        )
    }
}
