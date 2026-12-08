package com.ngaair.client.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ngaair.client.ui.theme.NgaCardShape
import com.ngaair.client.ui.theme.NgaDimens
import com.ngaair.client.ui.theme.ngaExtra

/** 无下划线/描边的填充输入框色（容器用 cardFill）。 */
@Composable
fun ngaFilledFieldColors(): TextFieldColors {
    val fill = MaterialTheme.ngaExtra.cardFill
    return TextFieldDefaults.colors(
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        disabledContainerColor = fill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
    )
}

/**
 * 填充圆角分组（设置 / 我的）：无描边，填色 [ngaExtra.cardFill]。
 */
@Composable
fun NgaFilledGroup(
    modifier: Modifier = Modifier,
    horizontalInset: Dp = NgaDimens.screenCardInset,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset)
            .clip(NgaCardShape)
            .background(MaterialTheme.ngaExtra.cardFill),
        content = content,
    )
}

/**
 * 圆角填充块（引用 / 折叠等）：无描边。
 */
@Composable
fun NgaOutlinedCard(
    modifier: Modifier = Modifier,
    fill: Color = MaterialTheme.ngaExtra.cardFill,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(NgaCardShape)
            .background(fill)
            .padding(12.dp),
        content = content,
    )
}

@Composable
fun NgaGroupDivider(startInset: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startInset),
        thickness = NgaDimens.hairline,
        color = MaterialTheme.ngaExtra.separator,
    )
}
