package com.ngaair.client.ui.settings

import android.content.Intent
import android.net.Uri
import com.ngaair.client.ui.common.NgaFilledGroup
import com.ngaair.client.ui.common.NgaGroupDivider
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.OpenInBrowser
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ngaair.client.NgaAirApp
import com.ngaair.client.data.NgaUrls
import com.ngaair.client.data.crash.CrashReportFile
import com.ngaair.client.data.crash.CrashReportInstaller
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.util.formatYmdHms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
) {
    val app = NgaAirApp.instance
    val settingsRepo = app.settingsRepository
    val crashStore = app.crashReportStore
    val enabled by settingsRepo.crashReportEnabled
        .collectAsStateWithLifecycle(initialValue = settingsRepo.crashReportEnabled.value)
    val rawDumpEnabled by settingsRepo.contentRawDumpEnabled
        .collectAsStateWithLifecycle(initialValue = settingsRepo.contentRawDumpEnabled.value)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var reports by remember { mutableStateOf(crashStore.listReports()) }
    var confirmClear by remember { mutableStateOf(false) }
    val extras = MaterialTheme.ngaExtra

    fun reload() {
        reports = crashStore.listReports()
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除崩溃报告") },
            text = { Text("确定删除本机全部崩溃报告？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        crashStore.clearAll()
                        reload()
                        scope.launch { snackbar.showSnackbar("已清除") }
                    },
                ) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("隐私") },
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
            Text(
                text = "站点条款",
                style = MaterialTheme.typography.labelLarge,
                color = extras.secondaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 8.dp,
                ),
            )
            NgaFilledGroup {
                LinkRow(
                    title = "NGA 用户协议",
                    onClick = { openExternalUrl(context, NgaUrls.LEGAL_AGREEMENT) },
                )
                NgaGroupDivider()
                LinkRow(
                    title = "NGA 隐私政策",
                    onClick = { openExternalUrl(context, NgaUrls.LEGAL_PRIVACY) },
                )
            }

            Spacer(Modifier.height(NgaDimens.sectionGap))
            Text(
                text = "排查工具",
                style = MaterialTheme.typography.labelLarge,
                color = extras.secondaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 6.dp,
                ),
            )
            Text(
                text = "默认都关；只写本机、不上传。正文排查开后，楼层菜单会出现「保存转码正文」。",
                style = MaterialTheme.typography.labelLarge,
                color = extras.tertiaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 8.dp,
                ),
            )
            NgaFilledGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = NgaDimens.groupRowMinHeight)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "正文排查（转码正文）",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = rawDumpEnabled,
                        onCheckedChange = { on ->
                            scope.launch { settingsRepo.setContentRawDumpEnabled(on) }
                        },
                    )
                }
                NgaGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = NgaDimens.groupRowMinHeight)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "崩溃报告",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = { on ->
                            scope.launch {
                                settingsRepo.setCrashReportEnabled(on)
                                CrashReportInstaller.apply(on, crashStore)
                                reload()
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(NgaDimens.sectionGap))
            Text(
                text = "本机报告",
                style = MaterialTheme.typography.labelLarge,
                color = extras.secondaryLabel,
                modifier = Modifier.padding(
                    start = NgaDimens.screenCardInset + 4.dp,
                    end = NgaDimens.screenCardInset + 4.dp,
                    bottom = 8.dp,
                ),
            )
            NgaFilledGroup {
                if (reports.isEmpty()) {
                    Text(
                        text = "暂无报告",
                        style = MaterialTheme.typography.bodyLarge,
                        color = extras.secondaryLabel,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                } else {
                    reports.forEachIndexed { index, item ->
                        if (index > 0) NgaGroupDivider()
                        ReportRow(
                            item = item,
                            onShare = {
                                scope.launch {
                                    val text = withContext(Dispatchers.IO) {
                                        crashStore.readText(item.file)
                                    }
                                    if (text.isBlank()) {
                                        snackbar.showSnackbar("报告为空")
                                        return@launch
                                    }
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, item.name)
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(send, "分享崩溃报告"),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            if (reports.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                NgaFilledGroup {
                    TextButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("清除全部报告")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LinkRow(
    title: String,
    onClick: () -> Unit,
) {
    val extras = MaterialTheme.ngaExtra
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NgaDimens.groupRowMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Outlined.OpenInBrowser,
            contentDescription = "浏览器打开",
            tint = extras.tertiaryLabel,
        )
    }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

@Composable
private fun ReportRow(
    item: CrashReportFile,
    onShare: () -> Unit,
) {
    val extras = MaterialTheme.ngaExtra
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = NgaDimens.groupRowMinHeight)
            .clickable(onClick = onShare)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatYmdHms(item.modifiedAtMillis),
                style = MaterialTheme.typography.bodySmall,
                color = extras.secondaryLabel,
            )
        }
        Text(
            text = "分享",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
