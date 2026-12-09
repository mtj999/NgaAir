package com.ngaair.client.ui.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ngaair.client.data.editor.PostEditorAction
import com.ngaair.client.data.editor.PostEditorApi
import com.ngaair.client.data.editor.PostEditorTarget
import com.ngaair.client.data.editor.StickerCatalog
import com.ngaair.client.data.editor.UploadedAttachment
import com.ngaair.client.data.topic.PostContentParser
import com.ngaair.client.ui.common.NgaDropdownMenu
import com.ngaair.client.ui.common.NgaDropdownMenuItem
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.common.rememberSizedImageRequest
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val COLOR_PALETTE = listOf(
    "skyblue" to 0xFF87CEEB,
    "royalblue" to 0xFF4169E1,
    "blue" to 0xFF0066BB,
    "darkblue" to 0xFF00008B,
    "orange" to 0xFFA06700,
    "orangered" to 0xFFFF4500,
    "crimson" to 0xFFDC143C,
    "red" to 0xFFDD0000,
    "green" to 0xFF3D9F0E,
    "limegreen" to 0xFF32CD32,
    "purple" to 0xFF800080,
    "silver" to 0xFF888888,
)

private val FONT_SIZES = listOf(
    "10%", "50%", "80%", "90%", "110%", "120%", "150%", "200%",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostEditorScreen(
    target: PostEditorTarget,
    onBack: () -> Unit,
    onSubmitted: (tid: String?) -> Unit,
    api: PostEditorApi = remember { PostEditorApi() },
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // 仅「编辑本楼」需等服务器正文；发帖/回帖立刻出框，鉴权后台拉。
    var loading by remember(target) {
        mutableStateOf(target.action == PostEditorAction.MODIFY)
    }
    var sending by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var auth by remember { mutableStateOf("") }
    var attachUrl by remember { mutableStateOf("") }
    var fid by remember { mutableStateOf(target.fid) }
    var subject by remember { mutableStateOf(TextFieldValue("")) }
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var baselineSubject by remember(target) { mutableStateOf("") }
    var baselineBody by remember(target) { mutableStateOf("") }
    var showStickers by remember { mutableStateOf(false) }
    var anonymous by remember { mutableStateOf(false) }
    val attachments = remember { mutableStateListOf<UploadedAttachment>() }
    val canAnonymous = target.action != PostEditorAction.MODIFY
    var prepareWait by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    var confirmClose by remember { mutableStateOf(false) }

    val hasUnsentContent =
        attachments.isNotEmpty() ||
            subject.text.trim() != baselineSubject.trim() ||
            body.text.trim() != baselineBody.trim()

    val titleText = when (target.action) {
        PostEditorAction.NEW -> "发帖"
        PostEditorAction.REPLY -> "回复"
        PostEditorAction.QUOTE -> "引用回复"
        PostEditorAction.MODIFY -> "编辑本楼"
    }

    fun leave(after: () -> Unit = onBack) {
        confirmClose = false
        showStickers = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        after()
    }

    fun requestClose() {
        if (sending) return
        if (hasUnsentContent) {
            confirmClose = true
        } else {
            leave()
        }
    }

    BackHandler(enabled = !sending) { requestClose() }

    suspend fun awaitPrepare() {
        prepareWait?.await()
    }

    LaunchedEffect(target) {
        val done = CompletableDeferred<Unit>()
        prepareWait = done
        error = null
        auth = ""
        attachUrl = ""
        fid = target.fid
        attachments.clear()
        anonymous = false
        baselineSubject = ""
        baselineBody = ""
        if (target.action == PostEditorAction.MODIFY) {
            loading = true
            subject = TextFieldValue("")
            body = TextFieldValue("")
        } else {
            loading = false
            subject = TextFieldValue("")
            body = TextFieldValue("")
        }
        try {
            val prefill = api.fetchPrefill(target)
            auth = prefill.auth
            attachUrl = prefill.attachUrl
            fid = prefill.fid.ifBlank { target.fid }
            if (target.action == PostEditorAction.MODIFY) {
                subject = TextFieldValue(prefill.subject)
                body = TextFieldValue(
                    text = prefill.content,
                    selection = TextRange(prefill.content.length),
                )
                baselineSubject = prefill.subject
                baselineBody = prefill.content
            }
        } catch (e: Exception) {
            error = e.message ?: "打开编辑器失败"
        } finally {
            loading = false
            done.complete(Unit)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            uploading = true
            error = null
            try {
                awaitPrepare()
                if (auth.isBlank()) {
                    throw IllegalStateException(error ?: "附件鉴权未就绪，请稍后重试")
                }
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw IllegalStateException("无法读取图片")
                val uploaded = api.uploadImage(
                    bytes = bytes,
                    auth = auth,
                    fid = fid,
                    attachUrl = attachUrl,
                )
                attachments += uploaded
                val tag = if (uploaded.url.isNotBlank()) {
                    val path = uploaded.url.removePrefix("http://").removePrefix("https://")
                        .substringAfter("img.nga.cn/")
                        .ifBlank { uploaded.url }
                    "[img]./$path[/img]"
                } else {
                    "[img]${uploaded.name}[/img]"
                }
                body = insertAtCursor(body, tag)
            } catch (e: Exception) {
                error = e.message ?: "上传失败"
            } finally {
                uploading = false
            }
        }
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("关闭编辑？") },
            text = { Text("有未发送的内容，关闭后将丢失。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClose = false
                        leave()
                    },
                ) { Text("关闭") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClose = false }) { Text("继续编辑") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = {
                    Text(
                        text = titleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { requestClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (canAnonymous) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { anonymous = !anonymous }
                                .padding(end = 4.dp),
                        ) {
                            Checkbox(
                                checked = anonymous,
                                onCheckedChange = { anonymous = it },
                            )
                            Text(
                                text = "匿名",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (anonymous) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }

                EditorContextBanner(target = target)

                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    if (target.action == PostEditorAction.NEW) {
                        BasicTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            decorationBox = { inner ->
                                Box {
                                    if (subject.text.isEmpty()) {
                                        Text(
                                            "标题",
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }

                    // 铺满剩余编辑区：触控面就是整块空白，点哪儿都能聚焦出输入法
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxSize()) {
                                if (body.text.isEmpty()) {
                                    Text(
                                        text = when (target.action) {
                                            PostEditorAction.QUOTE -> "写引用后的回复…"
                                            PostEditorAction.REPLY -> "写回复…"
                                            else -> "说点什么…"
                                        },
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
            }

            if (showStickers) {
                StickerPanel(
                    onPick = { sticker ->
                        body = insertAtCursor(body, sticker.bbCode)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // 先铺 cardFill 到屏底，再只给按钮垫导航条；避免底栏下露出一条 surface 白边
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.ngaExtra.cardFill)
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                EditorToolbar(
                    uploading = uploading,
                    onSticker = { showStickers = !showStickers },
                    onImage = { imagePicker.launch("image/*") },
                    onBold = { body = wrapSelection(body, "[b]", "[/b]") },
                    onDel = { body = wrapSelection(body, "[del]", "[/del]") },
                    onColor = { body = wrapSelection(body, "[color=$it]", "[/color]") },
                    onSize = { body = wrapSelection(body, "[size=$it]", "[/size]") },
                    onCollapse = {
                        body = wrapSelection(body, "[collapse=折叠内容]", "[/collapse]")
                    },
                    onAt = { body = wrapSelection(body, "[@", "]") },
                    onQuote = { body = wrapSelection(body, "[quote]", "[/quote]") },
                    onUrl = { body = wrapSelection(body, "[url]", "[/url]") },
                    onSeparator = { body = insertAtCursor(body, "\n======\n") },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    enabled = !loading && !sending && !uploading,
                    onClick = {
                        scope.launch {
                            sending = true
                            error = null
                            try {
                                awaitPrepare()
                                val result = api.submit(
                                    target = target,
                                    subject = subject.text.trim(),
                                    content = body.text.trim(),
                                    auth = auth,
                                    attachments = attachments.toList(),
                                    fidOverride = fid,
                                    anonymous = canAnonymous && anonymous,
                                )
                                leave { onSubmitted(result.tid) }
                            } catch (e: Exception) {
                                error = e.message ?: "发送失败"
                            } finally {
                                sending = false
                            }
                        }
                    },
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("发送")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorToolbar(
    uploading: Boolean,
    onSticker: () -> Unit,
    onImage: () -> Unit,
    onBold: () -> Unit,
    onDel: () -> Unit,
    onColor: (String) -> Unit,
    onSize: (String) -> Unit,
    onCollapse: () -> Unit,
    onAt: () -> Unit,
    onQuote: () -> Unit,
    onUrl: () -> Unit,
    onSeparator: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var moreOpen by remember { mutableStateOf(false) }
    var colorMenu by remember { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarTextAction(
            label = if (uploading) "上传中" else "图片",
            onClick = onImage,
            enabled = !uploading,
        )
        ToolbarTextAction(label = "加粗", onClick = onBold)
        Box {
            ToolbarTextAction(label = "更多", onClick = { moreOpen = true })
            NgaDropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                NgaDropdownMenuItem(
                    text = { Text("表情") },
                    onClick = {
                        onSticker()
                        moreOpen = false
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("引用") },
                    onClick = {
                        onQuote()
                        moreOpen = false
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("连接") },
                    onClick = {
                        onUrl()
                        moreOpen = false
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("@") },
                    onClick = {
                        onAt()
                        moreOpen = false
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("删除线") },
                    onClick = {
                        onDel()
                        moreOpen = false
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("颜色") },
                    onClick = {
                        moreOpen = false
                        colorMenu = true
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("字号") },
                    onClick = {
                        moreOpen = false
                        sizeMenu = true
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("折叠") },
                    onClick = {
                        onCollapse()
                        moreOpen = false
                    },
                )
                NgaDropdownMenuItem(
                    text = { Text("分隔线") },
                    onClick = {
                        onSeparator()
                        moreOpen = false
                    },
                )
            }
            NgaDropdownMenu(expanded = colorMenu, onDismissRequest = { colorMenu = false }) {
                COLOR_PALETTE.forEach { (name, argb) ->
                    NgaDropdownMenuItem(
                        text = { Text(name) },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(14.dp)
                                    .background(Color(argb), RoundedCornerShape(2.dp)),
                            )
                        },
                        onClick = {
                            onColor(name)
                            colorMenu = false
                        },
                    )
                }
            }
            NgaDropdownMenu(expanded = sizeMenu, onDismissRequest = { sizeMenu = false }) {
                FONT_SIZES.forEach { size ->
                    NgaDropdownMenuItem(
                        text = { Text(size) },
                        onClick = {
                            onSize(size)
                            sizeMenu = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarTextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
    }
}

@Composable
private fun StickerPanel(
    onPick: (StickerCatalog.Sticker) -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableIntStateOf(0) }
    val families = StickerCatalog.families
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .padding(8.dp),
    ) {
        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 0.dp,
            containerColor = Color.Transparent,
        ) {
            families.forEachIndexed { index, family ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(family.label) },
                )
            }
        }
        val stickers = families.getOrNull(tab)?.stickers.orEmpty()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            items(stickers, key = { "${it.family}:${it.name}" }) { sticker ->
                AsyncImage(
                    model = rememberSizedImageRequest(sticker.previewUrl, 44.dp, maxPx = 192),
                    contentDescription = sticker.name,
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { onPick(sticker) },
                )
            }
        }
    }
}

@Composable
private fun EditorContextBanner(target: PostEditorTarget) {
    val title = editorContextTitle(target) ?: return
    val preview = if (target.action == PostEditorAction.QUOTE) {
        quotePlainPreview(target.quoteContent)
    } else {
        ""
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp)
            .clip(NgaCardShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (preview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun editorContextTitle(target: PostEditorTarget): String? {
    val name = target.quoteAuthor.trim()
    val lou = target.quoteLou
    val louPrefix = if (lou >= 0) "#$lou " else ""
    return when (target.action) {
        PostEditorAction.REPLY -> {
            val pid = target.pid.trim()
            when {
                pid.isBlank() || pid == "0" -> "回复本帖"
                name.isNotBlank() -> "回复 $louPrefix@$name"
                lou >= 0 -> "回复 #$lou"
                else -> "回复楼层"
            }
        }
        PostEditorAction.QUOTE -> {
            when {
                name.isNotBlank() -> "引用 $louPrefix@$name"
                lou >= 0 -> "引用 #$lou"
                else -> "引用回复"
            }
        }
        else -> null
    }
}

/** 引用摘要：去掉关联头与 UBB 壳，只留可读字。 */
private fun quotePlainPreview(raw: String, maxChars: Int = 120): String {
    if (raw.isBlank()) return ""
    var text = PostContentParser.stripEditorReplyMeta(raw)
    text = Regex("""\[[^\]]*]""").replace(text, "")
    text = text.replace(Regex("""\s+"""), " ").trim()
    if (text.length <= maxChars) return text
    return text.take(maxChars).trimEnd() + "…"
}

private fun wrapSelection(value: TextFieldValue, open: String, close: String): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    val text = value.text
    val inner = text.substring(start, end)
    val newText = text.substring(0, start) + open + inner + close + text.substring(end)
    val cursor = if (start == end) {
        start + open.length
    } else {
        start + open.length + inner.length + close.length
    }
    return TextFieldValue(newText, TextRange(cursor))
}

private fun insertAtCursor(value: TextFieldValue, insert: String): TextFieldValue {
    val start = value.selection.min
    val end = value.selection.max
    val text = value.text
    val newText = text.substring(0, start) + insert + text.substring(end)
    val cursor = start + insert.length
    return TextFieldValue(newText, TextRange(cursor))
}
