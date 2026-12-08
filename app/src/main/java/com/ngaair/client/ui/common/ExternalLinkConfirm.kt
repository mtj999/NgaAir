package com.ngaair.client.ui.common

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.ngaair.client.data.NgaInternalLinks
import com.ngaair.client.ui.theme.ngaExtra

/** 正文等处打开 http(s) 链接时走此外开（含外站确认）。 */
val LocalOpenBrowseUrl = compositionLocalOf<(String) -> Unit> { {} }

/**
 * 提供 [LocalOpenBrowseUrl]：站内域名直接外开，外站先确认。
 */
@Composable
fun ProvideBrowseUrlHandler(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<String?>(null) }

    pending?.let { url ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("打开外站链接") },
            text = {
                Text(
                    text = "即将离开本应用访问：\n${NgaInternalLinks.displayHost(url)}\n\n确定继续？",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.ngaExtra.secondaryLabel,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val go = url
                        pending = null
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(go)))
                        }
                    },
                ) {
                    Text("访问", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("取消") }
            },
        )
    }

    val openUrl: (String) -> Unit = { raw ->
        val url = raw.trim()
        if (url.isNotEmpty()) {
            if (NgaInternalLinks.needsExternalConfirm(url)) {
                pending = url
            } else {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        }
    }

    CompositionLocalProvider(LocalOpenBrowseUrl provides openUrl, content = content)
}
