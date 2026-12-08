package com.ngaair.client.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 主界面栏高度：对齐常见客户端 / 官方系（顶栏约 actionBar 48，底栏 Material2 系 56），
 * 避免 Material3 默认顶栏 64、底栏 80 显得过高。
 */
object NgaBars {
    val TopBarHeight = 48.dp
    val BottomBarHeight = 56.dp
}
