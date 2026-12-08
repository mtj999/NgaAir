package com.ngaair.client.data.forum

import org.json.JSONArray
import org.json.JSONObject

/** 解析站点版块目录 JSON（app_api home/category）。 */
object ForumCatalogParser {

    fun parse(jsonText: String): ForumCatalog {
        val root = JSONObject(jsonText)
        val code = root.optInt("code", -1)
        if (code != 0) {
            val msg = root.optString("msg").ifBlank { "版块目录返回异常 ($code)" }
            throw IllegalStateException(msg)
        }
        val iconBase = ForumIcons.normalizeBase(root.optString("forum_icon_pre"))
        val result = root.optJSONArray("result") ?: JSONArray()
        val categories = buildList {
            for (i in 0 until result.length()) {
                val catObj = result.optJSONObject(i) ?: continue
                val groupsArr = catObj.optJSONArray("groups") ?: JSONArray()
                val groups = buildList {
                    for (g in 0 until groupsArr.length()) {
                        val groupObj = groupsArr.optJSONObject(g) ?: continue
                        val forumsArr = groupObj.optJSONArray("forums") ?: JSONArray()
                        val forums = buildList {
                            for (f in 0 until forumsArr.length()) {
                                val forumObj = forumsArr.optJSONObject(f) ?: continue
                                parseForum(forumObj, iconBase)?.let { add(it) }
                            }
                        }
                        if (forums.isEmpty()) continue
                        add(
                            ForumGroup(
                                name = groupObj.optString("name").ifBlank { "未命名分组" },
                                forums = forums,
                            ),
                        )
                    }
                }
                if (groups.isEmpty()) continue
                val name = catObj.optString("name").ifBlank { "未命名分类" }
                val rawKey = catObj.optString("_id").trim()
                    .ifBlank { scalarToString(catObj.opt("id")).orEmpty() }
                // 接口里各大类 id 常全部为 0，不能当唯一键
                val navKey = when {
                    rawKey.isNotBlank() && rawKey != "0" -> rawKey
                    else -> name
                }
                add(
                    ForumCategory(
                        id = scalarToString(catObj.opt("id")).orEmpty(),
                        key = navKey,
                        name = name,
                        groups = groups,
                    ),
                )
            }
        }
        return ForumCatalog(categories = categories, iconBase = iconBase)
    }

    fun parseForum(obj: JSONObject, iconBase: String = ForumIcons.DEFAULT_BASE): Forum? {
        val name = obj.optString("name").trim()
        if (name.isEmpty()) return null
        val stid = scalarToString(obj.opt("stid"))?.takeIf { it != "0" }
        val rawFid = scalarToString(obj.opt("fid"))
        val rawId = scalarToString(obj.opt("id"))
        // 有 stid 时不要用 id 冒充 fid，避免合集键冲突
        val fid = rawFid ?: if (stid == null) rawId else null
        if (fid.isNullOrBlank() && stid.isNullOrBlank()) return null
        val iconField = obj.optString("icon").trim().takeIf { it.isNotEmpty() }
        val iconId = ForumIcons.resolveIconId(
            icon = iconField,
            id = rawId,
            fid = fid,
            stid = stid,
        )
        val info = obj.optString("info").trim()
            .ifBlank { obj.optString("nameS").trim() }
        return Forum(
            fid = fid?.takeIf { it.isNotBlank() },
            stid = stid,
            name = name,
            info = info,
            iconUrl = ForumIcons.urlOrPlaceholder(iconId, iconBase),
        )
    }

    private fun scalarToString(value: Any?): String? {
        return when (value) {
            null, JSONObject.NULL -> null
            is Number -> {
                val asLong = value.toLong()
                if (asLong.toDouble() == value.toDouble()) asLong.toString() else value.toString()
            }
            is String -> value.trim().takeIf { it.isNotEmpty() }
            else -> value.toString().trim().takeIf { it.isNotEmpty() }
        }
    }
}
