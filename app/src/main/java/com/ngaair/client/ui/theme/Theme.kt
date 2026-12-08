package com.ngaair.client.ui.theme

import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ngaair.client.data.settings.ThemeMode

@Immutable
data class NgaExtraColors(
    /** 列表 meta 等；等同 secondaryLabel，保留旧名少改调用处。 */
    val meta: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    /** 设置/我的等分组页底。 */
    val groupedBackground: Color,
    /** 顶栏 / 底栏 / 翻页栏。 */
    val barSurface: Color,
    /** 圆角卡片 / 引用块填色（浅色 #F5F5F7）。 */
    val cardFill: Color,
    /** 弹出菜单浅灰底。 */
    val menuFill: Color,
    /** 私信自己发出。 */
    val bubbleMine: Color,
    /** 私信对方/系统。 */
    val bubblePeer: Color,
    val titleRed: Color,
    val titleBlue: Color,
    val titleGreen: Color,
    val titleOrange: Color,
    val titleSilver: Color,
)

private val LightExtra = NgaExtraColors(
    meta = LightMeta,
    secondaryLabel = LightSecondaryLabel,
    tertiaryLabel = LightTertiaryLabel,
    separator = LightSeparator,
    groupedBackground = LightGroupedBackground,
    barSurface = LightBarSurface,
    cardFill = LightCardFill,
    menuFill = LightMenuFill,
    bubbleMine = LightBubbleMine,
    bubblePeer = LightBubblePeer,
    titleRed = TitleRed,
    titleBlue = TitleBlue,
    titleGreen = TitleGreen,
    titleOrange = TitleOrange,
    titleSilver = TitleSilver,
)

private val ForumExtra = NgaExtraColors(
    meta = ForumMeta,
    secondaryLabel = ForumSecondaryLabel,
    tertiaryLabel = ForumTertiaryLabel,
    separator = ForumSeparator,
    groupedBackground = ForumGroupedBackground,
    barSurface = ForumBarSurface,
    cardFill = ForumCardFill,
    menuFill = ForumMenuFill,
    bubbleMine = ForumBubbleMine,
    bubblePeer = ForumBubblePeer,
    titleRed = TitleRed,
    titleBlue = TitleBlue,
    titleGreen = TitleGreen,
    titleOrange = TitleOrange,
    titleSilver = TitleSilver,
)

private val DarkExtra = NgaExtraColors(
    meta = DarkMeta,
    secondaryLabel = DarkSecondaryLabel,
    tertiaryLabel = DarkTertiaryLabel,
    separator = DarkSeparator,
    groupedBackground = DarkGroupedBackground,
    barSurface = DarkBarSurface,
    cardFill = DarkCardFill,
    menuFill = DarkMenuFill,
    bubbleMine = DarkBubbleMine,
    bubblePeer = DarkBubblePeer,
    titleRed = TitleRed,
    titleBlue = TitleBlue,
    titleGreen = TitleGreen,
    titleOrange = TitleOrange,
    titleSilver = TitleSilver,
)

val LocalNgaExtraColors = staticCompositionLocalOf { LightExtra }

val MaterialTheme.ngaExtra: NgaExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalNgaExtraColors.current

private val LightColors = lightColorScheme(
    primary = BrandSeed,
    onPrimary = BrandOnSeed,
    secondary = Color(0xFF4A6678),
    onSecondary = Color(0xFFFFFFFF),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF3A3A3C),
    outline = LightOutline,
    // 未设时 DropdownMenu 等会落到 Material 默认紫灰底
    surfaceBright = LightSurface,
    surfaceDim = LightCardFill,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightCardFill,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = LightSurfaceVariant,
)

private val ForumColors = lightColorScheme(
    primary = BrandSeed,
    onPrimary = BrandOnSeed,
    secondary = Color(0xFF4A6678),
    onSecondary = Color(0xFFFFFFFF),
    background = ForumBackground,
    onBackground = ForumOnSurface,
    surface = ForumSurface,
    onSurface = ForumOnSurface,
    surfaceVariant = ForumSurfaceVariant,
    onSurfaceVariant = ForumOnSurface,
    outline = ForumOutline,
    surfaceBright = ForumSurface,
    surfaceDim = ForumCardFill,
    surfaceContainerLowest = ForumSurface,
    surfaceContainerLow = ForumSurface,
    surfaceContainer = ForumCardFill,
    surfaceContainerHigh = ForumSurfaceVariant,
    surfaceContainerHighest = ForumSurfaceVariant,
)

private val DarkColors = darkColorScheme(
    primary = BrandSeedDark,
    onPrimary = BrandOnSeedDark,
    secondary = Color(0xFFA8C0D0),
    onSecondary = Color(0xFF0F2A38),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurface,
    outline = Color(0xFF38383A),
    surfaceBright = DarkCardFill,
    surfaceDim = DarkBackground,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkCardFill,
    surfaceContainerHigh = DarkCardFill,
    surfaceContainerHighest = DarkSurfaceVariant,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NgaTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val (colors, extras) = when (themeMode) {
        ThemeMode.LIGHT -> LightColors to LightExtra
        ThemeMode.FORUM -> ForumColors to ForumExtra
        ThemeMode.DARK -> DarkColors to DarkExtra
    }
    // 全局涟漪压淡，避免按压灰蒙过重
    val lightRipple = RippleConfiguration(
        color = colors.onSurface,
        rippleAlpha = RippleAlpha(
            draggedAlpha = 0.06f,
            focusedAlpha = 0.06f,
            hoveredAlpha = 0.03f,
            pressedAlpha = 0.05f,
        ),
    )
    CompositionLocalProvider(
        LocalNgaExtraColors provides extras,
        LocalRippleConfiguration provides lightRipple,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            content = content,
        )
    }
}
