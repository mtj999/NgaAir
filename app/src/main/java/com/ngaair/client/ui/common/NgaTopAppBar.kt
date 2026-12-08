package com.ngaair.client.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ngaair.client.ui.theme.NgaBars
import com.ngaair.client.ui.theme.ngaExtra

/**
 * 全软件统一顶栏：状态栏 insets + 固定 [NgaBars.TopBarHeight]。
 * 不用 Material3 TopAppBar（默认 64dp，且会按标题/触控区 max 撑高）。
 */
@Composable
fun NgaTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val bg = MaterialTheme.ngaExtra.barSurface
    val fg = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides fg,
            // 压到栏高以内，避免 IconButton 48dp 最小触控把行撑破
            LocalMinimumInteractiveComponentSize provides 40.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(NgaBars.TopBarHeight)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navigationIcon()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                        title()
                    }
                }
                actions()
            }
        }
    }
}

/** 顶栏已自行吃 statusBars，Scaffold 不再垫一层系统栏。 */
val NgaScaffoldContentWindowInsets: WindowInsets = WindowInsets(0, 0, 0, 0)
