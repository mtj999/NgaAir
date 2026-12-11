package com.ngaair.client.ui.theme

import androidx.compose.ui.graphics.Color

/** Seed / brand — change here (and Theme) to retint the whole app later. */
val BrandSeed = Color(0xFF2F6F8F)
val BrandOnSeed = Color(0xFFFFFFFF)
val BrandSeedDark = Color(0xFF7EB6D4)
val BrandOnSeedDark = Color(0xFF00344A)

/**
 * 浅色分层（按作者取样）：
 * - 页底 background / 内容 surface：纯白
 * - 顶栏/底栏 barSurface、卡片 cardFill：#F5F5F7
 */
val LightBackground = Color(0xFFFFFFFF)
val LightGroupedBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFFFFFFF)
val LightBarSurface = Color(0xFFF5F5F7)
val LightCardFill = Color(0xFFF5F5F7)
/** 弹出菜单浅灰底（区别于纯白 surface）。 */
val LightMenuFill = Color(0xFFEEEEF0)
/** 私信：自己发出的气泡。 */
val LightBubbleMine = Color(0xFFD6EAF5)
/** 私信：对方/系统收到的气泡。 */
val LightBubblePeer = Color(0xFFF0F0F2)
val LightSurfaceVariant = Color(0xFFEEEEF0)
val LightOnSurface = Color(0xFF1C1C1E)
val LightOutline = Color(0xFFC6C6C8)
val LightSecondaryLabel = Color(0x993C3C43)
val LightTertiaryLabel = Color(0x4D3C3C43)
val LightSeparator = Color(0x4A3C3C43)
val LightMeta = LightSecondaryLabel

/** 论坛原始黄（经典米黄阅读底）。 */
val ForumBackground = Color(0xFFF2EBD1)
val ForumGroupedBackground = Color(0xFFF2EBD1)
val ForumSurface = Color(0xFFFEF9E6)
val ForumBarSurface = Color(0xFFEDE6C8)
val ForumCardFill = Color(0xFFEDE6C8)
val ForumMenuFill = Color(0xFFE6DCC0)
val ForumBubbleMine = Color(0xFFD4E4CE)
val ForumBubblePeer = Color(0xFFE8E0C4)
val ForumSurfaceVariant = Color(0xFFE6DCC0)
val ForumOnSurface = Color(0xFF1C1C1E)
val ForumOutline = Color(0xFFD4C9A8)
val ForumSecondaryLabel = Color(0x993C3C43)
val ForumTertiaryLabel = Color(0x4D3C3C43)
val ForumSeparator = Color(0x523C3C43)
val ForumMeta = Color(0xFF9A9588)

/** 深色：黑底 + elevated 卡。 */
val DarkBackground = Color(0xFF000000)
val DarkGroupedBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF1C1C1E)
val DarkBarSurface = Color(0xFF1C1C1E)
val DarkCardFill = Color(0xFF2C2C2E)
val DarkMenuFill = Color(0xFF2C2C2E)
val DarkBubbleMine = Color(0xFF1A3A4A)
val DarkBubblePeer = Color(0xFF2C2C2E)
val DarkSurfaceVariant = Color(0xFF2C2C2E)
val DarkOnSurface = Color(0xFFF5F5F7)
val DarkOutline = Color(0xFF38383A)
val DarkSecondaryLabel = Color(0x99EBEBF5)
val DarkTertiaryLabel = Color(0x4DEBEBF5)
val DarkSeparator = Color(0xA6545458)
val DarkMeta = DarkSecondaryLabel

/** 帖子标题站点色（与官方色值对齐）。 */
val TitleRed = Color(0xFFDA2C2C)
val TitleBlue = Color(0xFF0080FF)
val TitleGreen = Color(0xFF3D9F0E)
val TitleOrange = Color(0xFFA06700)
val TitleSilver = Color(0xFFCCCCCC)

/** Material secondary / onSurfaceVariant（方案色，集中在此便于换肤）。 */
val LightSecondary = Color(0xFF4A6678)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightOnSurfaceVariant = Color(0xFF3A3A3C)
val DarkSecondary = Color(0xFFA8C0D0)
val DarkOnSecondary = Color(0xFF0F2A38)

/** 折叠块 +/- 芯片（正文 UI，非 UBB 色名）。 */
val LightCollapseChipBg = Color(0xFFE8C56A)
val LightCollapseChipOn = Color(0xFF5A4A10)
val DarkCollapseChipBg = Color(0xFFC4A04A)
val DarkCollapseChipOn = Color(0xFFFFF3C4)

/** 子版/合集标签：浅色与论坛黄共用一套；深色另套。 */
val LightSubforumCollectionFg = Color(0xFF7A5C2E)
val LightSubforumCollectionBg = Color(0xFFE8D4A8).copy(alpha = 0.55f)
val LightSubforumBoardFg = Color(0xFF3F6575)
val LightSubforumBoardBg = Color(0xFFC5D9E3).copy(alpha = 0.55f)
val DarkSubforumCollectionFg = Color(0xFFD2B48C)
val DarkSubforumCollectionBg = Color(0xFFD2B48C).copy(alpha = 0.16f)
val DarkSubforumBoardFg = Color(0xFF9BB8C4)
val DarkSubforumBoardBg = Color(0xFF9BB8C4).copy(alpha = 0.16f)
