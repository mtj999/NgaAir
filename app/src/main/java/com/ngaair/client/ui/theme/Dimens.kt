package com.ngaair.client.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** 间距 / 圆角：卡片边距刻意紧于苹果 Settings（约 8dp）。 */
object NgaDimens {
    val screenCardInset = 8.dp
    /** 翻页底栏：屏左→刷新、回帖→屏右，各 38dp；页码单独居中。 */
    val pageJumpBarEdgeInset = 38.dp
    /** 翻页底栏 ‹ › 图标（默认 Icon 24，略放大）。 */
    val pageJumpBarChevronSize = 30.dp
    val cardRadius = 10.dp
    val cardStroke = 1.dp
    /** 社区版块图标外卡片内边距。 */
    val forumIconCardPadding = 6.dp
    val groupRowMinHeight = 44.dp
    val sectionGap = 20.dp
    val hairline = 0.5.dp
}

val NgaCardShape = RoundedCornerShape(NgaDimens.cardRadius)
