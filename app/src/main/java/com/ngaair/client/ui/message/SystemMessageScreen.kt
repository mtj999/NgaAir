package com.ngaair.client.ui.message

import androidx.compose.runtime.Composable

/** 系统短消息列表（与私聊同源 list，按 isSystem 过滤）。 */
@Composable
fun SystemMessageScreen(
    onBack: () -> Unit,
    onOpen: (mid: String, title: String) -> Unit,
) {
    SystemMessageListScreen(onBack = onBack, onOpen = onOpen)
}
