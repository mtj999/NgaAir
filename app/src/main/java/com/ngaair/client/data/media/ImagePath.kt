package com.ngaair.client.data.media

/** 附件/预览路径是否像图片（列表摘要与预览 API 共用）。 */
object ImagePath {
    val EXT: Regex = Regex(
        """\.(jpe?g|png|gif|webp)(\?.*)?$""",
        RegexOption.IGNORE_CASE,
    )

    fun looksLikeImage(path: String): Boolean =
        path.isNotBlank() && EXT.containsMatchIn(path)
}
