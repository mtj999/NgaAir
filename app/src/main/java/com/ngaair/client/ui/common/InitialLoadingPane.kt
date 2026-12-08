package com.ngaair.client.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** 首进加载：延迟出圈，避免闪一下；可点刷新取消重拉。 */
@Composable
fun InitialLoadingPane(
    onRefresh: () -> Unit,
    delayMs: Long = 250L,
) {
    var showChrome by remember { mutableStateOf(delayMs <= 0L) }
    LaunchedEffect(delayMs) {
        if (delayMs <= 0L) {
            showChrome = true
            return@LaunchedEffect
        }
        showChrome = false
        delay(delayMs)
        showChrome = true
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (showChrome) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onRefresh) {
                    Text("刷新")
                }
            }
        }
    }
}
