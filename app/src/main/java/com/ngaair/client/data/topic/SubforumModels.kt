package com.ngaair.client.data.topic

import com.ngaair.client.data.forum.Forum

/**
 * 父版下的子版块 / 合集项。
 * [selected]：开 = 父版主题列表显示该子版帖子。
 */
data class SubforumItem(
    val forum: Forum,
    val filterId: String = "",
    val attributes: Long = 0L,
    val selected: Boolean = false,
    val filterable: Boolean = false,
    val isCollection: Boolean = false,
) {
    val name: String get() = forum.name
    val key: String get() = forum.key
}
