package com.ngaair.client.ui.topic

import androidx.compose.ui.graphics.Color

/**
 * NGA `[color=name|#hex]` 色名表（单点）。
 * 缺色名 → 在此加一行；支持 `#RGB` / `#RRGGBB` / `#AARRGGBB`。
 */
object PostContentColors {

    private val named: Map<String, Color> = mapOf(
        "skyblue" to Color(0xFF87CEEB),
        "royalblue" to Color(0xFF4169E1),
        "blue" to Color(0xFF0066BB),
        "darkblue" to Color(0xFF00008B),
        "orange" to Color(0xFFA06700),
        "orangered" to Color(0xFFFF4500),
        "crimson" to Color(0xFFDC143C),
        "red" to Color(0xFFDD0000),
        "firebrick" to Color(0xFFB22222),
        "darkred" to Color(0xFF8B0000),
        "green" to Color(0xFF3D9F0E),
        "limegreen" to Color(0xFF32CD32),
        "seagreen" to Color(0xFF2E8B57),
        "teal" to Color(0xFF008080),
        "deeppink" to Color(0xFFFF1493),
        "tomato" to Color(0xFFFF6347),
        "coral" to Color(0xFFFF7F50),
        "purple" to Color(0xFF800080),
        "indigo" to Color(0xFF4B0082),
        "burlywood" to Color(0xFFDEB887),
        "sandybrown" to Color(0xFFF4A460),
        "chocolate" to Color(0xFFD2691E),
        "sienna" to Color(0xFFA0522D),
        "silver" to Color(0xFF888888),
        "gray" to Color(0xFF888888),
        "grey" to Color(0xFF888888),
        "black" to Color(0xFF111111),
        "white" to Color(0xFFFFFFFF),
        "火红" to Color(0xFFDA2C2C),
        "深蓝" to Color(0xFF0066BB),
        "皇家蓝" to Color(0xFF4169E1),
        "绿色" to Color(0xFF3D9F0E),
        "橙" to Color(0xFFA06700),
        "银" to Color(0xFF888888),
        "紫" to Color(0xFF800080),
        "深蓝绿" to Color(0xFF008080),
        "黑" to Color(0xFF111111),
        "白" to Color(0xFFFFFFFF),
    )

    fun resolve(name: String?): Color? {
        if (name.isNullOrBlank()) return null
        val n = name.trim().lowercase()
        named[n]?.let { return it }
        if (!n.startsWith("#")) return null
        val hex = n.substring(1)
        return when (hex.length) {
            3 -> {
                val r = hex[0].digitToIntOrNull(16) ?: return null
                val g = hex[1].digitToIntOrNull(16) ?: return null
                val b = hex[2].digitToIntOrNull(16) ?: return null
                Color(red = (r * 17) / 255f, green = (g * 17) / 255f, blue = (b * 17) / 255f)
            }
            6 -> hex.toLongOrNull(16)?.let { Color(0xFF000000L or it) }
            8 -> hex.toLongOrNull(16)?.let { Color(it) }
            else -> null
        }
    }
}
