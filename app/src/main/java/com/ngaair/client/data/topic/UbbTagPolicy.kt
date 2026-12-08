package com.ngaair.client.data.topic

/**
 * UBB 标签三分法（固定要求 §1.10）。
 *
 * - [Handle]：已支持，走 Parser 块/行内逻辑
 * - [Peel]：故意剥壳（须有语料 mustNotContain 作证）
 * - [Unknown]：未登记 → **字面露出**开/闭标签，内层继续解析；禁止默默扔掉
 */
enum class UbbTagKind {
    Handle,
    Peel,
    Unknown,
}

object UbbTagPolicy {

    private val handle: Set<String> = setOf(
        // 块
        "img", "flash", "album", "quote", "table", "collapse", "code", "list", "hr",
        "h", "headline", "align", "l", "r",
        // 行内 / 可包块
        "b", "i", "u", "del", "color", "size", "font", "title",
        "url", "tid", "pid", "uid", "at", "sup", "sub", "attach",
    )

    /** 故意忽略外壳；新增须补语料 mustNotContain。 */
    private val peel: Set<String> = setOf(
        "randomblock",
    )

    fun kind(tag: String): UbbTagKind {
        val t = tag.lowercase()
        return when {
            t in handle -> UbbTagKind.Handle
            t in peel -> UbbTagKind.Peel
            else -> UbbTagKind.Unknown
        }
    }

    fun isHandle(tag: String): Boolean = kind(tag) == UbbTagKind.Handle
    fun isPeel(tag: String): Boolean = kind(tag) == UbbTagKind.Peel
}
