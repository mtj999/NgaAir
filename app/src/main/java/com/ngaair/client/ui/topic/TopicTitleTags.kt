package com.ngaair.client.ui.topic

/** 标题开头连续 `[标签]` 与剩余正文。中间出现的方括号不算标签。 */
data class TopicTitleParts(
    val tags: List<String>,
    val body: String,
)

fun splitTopicTitleTags(title: String): TopicTitleParts {
    if (title.isEmpty()) return TopicTitleParts(emptyList(), title)
    val tags = ArrayList<String>(4)
    var i = 0
    // 开头连续 [标签]，标签之间允许空格：`[A][B]` / `[A] [B] [C]正文`
    while (i < title.length) {
        while (i < title.length && title[i].isWhitespace()) i++
        if (i >= title.length || title[i] != '[') break
        val end = title.indexOf(']', startIndex = i + 1)
        if (end < 0) break
        val inner = title.substring(i + 1, end).trim()
        // 空、嵌套方括号、或像 [b]/[url=…] 这类不当标题标签
        if (inner.isEmpty() || inner.indexOf('[') >= 0 || inner.indexOf('=') >= 0) break
        tags += inner
        i = end + 1
    }
    if (tags.isEmpty()) return TopicTitleParts(emptyList(), title)
    return TopicTitleParts(tags = tags, body = title.substring(i).trimStart())
}

/** 列表第一行：板块名 + `#标签`（空格分隔，无圆点），空则空串。 */
fun buildTopicMetaLine(forumName: String, tags: List<String>): String {
    if (forumName.isBlank() && tags.isEmpty()) return ""
    return buildString {
        val name = forumName.trim()
        if (name.isNotEmpty()) append(name)
        tags.forEach { tag ->
            if (isNotEmpty()) append(' ')
            append('#')
            append(tag)
        }
    }
}
