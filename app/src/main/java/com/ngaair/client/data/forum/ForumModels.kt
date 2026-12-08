package com.ngaair.client.data.forum

/** 单个版块（含合集/子版）。 */
data class Forum(
    val fid: String? = null,
    val stid: String? = null,
    val name: String,
    val info: String = "",
    val iconUrl: String? = null,
) {
    /** 收藏与列表去重用的稳定键。 */
    val key: String
        get() = when {
            !stid.isNullOrBlank() && stid != "0" -> "stid:$stid"
            !fid.isNullOrBlank() -> "fid:$fid"
            else -> "name:$name"
        }

    /** 用目录补全图标/简介；仍无图标时按 fid/stid 拼 CDN 地址（展示层可再退占位图）。 */
    fun enrichFrom(catalog: ForumCatalog?): Forum {
        if (!iconUrl.isNullOrBlank() && info.isNotBlank()) return this
        val fromCatalog = catalog?.findByKey(key)
        val resolvedIcon = iconUrl?.takeIf { it.isNotBlank() }
            ?: fromCatalog?.iconUrl?.takeIf { it.isNotBlank() }
            ?: ForumIcons.urlOrPlaceholder(
                ForumIcons.resolveIconId(
                    icon = null,
                    id = null,
                    fid = fid,
                    stid = stid,
                ),
            )
        return copy(
            info = info.ifBlank { fromCatalog?.info.orEmpty() },
            iconUrl = resolvedIcon,
        )
    }
}

data class ForumGroup(
    val name: String,
    val forums: List<Forum>,
)

data class ForumCategory(
    val id: String,
    /** 站点侧栏唯一键（如 wow / mobi）；数字 id 在接口里经常全是 0。 */
    val key: String,
    val name: String,
    val groups: List<ForumGroup>,
) {
    /** 左侧导航选中用的稳定唯一键。 */
    val navKey: String
        get() = key.ifBlank { name.ifBlank { id } }
}

data class ForumCatalog(
    val categories: List<ForumCategory>,
    val iconBase: String = ForumIcons.DEFAULT_BASE,
) {
    val allForums: List<Forum> by lazy {
        categories.flatMap { cat ->
            cat.groups.flatMap { it.forums }
        }.distinctBy { it.key }
    }

    fun findByKey(key: String): Forum? = allForums.firstOrNull { it.key == key }

    fun iconUrls(): List<String> =
        allForums.mapNotNull { forum ->
            forum.iconUrl?.trim()?.takeIf { it.isNotEmpty() }
        }.distinct()
}

