package com.ngaair.client.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

enum class PageJumpBarStyle {
    /** 列表：左刷新，页码居中，右无 */
    TOPIC_LIST,
    /** 帖内：左刷新，页码居中，右回帖 */
    TOPIC_DETAIL,
}

private enum class JumpMode {
    PAGE,
    FLOOR,
}

@Composable
fun PageJumpBar(
    page: Int,
    totalPages: Int,
    style: PageJumpBarStyle,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJump: (Int) -> Unit,
    onRefresh: () -> Unit,
    onReply: (() -> Unit)? = null,
    replyEnabled: Boolean = true,
    onReplyDisabled: (() -> Unit)? = null,
    enabled: Boolean = true,
    /** 帖内：按楼层号跳转；列表不传则仅支持页码。 */
    onJumpFloor: ((Int) -> Unit)? = null,
    pageSize: Int = 20,
    /** 最大楼层号（含 0 楼）；未知则 null，不瞎编。 */
    maxLou: Int? = null,
    modifier: Modifier = Modifier,
) {
    var showJump by remember { mutableStateOf(false) }
    val total = totalPages.coerceAtLeast(1)
    val cur = page.coerceIn(1, total)
    val canPrev = enabled && cur > 1
    val canNext = enabled && cur < total
    val canReply = enabled && onReply != null && replyEnabled
    val showReply = style == PageJumpBarStyle.TOPIC_DETAIL && onReply != null
    val allowFloor = onJumpFloor != null

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.ngaExtra.barSurface,
        tonalElevation = 2.dp,
    ) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NgaDimens.pageJumpBarEdgeInset),
            ) {
                IconButton(
                    onClick = onRefresh,
                    // 加载中也允许点：上层应 cancel 当前请求再拉
                    enabled = true,
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrev, enabled = canPrev) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "上一页",
                            modifier = Modifier.size(NgaDimens.pageJumpBarChevronSize),
                        )
                    }
                    Text(
                        text = "$cur/$total",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.ngaExtra.meta
                        },
                        modifier = Modifier
                            .clickable(enabled = enabled) { showJump = true }
                            .padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = onNext, enabled = canNext) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "下一页",
                            modifier = Modifier.size(NgaDimens.pageJumpBarChevronSize),
                        )
                    }
                }
                if (showReply) {
                    IconButton(
                        onClick = {
                            if (canReply) onReply?.invoke() else onReplyDisabled?.invoke()
                        },
                        enabled = enabled && (replyEnabled || onReplyDisabled != null),
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = if (replyEnabled) "回帖" else "已锁帖",
                            tint = if (canReply) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.ngaExtra.meta
                            },
                        )
                    }
                }
            }
        }
    }

    if (showJump) {
        JumpTargetSheet(
            currentPage = cur,
            totalPages = total,
            pageSize = pageSize.coerceAtLeast(1),
            allowFloorJump = allowFloor,
            maxLou = maxLou,
            onDismiss = { showJump = false },
            onConfirmPage = { target ->
                showJump = false
                onJump(target)
            },
            onConfirmFloor = { lou ->
                showJump = false
                onJumpFloor?.invoke(lou)
            },
        )
    }
}

@Composable
fun JumpTargetSheet(
    currentPage: Int,
    totalPages: Int,
    pageSize: Int,
    allowFloorJump: Boolean,
    onDismiss: () -> Unit,
    onConfirmPage: (Int) -> Unit,
    onConfirmFloor: (Int) -> Unit,
    maxLou: Int? = null,
) {
    val maxPage = totalPages.coerceAtLeast(1)
    var mode by remember {
        mutableStateOf(JumpMode.PAGE)
    }
    val initial = when (mode) {
        JumpMode.PAGE -> currentPage.coerceIn(1, maxPage).toString()
        JumpMode.FLOOR -> {
            val base = ((currentPage - 1) * pageSize).coerceAtLeast(0)
            base.toString()
        }
    }
    var input by remember(mode) {
        mutableStateOf(
            TextFieldValue(
                text = initial,
                selection = TextRange(0, initial.length),
            ),
        )
    }
    val focusRequester = remember { FocusRequester() }
    val knownMaxLou = maxLou?.takeIf { it >= 0 }

    fun submit() {
        val n = input.text.toIntOrNull() ?: return
        when (mode) {
            JumpMode.PAGE -> onConfirmPage(n.coerceIn(1, maxPage))
            JumpMode.FLOOR -> {
                val lou = if (knownMaxLou != null) n.coerceIn(0, knownMaxLou) else n.coerceAtLeast(0)
                onConfirmFloor(lou)
            }
        }
    }

    LaunchedEffect(mode) {
        focusRequester.requestFocus()
    }

    NgaActionSheet(
        onDismissRequest = onDismiss,
        title = "阅读导航",
        showClose = true,
    ) {
        Text(
            text = buildString {
                append("当前第 $currentPage / $maxPage 页")
                if (knownMaxLou != null) append(" · 共 $knownMaxLou 楼")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.ngaExtra.secondaryLabel,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        if (allowFloorJump) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = mode == JumpMode.PAGE,
                    onClick = { mode = JumpMode.PAGE },
                    label = { Text("页码") },
                    modifier = Modifier.padding(end = 8.dp),
                )
                FilterChip(
                    selected = mode == JumpMode.FLOOR,
                    onClick = { mode = JumpMode.FLOOR },
                    label = { Text("楼层") },
                )
                if (knownMaxLou != null) {
                    Spacer(Modifier.weight(1f))
                    FilterChip(
                        selected = false,
                        onClick = { onConfirmFloor(knownMaxLou) },
                        label = { Text("最后一楼") },
                    )
                }
            }
        }
        Text(
            text = when (mode) {
                JumpMode.PAGE -> "输入页码（1–$maxPage）"
                JumpMode.FLOOR -> if (knownMaxLou != null) {
                    "楼层（0–$knownMaxLou，0 为主楼）"
                } else {
                    "输入楼层号（#），将跳到所在页"
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.ngaExtra.secondaryLabel,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { v ->
                    val digits = v.text.filter { it.isDigit() }.take(8)
                    input = v.copy(text = digits)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                shape = NgaCardShape,
            )
            Spacer(Modifier.size(8.dp))
            TextButton(onClick = { submit() }) {
                Text("跳转", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
