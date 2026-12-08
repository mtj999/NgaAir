package com.ngaair.client.ui.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil.request.ImageRequest

/**
 * 带解码边长上限的 Coil 请求，避免头像/表情等小图按原图像素进内存。
 */
object NgaImageRequests {
    fun sized(
        context: Context,
        data: Any?,
        sizePx: Int,
    ): ImageRequest {
        return ImageRequest.Builder(context)
            .data(data)
            .size(sizePx.coerceAtLeast(1))
            .crossfade(false)
            .build()
    }
}

/** 按显示边长（dp）限制解码像素，xxxhdpi 下约 dp×4。 */
@Composable
fun rememberSizedImageRequest(
    data: Any?,
    displayDp: Dp,
    minPx: Int = 32,
    maxPx: Int = 256,
): ImageRequest {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) {
        displayDp.roundToPx().coerceIn(minPx, maxPx)
    }
    return remember(data, sizePx) {
        NgaImageRequests.sized(context, data, sizePx)
    }
}
