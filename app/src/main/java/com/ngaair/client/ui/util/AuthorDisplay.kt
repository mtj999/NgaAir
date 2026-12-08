package com.ngaair.client.ui.util

/** 列表/详情展示用作者名：站点匿名号 `#anony_…` 收成【匿名】。 */
fun displayAuthorName(raw: String): String {
    val name = raw.trim()
    if (name.isEmpty()) return "【匿名】"
    val key = if (name.startsWith('#')) name.substring(1) else name
    if (key.startsWith("anony_", ignoreCase = true)) return "【匿名】"
    return name
}
