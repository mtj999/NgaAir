package com.ngaair.client.ui.settings

import com.ngaair.client.ui.common.NgaFilledGroup
import com.ngaair.client.ui.common.NgaGroupDivider
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.BuildConfig
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.settings.ThemeMode
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import kotlinx.coroutines.launch

/** 设置项：外观 / 浏览 / 存储。登录与隐私入口在「我的」。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
) {
    val settingsRepo = NgaAirApp.instance.settingsRepository
    val themeMode by settingsRepo.themeMode
        .collectAsStateWithLifecycle(initialValue = settingsRepo.themeMode.value)
    val showListImages by settingsRepo.showListImages
        .collectAsStateWithLifecycle(initialValue = settingsRepo.showListImages.value)
    val autoLoadPostImages by settingsRepo.autoLoadPostImages
        .collectAsStateWithLifecycle(initialValue = settingsRepo.autoLoadPostImages.value)
    val showPostAvatarStickers by settingsRepo.showPostAvatarStickers
        .collectAsStateWithLifecycle(initialValue = settingsRepo.showPostAvatarStickers.value)
    val showForumShortcuts by settingsRepo.showForumShortcuts
        .collectAsStateWithLifecycle(initialValue = settingsRepo.showForumShortcuts.value)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var clearing by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    val extras = MaterialTheme.ngaExtra

    LaunchedEffect(Unit) {
        cacheBytes = runCatching { settingsRepo.estimateCacheBytes() }.getOrNull()
    }

    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { if (!clearing) confirmClearCache = false },
            title = { Text("清理缓存") },
            text = { Text("确定清理图片等本地缓存吗？不会退出登录。") },
            confirmButton = {
                TextButton(
                    enabled = !clearing,
                    onClick = {
                        if (clearing) return@TextButton
                        scope.launch {
                            clearing = true
                            try {
                                val freed = settingsRepo.clearCache()
                                cacheBytes = runCatching {
                                    settingsRepo.estimateCacheBytes()
                                }.getOrDefault(0L)
                                confirmClearCache = false
                                val msg = if (freed > 0) {
                                    "已清理约 ${formatBytes(freed)}"
                                } else {
                                    "缓存已清理"
                                }
                                snackbar.showSnackbar(msg)
                            } catch (e: Exception) {
                                confirmClearCache = false
                                snackbar.showSnackbar(e.message ?: "清理失败")
                            } finally {
                                clearing = false
                            }
                        }
                    },
                ) { Text(if (clearing) "清理中…" else "清理") }
            },
            dismissButton = {
                TextButton(
                    enabled = !clearing,
                    onClick = { confirmClearCache = false },
                ) { Text("取消") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.ngaExtra.groupedBackground,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
        ) {
            SectionHeader(
                title = "外观",
                footnote = "浅色 / 论坛原始黄 / 深色；主题色以后再开放调节。",
            )
            NgaFilledGroup {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        ThemeModeRow(
                            label = mode.label,
                            selected = themeMode == mode,
                            onClick = {
                                scope.launch { settingsRepo.setThemeMode(mode) }
                            },
                        )
                        if (index < ThemeMode.entries.lastIndex) {
                            NgaGroupDivider()
                        }
                    }
                }
            }

            Spacer(Modifier.height(NgaDimens.sectionGap))
            SectionHeader(
                title = "浏览",
                footnote = "关自动加载/头像表情可省流量与缓存。社区分类显隐在社区页顶栏。",
            )
            NgaFilledGroup {
                SettingsSwitchRow(
                    title = "列表显示图片",
                    checked = showListImages,
                    onCheckedChange = { enabled ->
                        scope.launch { settingsRepo.setShowListImages(enabled) }
                    },
                )
                NgaGroupDivider()
                SettingsSwitchRow(
                    title = "帖内自动加载图片",
                    checked = autoLoadPostImages,
                    onCheckedChange = { enabled ->
                        scope.launch { settingsRepo.setAutoLoadPostImages(enabled) }
                    },
                )
                NgaGroupDivider()
                SettingsSwitchRow(
                    title = "帖内显示头像和表情",
                    checked = showPostAvatarStickers,
                    onCheckedChange = { enabled ->
                        scope.launch { settingsRepo.setShowPostAvatarStickers(enabled) }
                    },
                )
                NgaGroupDivider()
                SettingsSwitchRow(
                    title = "显示版块镜像",
                    checked = showForumShortcuts,
                    onCheckedChange = { enabled ->
                        scope.launch { settingsRepo.setShowForumShortcuts(enabled) }
                    },
                )
            }
            Text(
                text = "帖内图关后显示占位，点一下只拉图，再点才进查看器。头像表情关后：楼层不显示头像（进用户页仍有），表情显示为[表情]，点一下只加载该枚。版块镜像关则隐藏列表里「点进子版」行。",
                style = MaterialTheme.typography.labelLarge,
                color = extras.secondaryLabel,
                modifier = Modifier.padding(
                    horizontal = NgaDimens.screenCardInset + 4.dp,
                    vertical = 6.dp,
                ),
            )

            Spacer(Modifier.height(NgaDimens.sectionGap))
            SectionHeader(
                title = "存储",
                footnote = buildString {
                    val size = cacheBytes
                    if (size != null) append("当前约 ${formatBytes(size)}。")
                    append("清理图片等本地缓存，不会退出登录。")
                },
            )
            NgaFilledGroup {
                TextButton(
                    onClick = { if (!clearing) confirmClearCache = true },
                    enabled = !clearing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    val size = cacheBytes
                    Text(
                        when {
                            clearing -> "清理中…"
                            size != null -> "清理缓存（${formatBytes(size)}）"
                            else -> "清理缓存"
                        },
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
            Text(
                text = "版本 ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelLarge,
                color = extras.tertiaryLabel,
                modifier = Modifier.padding(horizontal = NgaDimens.screenCardInset + 4.dp),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    footnote: String,
) {
    val extras = MaterialTheme.ngaExtra
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = extras.secondaryLabel,
        modifier = Modifier.padding(
            start = NgaDimens.screenCardInset + 4.dp,
            end = NgaDimens.screenCardInset + 4.dp,
            bottom = 6.dp,
        ),
    )
    Text(
        text = footnote,
        style = MaterialTheme.typography.labelLarge,
        color = extras.tertiaryLabel,
        modifier = Modifier.padding(
            start = NgaDimens.screenCardInset + 4.dp,
            end = NgaDimens.screenCardInset + 4.dp,
            bottom = 8.dp,
        ),
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NgaDimens.groupRowMinHeight)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun ThemeModeRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NgaDimens.groupRowMinHeight)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "${bytes} B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.1f MB", mb)
}
