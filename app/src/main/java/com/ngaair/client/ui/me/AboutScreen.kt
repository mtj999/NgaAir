package com.ngaair.client.ui.me

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ngaair.client.BuildConfig
import com.ngaair.client.ui.common.NgaFilledGroup
import com.ngaair.client.ui.common.NgaGroupDivider
import com.ngaair.client.ui.common.NgaScaffoldContentWindowInsets
import com.ngaair.client.ui.common.NgaTopAppBar
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

private const val FEEDBACK_EMAIL = "2579715@qq.com"
private const val AFDIAN_URL = "https://ifdian.net/a/PremadeGroupBoard"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val extras = MaterialTheme.ngaExtra

    Scaffold(
        contentWindowInsets = NgaScaffoldContentWindowInsets,
        topBar = {
            NgaTopAppBar(
                title = { Text("关于") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        containerColor = extras.groupedBackground,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(vertical = 20.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                Text(
                    text = "NgaAir",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "版本 ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "面向 bbs.nga.cn 的自研阅读客户端。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }

            Spacer(Modifier.height(20.dp))
            NgaFilledGroup {
                AboutEntry(
                    title = "爱发电",
                    subtitle = "反馈 / 赞助",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(AFDIAN_URL)),
                            )
                        }
                    },
                )
                NgaGroupDivider()
                AboutEntry(
                    title = "发邮件反馈",
                    subtitle = FEEDBACK_EMAIL,
                    onClick = {
                        val subject = Uri.encode("NgaAir 反馈 (${BuildConfig.VERSION_NAME})")
                        val mailto = Uri.parse("mailto:$FEEDBACK_EMAIL?subject=$subject")
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, mailto))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AboutEntry(
    title: String,
    subtitle: String,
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = extras.secondaryLabel,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = extras.tertiaryLabel,
        )
    }
}
