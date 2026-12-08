package com.ngaair.client.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ngaair.client.data.settings.ReadingFontScale
import com.ngaair.client.ui.theme.ngaExtra
import kotlin.math.roundToInt

/** 字号滑条：拖动只改预览百分比，松手再写入（避免每帧刷 DataStore）。 */
@Composable
fun ReadingFontScaleSheet(
    selected: Float,
    onDismiss: () -> Unit,
    onSelect: (Float) -> Unit,
) {
    var draft by remember { mutableFloatStateOf(ReadingFontScale.coerce(selected)) }
    LaunchedEffect(selected) {
        draft = ReadingFontScale.coerce(selected)
    }
    NgaActionSheet(
        onDismissRequest = onDismiss,
        title = "字号",
        showClose = true,
        contentMaxHeight = 220.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ReadingFontScale.label(draft),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        draft = ReadingFontScale.DEFAULT
                        onSelect(ReadingFontScale.DEFAULT)
                    },
                ) { Text("标准") }
            }
            Slider(
                value = draft,
                onValueChange = { draft = ReadingFontScale.coerce(it) },
                onValueChangeFinished = {
                    onSelect(ReadingFontScale.coerce(draft))
                },
                valueRange = ReadingFontScale.MIN..ReadingFontScale.MAX,
                // 约每 1% 一格，拖动手感稳一点
                steps = ((ReadingFontScale.MAX - ReadingFontScale.MIN) * 100f).roundToInt() - 1,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ReadingFontScale.label(ReadingFontScale.MIN),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.ngaExtra.tertiaryLabel,
                )
                Text(
                    text = ReadingFontScale.label(ReadingFontScale.MAX),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.ngaExtra.tertiaryLabel,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
