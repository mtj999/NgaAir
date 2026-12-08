package com.ngaair.client.data.topic

/** 主题收藏夹。id 空串表示默认夹（thread.php?favor=）。 */
data class TopicFavorFolder(
    val id: String,
    val name: String,
    val topicCount: Int = 0,
    val isDefault: Boolean = false,
)
