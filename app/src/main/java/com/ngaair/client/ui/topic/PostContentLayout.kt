package com.ngaair.client.ui.topic

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 正文块版式单点（固定要求 §1.10）。
 * 缩进 / 间距 / 行高因子只改这里，禁止在各 Composable 再抄魔法数。
 */
object PostContentLayout {
    /** 正文行高 = 正文字号 × 此因子（与空行占位一致）。配合 PerLine：大字行可再撑开。 */
    const val bodyLineHeightFactor: Float = 1.4f

    val listIndent: Dp = 12.dp
    val quotePadV: Dp = 4.dp
    val quotePadInner: Dp = 12.dp
    val codePadH: Dp = 8.dp
    val codePadV: Dp = 6.dp
    val blockMediaPadV: Dp = 4.dp
    val headlinePadTop: Dp = 6.dp
    val headlinePadBottom: Dp = 4.dp
    val dividerPadV: Dp = 2.dp
    val mediaChipPadH: Dp = 10.dp
    val mediaChipPadV: Dp = 8.dp

    const val codeFontSp: Float = 14f
    const val codeLineSp: Float = 18f

    /** 表格单元格相对正文字号。 */
    const val tableFontScaleFactor: Float = 0.8f
}
