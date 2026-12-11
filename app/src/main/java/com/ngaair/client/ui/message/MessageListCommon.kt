package com.ngaair.client.ui.message

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ngaair.client.data.message.PrivateMessageSummary
import com.ngaair.client.ui.theme.ngaExtra
import com.ngaair.client.ui.util.formatRelativeTime

internal fun PrivateMessageSummary.rowTitle(selfUid: String, selfName: String = ""): String =
    peerName(selfUid, selfName)

internal fun PrivateMessageSummary.rowTime(): String =
    formatRelativeTime(lastModifySec.takeIf { it > 0 } ?: timeSec)

/** 列表底栏「加载更多」；loading 时不可点。 */
@Composable
internal fun MessageLoadMoreRow(
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = if (loading) "加载中…" else "加载更多 >>",
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !loading, onClick = onClick)
            .padding(vertical = 14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.ngaExtra.titleBlue,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Medium,
    )
}
