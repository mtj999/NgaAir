package com.ngaair.client.data.settings

/** 外观三档：浅色（白）/ 论坛原始黄 / 深色。主题色以后再开放调节。 */
enum class ThemeMode(val label: String) {
    LIGHT("浅色"),
    FORUM("原始黄色"),
    DARK("深色"),
    ;

    companion object {
        fun fromStorage(raw: String?): ThemeMode {
            return when (raw) {
                LIGHT.name -> LIGHT
                FORUM.name -> FORUM
                DARK.name -> DARK
                // 旧「跟随系统」等未知值 → 默认浅色
                else -> LIGHT
            }
        }
    }
}
