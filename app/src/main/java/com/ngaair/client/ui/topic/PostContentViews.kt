package com.ngaair.client.ui.topic

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column as LayoutColumn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.NgaAirApp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ngaair.client.data.NgaInternalLinks
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.media.ImageGallerySaver
import com.ngaair.client.data.topic.ContentAlign
import com.ngaair.client.data.topic.ContentBlock
import com.ngaair.client.data.topic.InlineLink
import com.ngaair.client.data.topic.InlineSpan
import com.ngaair.client.ui.common.LocalOpenBrowseUrl
import com.ngaair.client.ui.common.ProvideBrowseUrlHandler
import com.ngaair.client.ui.common.rememberSizedImageRequest
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class PostContentActions(
    val onTid: (String) -> Unit = {},
    val onPid: (tid: String?, pid: String, page: Int?) -> Unit = { _, _, _ -> },
    /** 点「查看」：打开回复链（被回复原楼 + 本条）；参数为源楼 pid。 */
    val onViewReply: (sourcePid: String) -> Unit = {},
    val onUid: (uid: String, name: String) -> Unit = { _, _ -> },
    /** 点私信链：打开新建私信并预填收件人（uid 或用户名）。 */
    val onPm: (to: String) -> Unit = {},
)

/**
 * 正文块列。
 *
 * 铁律备注（勿再改段距）：基准行高 ×1.4；LineHeightStyle.Mode.PerLine（有大字的行自然撑开）。
 * li inside disc；列表标记并入正文流；不加控件风段距。
 */
@Composable
fun PostContentColumn(
    blocks: List<ContentBlock>,
    fontScale: Float = 1f,
    actions: PostContentActions = PostContentActions(),
    modifier: Modifier = Modifier,
    onContentClick: (() -> Unit)? = null,
) {
    ProvideBrowseUrlHandler {
        val galleryUrls = remember(blocks) { collectImageUrls(blocks) }
        var galleryIndex by remember { mutableStateOf<Int?>(null) }
        // 块与块之间不加 Spacer：段距只来自官方 line-height，勿再加控件风空隙
        LayoutColumn(modifier = modifier.fillMaxWidth()) {
            blocks.forEach { block ->
                PostContentBlockView(
                    block = block,
                    fontScale = fontScale,
                    actions = actions,
                    onImageClick = { url ->
                        val idx = galleryUrls.indexOf(url).takeIf { it >= 0 } ?: 0
                        galleryIndex = idx
                    },
                    onContentClick = onContentClick,
                )
            }
        }
        val openIndex = galleryIndex
        if (openIndex != null && galleryUrls.isNotEmpty()) {
            FullscreenImageGallery(
                urls = galleryUrls,
                startIndex = openIndex,
                onDismiss = { galleryIndex = null },
            )
        }
    }
}

@Composable
private fun PostContentBlockView(
    block: ContentBlock,
    fontScale: Float,
    actions: PostContentActions,
    onImageClick: (String) -> Unit,
    frameCollapse: Boolean = true,
    onContentClick: (() -> Unit)? = null,
    contentAlign: ContentAlign? = null,
) {
    val textAlign = when (contentAlign) {
        ContentAlign.Center -> TextAlign.Center
        ContentAlign.Right -> TextAlign.End
        ContentAlign.Left -> TextAlign.Start
        null -> TextAlign.Start
    }
    when (block) {
        is ContentBlock.Text -> {
            val raw = block.text
            if (raw.isNotEmpty() && raw.all { it == '\n' }) {
                // 连续 n 个换行 = 文中 n-1 行空（a\n\nb 只空一行）；1×\n 贴块边界不占位
                val blankLines = (raw.length - 1).coerceAtLeast(0)
                if (blankLines > 0) {
                    val lh = MaterialTheme.typography.bodyLarge.fontSize.value * fontScale * PostContentLayout.bodyLineHeightFactor
                    Spacer(Modifier.height((lh * blankLines).dp))
                }
            } else if (block.spans.any { it.text.isNotEmpty() }) {
                InlineRichText(
                    spans = block.spans,
                    fontScale = fontScale,
                    actions = actions,
                    onImageClick = onImageClick,
                    onContentClick = onContentClick,
                    textAlign = textAlign,
                )
            }
        }
        is ContentBlock.Quote -> {
            QuoteBlockView(block, fontScale, actions, onImageClick, onContentClick)
        }
        is ContentBlock.Collapse -> {
            CollapseBlockView(
                block, fontScale, actions, onImageClick, onContentClick,
                framed = frameCollapse,
            )
        }
        is ContentBlock.Image -> {
            // 关「帖内自动加载图片」时只有占位文字，不建 AsyncImage → 不下载。
            // 开启或点加载：先 .thumb.jpg；点一次换原图撑大（只拉点中的那张）；再点进查看器。
            val boxAlign = when (contentAlign) {
                ContentAlign.Center -> Alignment.Center
                ContentAlign.Right -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            }
            val autoLoad by NgaAirApp.instance.settingsRepository.autoLoadPostImages
                .collectAsStateWithLifecycle(
                    initialValue = NgaAirApp.instance.settingsRepository.autoLoadPostImages.value,
                )
            var loadNow by remember(block.url) { mutableStateOf(false) }
            var expanded by remember(block.url) { mutableStateOf(false) }
            val shouldLoad = autoLoad || loadNow
            val thumbUrl = remember(block.url) { NgaUrls.toThumbJpg(block.url) }
            BoxWithConstraints(
                // 上下一点点间距，避免贴着 Code/文字糊在一起
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = PostContentLayout.blockMediaPadV),
                contentAlignment = boxAlign,
            ) {
                if (!shouldLoad) {
                    val shape = RoundedCornerShape(4.dp)
                    Text(
                        text = "点击加载图片",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .widthIn(max = maxWidth)
                            .fillMaxWidth()
                            .clip(shape)
                            .border(1.dp, MaterialTheme.ngaExtra.separator, shape)
                            .clickable { loadNow = true }
                            .padding(
                                horizontal = PostContentLayout.mediaChipPadH,
                                vertical = PostContentLayout.mediaChipPadV,
                            ),
                    )
                } else {
                    val context = LocalContext.current
                    val density = LocalDensity.current
                    val displayUrl = if (expanded) block.url else thumbUrl
                    val usingThumb = !expanded && thumbUrl != block.url
                    // thumb 约 320 宽；撑大 / 外链按屏宽解码
                    val decodePx = with(density) {
                        val cap = if (usingThumb) 480 else 1080
                        maxWidth.roundToPx().coerceIn(160, cap)
                    }
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(displayUrl)
                            .size(decodePx)
                            .crossfade(false)
                            .build(),
                        contentDescription = "图片",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .then(
                                if (expanded) Modifier.fillMaxWidth()
                                else Modifier.widthIn(max = maxWidth),
                            )
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                if (!expanded) expanded = true
                                else onImageClick(block.url)
                            },
                    )
                }
            }
        }
        is ContentBlock.Video -> {
            val openBrowseUrl = LocalOpenBrowseUrl.current
            val shape = RoundedCornerShape(6.dp)
            Text(
                text = "▶ 视频（点击播放）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = PostContentLayout.blockMediaPadV)
                    .clip(shape)
                    .border(1.dp, MaterialTheme.ngaExtra.separator, shape)
                    .clickable {
                        openBrowseUrl(block.url)
                    }
                    .padding(
                        horizontal = PostContentLayout.mediaChipPadH,
                        vertical = PostContentLayout.mediaChipPadV,
                    ),
            )
        }
        is ContentBlock.Attachments -> {
            AttachmentsBlockView(block, onImageClick)
        }
        is ContentBlock.Sticker -> {
            val showStickers by NgaAirApp.instance.settingsRepository.showPostAvatarStickers
                .collectAsStateWithLifecycle(
                    initialValue = NgaAirApp.instance.settingsRepository.showPostAvatarStickers.value,
                )
            var loadNow by remember(block.url) { mutableStateOf(false) }
            if (showStickers || loadNow) {
                AsyncImage(
                    model = rememberSizedImageRequest(block.url, 26.dp, maxPx = 128),
                    contentDescription = "表情",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Text(
                    text = "[表情]",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.ngaExtra.secondaryLabel,
                    modifier = Modifier.clickable { loadNow = true },
                )
            }
        }
        is ContentBlock.Divider -> {
            if (block.label.isNotBlank()) {
                // 有标题的分隔：只显示字，不另画底线（避免「前言/提问模板」下故意加线）
                Text(
                    text = block.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = PostContentLayout.dividerPadV),
                    color = MaterialTheme.ngaExtra.separator,
                )
            }
        }
        is ContentBlock.Headline -> {
            // 加粗已在 Parser 对 [h]/===标题=== 下发；略加上下距对齐小标题节奏
            LayoutColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = PostContentLayout.headlinePadTop,
                        bottom = PostContentLayout.headlinePadBottom,
                    ),
            ) {
                block.blocks.forEach { child ->
                    PostContentBlockView(
                        child, fontScale, actions, onImageClick,
                        frameCollapse = false, onContentClick = onContentClick,
                        contentAlign = contentAlign,
                    )
                }
            }
        }
        is ContentBlock.Aligned -> {
            val hAlign = when (block.align) {
                ContentAlign.Center -> Alignment.CenterHorizontally
                ContentAlign.Right -> Alignment.End
                ContentAlign.Left -> Alignment.Start
            }
            LayoutColumn(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = hAlign,
            ) {
                block.blocks.forEach { child ->
                    PostContentBlockView(
                        child, fontScale, actions, onImageClick,
                        frameCollapse = frameCollapse,
                        onContentClick = onContentClick,
                        contentAlign = block.align,
                    )
                }
            }
        }
        is ContentBlock.Code -> {
            // 圆角描边、不另铺白底：引用灰底里不再套白卡片
            val codeShape = RoundedCornerShape(6.dp)
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = (PostContentLayout.codeFontSp * fontScale).sp,
                    lineHeight = (PostContentLayout.codeLineSp * fontScale).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(codeShape)
                    .border(1.dp, MaterialTheme.ngaExtra.separator, codeShape)
                    .padding(
                        horizontal = PostContentLayout.codePadH,
                        vertical = PostContentLayout.codePadV,
                    ),
            )
        }
        is ContentBlock.ListBlock -> {
            // 嵌套 list 略缩进即可，不跟网页子弹对齐
            LayoutColumn(modifier = Modifier.fillMaxWidth()) {
                block.items.forEachIndexed { index, itemBlocks ->
                    withListMarker(itemBlocks, block.ordered, index, block.markerDepth).forEach { child ->
                        if (child is ContentBlock.ListBlock) {
                            LayoutColumn(
                                modifier = Modifier.padding(start = PostContentLayout.listIndent),
                            ) {
                                PostContentBlockView(
                                    child, fontScale, actions, onImageClick,
                                    frameCollapse = false, onContentClick = onContentClick,
                                )
                            }
                        } else {
                            PostContentBlockView(
                                child, fontScale, actions, onImageClick,
                                frameCollapse = false, onContentClick = onContentClick,
                            )
                        }
                    }
                }
            }
        }
        is ContentBlock.Table -> {
            TableBlockView(block, fontScale, actions, onImageClick, onContentClick)
        }
    }
}

@Composable
private fun QuoteLikeFrame(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // 浅灰填色、无描边；上下留一点点，避免多张卡片糊在一起
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = PostContentLayout.quotePadV)
            .clip(NgaCardShape)
            .background(MaterialTheme.ngaExtra.cardFill)
            .padding(PostContentLayout.quotePadInner),
    ) {
        content()
    }
}

@Composable
private fun QuoteBlockView(
    block: ContentBlock.Quote,
    fontScale: Float,
    actions: PostContentActions,
    onImageClick: (String) -> Unit,
    onContentClick: (() -> Unit)? = null,
) {
    val sourcePid = block.sourcePid?.trim().orEmpty()
    val canJump = sourcePid.isNotBlank() && sourcePid != "0"
    // 点引用块：进「原楼 + 本条」回复链（轻点才消费，不抢外层左滑引用）
    QuoteLikeFrame(
        modifier = if (canJump) {
            Modifier.pointerInput(sourcePid) {
                detectTapAllowingParentDrag { actions.onViewReply(sourcePid) }
            }
        } else {
            Modifier
        },
    ) {
        LayoutColumn(modifier = Modifier.fillMaxWidth()) {
            block.blocks.forEach { child ->
                PostContentBlockView(
                    child, fontScale * 0.95f, actions, onImageClick,
                    frameCollapse = false, onContentClick = onContentClick,
                )
            }
        }
    }
}

@Composable
private fun TableBlockView(
    block: ContentBlock.Table,
    fontScale: Float,
    actions: PostContentActions,
    onImageClick: (String) -> Unit,
    onContentClick: (() -> Unit)? = null,
) {
    // 版头短表按列叠；多行数据表（含分类 rowspan）走网格，避免只剩一列分类名
    if (PostContentTable.shouldStackAsSections(block)) {
        StackedTableSections(
            sections = PostContentTable.columnSections(block),
            fontScale = fontScale,
            actions = actions,
            onImageClick = onImageClick,
            onContentClick = onContentClick,
        )
        return
    }

    val line = MaterialTheme.ngaExtra.separator
    val grid = remember(block) { PostContentTable.gridRows(block) }
    // 数据表网格：外框+行列线；rowspan 占位空格保持列对齐
    LayoutColumn(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, line),
    ) {
        grid.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) {
                HorizontalDivider(color = line, thickness = 1.dp)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEachIndexed { colIndex, slot ->
                    if (colIndex > 0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(line),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(slot.colSpan.toFloat().coerceAtLeast(1f))
                            .padding(
                                horizontal = PostContentLayout.codePadH,
                                vertical = PostContentLayout.codePadV,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val cell = slot.cell
                        if (cell != null) {
                            LayoutColumn(horizontalAlignment = Alignment.CenterHorizontally) {
                                cell.blocks.forEach { child ->
                                    PostContentBlockView(
                                        child,
                                        fontScale * PostContentLayout.tableFontScaleFactor,
                                        actions,
                                        onImageClick,
                                        frameCollapse = false, onContentClick = onContentClick,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 宽表/版头：按列合并后整宽卡片纵向排列。 */
@Composable
private fun StackedTableSections(
    sections: List<List<ContentBlock>>,
    fontScale: Float,
    actions: PostContentActions,
    onImageClick: (String) -> Unit,
    onContentClick: (() -> Unit)? = null,
) {
    LayoutColumn(modifier = Modifier.fillMaxWidth()) {
        sections.forEach { section ->
            if (isBlankTableBlocks(section)) return@forEach
            QuoteLikeFrame {
                LayoutColumn(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                ) {
                    section.forEach { child ->
                        PostContentBlockView(
                            child, fontScale, actions, onImageClick,
                            frameCollapse = false, onContentClick = onContentClick,
                        )
                    }
                }
            }
        }
    }
}

private fun isBlankTableBlocks(blocks: List<ContentBlock>): Boolean {
    if (blocks.isEmpty()) return true
    return blocks.all { block ->
        when (block) {
            is ContentBlock.Text -> block.spans.all { it.text.isBlank() }
            else -> false
        }
    }
}

@Composable
private fun CollapseBlockView(
    block: ContentBlock.Collapse,
    fontScale: Float,
    actions: PostContentActions,
    onImageClick: (String) -> Unit,
    onContentClick: (() -> Unit)? = null,
    framed: Boolean = true,
) {
    var expanded by remember(block.title, block.blocks) { mutableStateOf(false) }
    val title = block.title.ifBlank { "折叠内容" }
    val body: @Composable () -> Unit = {
        LayoutColumn(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val collapseColor = MaterialTheme.colorScheme.onSurface
                val chipBg = Color(0xFFE8C56A)
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(chipBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (expanded) "−" else "+",
                        color = Color(0xFF5A4A10),
                        fontSize = 11.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (expanded) title else "$title...",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (15f * fontScale).sp,
                        lineHeight = (15f * fontScale * 1.35f).sp,
                    ),
                    fontWeight = FontWeight.Normal,
                    color = collapseColor,
                )
            }
            // 瞬时展开/收起，不要 AnimatedVisibility
            if (expanded) {
                LayoutColumn {
                    block.blocks.forEach { child ->
                        PostContentBlockView(
                            child, fontScale, actions, onImageClick,
                            frameCollapse = false, onContentClick = onContentClick,
                        )
                    }
                }
            }
        }
    }
    // 引用/折叠内的内层折叠不再套细框；外层卡片间距由 QuoteLikeFrame 统一留
    if (framed) {
        QuoteLikeFrame(content = body)
    } else {
        body()
    }
}

@Composable
private fun AttachmentsBlockView(
    block: ContentBlock.Attachments,
    onImageClick: (String) -> Unit,
) {
    if (block.items.isEmpty()) return
    val openBrowseUrl = LocalOpenBrowseUrl.current
    var expanded by remember(block.items) { mutableStateOf(false) }
    val shape = NgaCardShape
    val chipShape = RoundedCornerShape(20.dp)
    val meta = MaterialTheme.ngaExtra.meta
    LayoutColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = PostContentLayout.blockMediaPadV),
    ) {
        Text(
            text = if (expanded) {
                "收起附件(${block.items.size})"
            } else {
                "展开全部附件(${block.items.size})"
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.ngaExtra.cardFill)
                .clickable { expanded = !expanded }
                .padding(
                    horizontal = PostContentLayout.mediaChipPadH,
                    vertical = PostContentLayout.mediaChipPadV,
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (expanded) {
            LayoutColumn(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                block.items.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { item ->
                            AttachmentChip(
                                item = item,
                                chipShape = chipShape,
                                meta = meta,
                                onClick = {
                                    if (item.isImage) {
                                        onImageClick(item.url)
                                    } else {
                                        openBrowseUrl(item.url)
                                    }
                                },
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.AttachmentChip(
    item: com.ngaair.client.data.topic.AttachmentItem,
    chipShape: RoundedCornerShape,
    meta: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(chipShape)
            .background(MaterialTheme.ngaExtra.cardFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.AttachFile,
            contentDescription = null,
            tint = meta,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (item.isImage) "点击打开图片" else "点击打开附件",
            style = MaterialTheme.typography.labelMedium,
            color = meta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InlineRichText(
    spans: List<InlineSpan>,
    fontScale: Float,
    actions: PostContentActions,
    onImageClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onContentClick: (() -> Unit)? = null,
    textAlign: TextAlign = TextAlign.Start,
) {
    val openBrowseUrl = LocalOpenBrowseUrl.current
    val extras = MaterialTheme.ngaExtra
    val linkColor = extras.titleBlue
    val attachColor = extras.secondaryLabel
    val attachBg = extras.cardFill
    val bodyColor = MaterialTheme.colorScheme.onSurface
    val baseSize = MaterialTheme.typography.bodyLarge.fontSize
    // 基准 ×1.4 + PerLine：小字行按正文行高；有大字的行自然撑开（勿整段按最大字号抬）。
    val line = (baseSize.value * fontScale * PostContentLayout.bodyLineHeightFactor).sp
    val stickerDp = 26f * fontScale
    val showStickers by NgaAirApp.instance.settingsRepository.showPostAvatarStickers
        .collectAsStateWithLifecycle(
            initialValue = NgaAirApp.instance.settingsRepository.showPostAvatarStickers.value,
        )
    // 关全局表情时：点 [表情] 只展开本处（与关图后点加载同思路）
    var revealedStickers by remember(spans) { mutableStateOf(emptySet<Int>()) }
    val attachSlots = remember(spans) {
        spans.mapIndexedNotNull { index, span ->
            val link = span.link as? InlineLink.Attach ?: return@mapIndexedNotNull null
            Triple(index, span.text, link)
        }
    }
    val stickerSlots = remember(spans, showStickers, revealedStickers) {
        spans.mapIndexedNotNull { index, span ->
            val link = span.link as? InlineLink.Sticker ?: return@mapIndexedNotNull null
            if (showStickers || index in revealedStickers) index to link else null
        }
    }
    val annotated = remember(
        spans, fontScale, bodyColor, linkColor, attachSlots, stickerSlots,
        showStickers, revealedStickers,
    ) {
        buildAnnotatedString {
            spans.forEachIndexed { index, span ->
                when (span.link) {
                    is InlineLink.Attach -> {
                        // 行内圆角芯片占位，避免 SpanStyle 直角色块
                        appendInlineContent(id = "attach_$index", alternateText = span.text)
                        return@forEachIndexed
                    }
                    is InlineLink.Sticker -> {
                        if (showStickers || index in revealedStickers) {
                            appendInlineContent(id = "sticker_$index", alternateText = span.text)
                        } else {
                            // 关表情：灰色可点 [表情]（不用链接蓝），点一下只拉该枚
                            val start = length
                            withStyle(
                                SpanStyle(
                                    color = extras.secondaryLabel,
                                    fontSize = (baseSize.value * span.relativeSize * fontScale).sp,
                                ),
                            ) {
                                append("[表情]")
                            }
                            addStringAnnotation(
                                tag = "reveal_sticker",
                                annotation = index.toString(),
                                start = start,
                                end = length,
                            )
                        }
                        return@forEachIndexed
                    }
                    else -> Unit
                }
                val color = PostContentColors.resolve(span.colorName)
                    ?: if (span.link != null) linkColor else bodyColor
                val size: TextUnit = (baseSize.value * span.relativeSize * fontScale).sp
                val start = length
                withStyle(
                    SpanStyle(
                        color = color,
                        fontWeight = if (span.bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (span.italic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = when {
                            span.strike && span.underline ->
                                TextDecoration.LineThrough + TextDecoration.Underline
                            span.strike -> TextDecoration.LineThrough
                            span.underline || span.link != null -> TextDecoration.Underline
                            else -> TextDecoration.None
                        },
                        fontSize = size,
                    ),
                ) {
                    append(span.text)
                }
                val link = span.link
                if (link != null) {
                    addStringAnnotation(
                        tag = "link",
                        annotation = encodeLink(link),
                        start = start,
                        end = length,
                    )
                }
            }
        }
    }
    val inlineContent = remember(
        attachSlots, stickerSlots, attachBg, attachColor, fontScale, baseSize, stickerDp,
    ) {
        buildMap {
            attachSlots.forEach { (index, label, link) ->
                val widthEm = (label.length * 0.95f + 1.8f).coerceAtLeast(4.2f)
                put(
                    "attach_$index",
                    InlineTextContent(
                        Placeholder(
                            width = widthEm.em,
                            height = 1.35.em,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(attachBg)
                                .clickable {
                                    if (link.isImage) {
                                        onImageClick(link.url)
                                    } else {
                                        openBrowseUrl(link.url)
                                    }
                                }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AttachFile,
                                contentDescription = null,
                                tint = attachColor,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = attachColor,
                                maxLines = 1,
                            )
                        }
                    },
                )
            }
            stickerSlots.forEach { (index, link) ->
                put(
                    "sticker_$index",
                    InlineTextContent(
                        Placeholder(
                            width = stickerDp.sp,
                            height = stickerDp.sp,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                        ),
                    ) {
                        AsyncImage(
                            model = rememberSizedImageRequest(
                                link.url,
                                stickerDp.dp,
                                maxPx = 128,
                            ),
                            contentDescription = "表情",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(stickerDp.dp),
                        )
                    },
                )
            }
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val hasRevealSticker = annotated.hasStringAnnotations(
        "reveal_sticker",
        0,
        annotated.length,
    )
    val textModifier = if (onContentClick == null &&
        !annotated.hasStringAnnotations("link", 0, annotated.length) &&
        !hasRevealSticker
    ) {
        modifier
    } else {
        // 轻点才消费；位移过 touchSlop 不抢事件，外层左滑引用才能跟完
        modifier.pointerInput(annotated, onContentClick, openBrowseUrl, revealedStickers) {
            detectTapAllowingParentDrag { pos ->
                val layoutResult = layout ?: return@detectTapAllowingParentDrag
                val offset = layoutResult.getOffsetForPosition(pos)
                val reveal = annotated
                    .getStringAnnotations("reveal_sticker", offset, offset)
                    .firstOrNull()
                if (reveal != null) {
                    val idx = reveal.item.toIntOrNull()
                    if (idx != null) {
                        revealedStickers = revealedStickers + idx
                    }
                    return@detectTapAllowingParentDrag
                }
                val ann = annotated.getStringAnnotations("link", offset, offset).firstOrNull()
                if (ann != null) {
                    when (val link = resolveTapLink(decodeLink(ann.item))) {
                        is InlineLink.Url -> openBrowseUrl(link.url)
                        is InlineLink.Attach -> {
                            if (link.isImage) {
                                onImageClick(link.url)
                            } else {
                                openBrowseUrl(link.url)
                            }
                        }
                        is InlineLink.Tid -> actions.onTid(link.tid)
                        is InlineLink.Pid -> actions.onPid(link.tid, link.pid, link.page)
                        is InlineLink.ViewReply -> actions.onViewReply(link.sourcePid)
                        is InlineLink.Uid -> actions.onUid(link.uid, link.name)
                        is InlineLink.Pm -> actions.onPm(link.to)
                        is InlineLink.Sticker -> onContentClick?.invoke()
                        null -> onContentClick?.invoke()
                    }
                } else {
                    onContentClick?.invoke()
                }
            }
        }
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontSize = (baseSize.value * fontScale).sp,
            lineHeight = line,
            textAlign = textAlign,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
                mode = LineHeightStyle.Mode.PerLine,
            ),
        ),
        color = bodyColor,
        textAlign = textAlign,
        inlineContent = inlineContent,
        modifier = textModifier.fillMaxWidth(),
        onTextLayout = { layout = it },
    )
}

@Composable
fun FullscreenImageGallery(
    urls: List<String>,
    startIndex: Int,
    onDismiss: () -> Unit,
) {
    if (urls.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, urls.lastIndex),
        pageCount = { urls.size },
    )
    var saving by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var pageScale by remember { mutableFloatStateOf(1f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = pageScale <= 1.05f,
            ) { page ->
                ZoomableGalleryImage(
                    url = urls[page],
                    onScaleChange = { if (page == pagerState.currentPage) pageScale = it },
                    onDismiss = onDismiss,
                )
            }
            Text(
                text = "${pagerState.currentPage + 1} / ${urls.size}",
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (saving) return@IconButton
                        val url = urls.getOrNull(pagerState.currentPage) ?: return@IconButton
                        scope.launch {
                            saving = true
                            val result = ImageGallerySaver.save(context, url)
                            saving = false
                            toast = if (result.isSuccess) "已保存到相册" else {
                                result.exceptionOrNull()?.message ?: "保存失败"
                            }
                        }
                    },
                    enabled = !saving,
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Outlined.Download, contentDescription = "保存", tint = Color.White)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = Color.White)
                }
            }
            toast?.let { msg ->
                Text(
                    text = msg,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clickable { toast = null },
                )
            }
        }
    }
}

@Composable
private fun ZoomableGalleryImage(
    url: String,
    onScaleChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 5f)
        scale = next
        offset = if (next <= 1.01f) Offset.Zero else offset + panChange
        onScaleChange(next)
    }
    val metrics = context.resources.displayMetrics
    // 大图预览按屏宽；放大靠 graphicsLayer，不必按 2K 原图像素常驻
    val decodePx = metrics.widthPixels.coerceIn(720, 1440)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(url) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onScaleChange(1f)
                        } else {
                            scale = 2.5f
                            onScaleChange(2.5f)
                        }
                    },
                    onTap = {
                        if (scale <= 1.05f) onDismiss()
                    },
                )
            }
            // 未放大时不消费单指拖，交给 HorizontalPager 左右翻页
            .transformable(
                state = transformState,
                canPan = { scale > 1.05f },
            ),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(url)
                .size(decodePx)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                ),
        )
    }
}

/**
 * 轻点回调；手指移动超过 touchSlop 则不消费事件，让外层横向拖（左滑引用）继续。
 * 比 [detectTapGestures] 少抢父级拖动手势。
 */
private suspend fun PointerInputScope.detectTapAllowingParentDrag(onTap: (Offset) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        val downPos = down.position
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if ((change.position - downPos).getDistance() > slop) {
                return@awaitEachGesture
            }
            if (change.changedToUp()) {
                change.consume()
                onTap(change.position)
                return@awaitEachGesture
            }
        }
    }
}

private fun collectImageUrls(blocks: List<ContentBlock>): List<String> {
    val out = LinkedHashSet<String>()
    fun walk(list: List<ContentBlock>) {
        list.forEach { block ->
            when (block) {
                is ContentBlock.Image -> out += block.url
                is ContentBlock.Quote -> walk(block.blocks)
                is ContentBlock.Aligned -> walk(block.blocks)
                is ContentBlock.Collapse -> walk(block.blocks)
                is ContentBlock.Headline -> walk(block.blocks)
                is ContentBlock.ListBlock -> block.items.forEach { walk(it) }
                is ContentBlock.Table -> block.rows.forEach { row ->
                    row.forEach { cell -> walk(cell.blocks) }
                }
                is ContentBlock.Attachments -> {
                    block.items.filter { it.isImage }.forEach { out += it.url }
                }
                else -> Unit
            }
        }
    }
    walk(blocks)
    return out.toList()
}

/** 无序：0 实心、1 空心、再深方点。有序仍用序号。标记并入首段，不另占一列。 */
private fun withListMarker(
    blocks: List<ContentBlock>,
    ordered: Boolean,
    index: Int,
    markerDepth: Int,
): List<ContentBlock> {
    val marker = if (ordered) {
        "${index + 1}. "
    } else {
        when {
            markerDepth <= 0 -> "• "
            markerDepth == 1 -> "◦ "
            else -> "▪ "
        }
    }
    if (blocks.isEmpty()) {
        return listOf(ContentBlock.Text(listOf(InlineSpan(marker))))
    }
    val first = blocks.first()
    return if (first is ContentBlock.Text) {
        listOf(ContentBlock.Text(spans = listOf(InlineSpan(marker)) + first.spans)) +
            blocks.drop(1)
    } else {
        listOf(ContentBlock.Text(listOf(InlineSpan(marker)))) + blocks
    }
}


/** Url 若其实是站内帖链，点击时仍走应用内跳转（兼容旧解析结果）。 */
private fun resolveTapLink(link: InlineLink?): InlineLink? = when (link) {
    is InlineLink.Url -> NgaInternalLinks.classifyUrl(link.url)
    else -> link
}

private fun encodeLink(link: InlineLink): String = when (link) {
    is InlineLink.Url -> "url\u0000${link.url}"
    is InlineLink.Attach ->
        "attach\u0000${link.url}\u0000${if (link.isImage) "1" else "0"}"
    is InlineLink.Tid -> "tid\u0000${link.tid}"
    is InlineLink.Pid -> "pid\u0000${link.tid.orEmpty()}\u0000${link.pid}\u0000${link.page ?: ""}"
    is InlineLink.ViewReply ->
        "viewReply\u0000${link.sourcePid}\u0000${link.sourceTid.orEmpty()}"
    is InlineLink.Uid -> "uid\u0000${link.uid}\u0000${link.name}"
    is InlineLink.Pm -> "pm\u0000${link.to}"
    is InlineLink.Sticker -> "sticker\u0000${link.url}"
}

private fun decodeLink(raw: String): InlineLink? {
    val parts = raw.split('\u0000')
    return when (parts.getOrNull(0)) {
        "url" -> InlineLink.Url(parts.getOrNull(1).orEmpty())
        "attach" -> InlineLink.Attach(
            url = parts.getOrNull(1).orEmpty(),
            isImage = parts.getOrNull(2) == "1",
        )
        "tid" -> InlineLink.Tid(parts.getOrNull(1).orEmpty())
        "pid" -> InlineLink.Pid(
            tid = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
            pid = parts.getOrNull(2).orEmpty(),
            page = parts.getOrNull(3)?.toIntOrNull()?.takeIf { it > 0 },
        )
        "viewReply" -> InlineLink.ViewReply(
            sourcePid = parts.getOrNull(1).orEmpty(),
            sourceTid = parts.getOrNull(2)?.takeIf { it.isNotBlank() },
        )
        "uid" -> InlineLink.Uid(
            uid = parts.getOrNull(1).orEmpty(),
            name = parts.getOrNull(2).orEmpty(),
        )
        "pm" -> InlineLink.Pm(to = parts.getOrNull(1).orEmpty())
        "sticker" -> InlineLink.Sticker(url = parts.getOrNull(1).orEmpty())
        else -> null
    }
}

