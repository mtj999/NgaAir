package com.ngaair.client.data.editor

import com.ngaair.client.data.NgaUrls

/** 站点表情清单：只存名字，图片走 CDN，不打包进 APK。 */
object StickerCatalog {
    data class Sticker(val family: String, val name: String) {
        val bbCode: String get() = "[s:$family:$name]"
        val previewUrl: String get() = resolveUrl(family, name).orEmpty()
    }

    data class Family(val id: String, val label: String, val stickers: List<Sticker>)

    val families: List<Family> by lazy {
        listOf(
            Family("ac", "AC", names("ac", AC)),
            Family("a2", "AC2", names("a2", A2)),
            Family("ng", "NG", names("ng", NG)),
            Family("pst", "潘斯特", names("pst", PST)),
            Family("dt", "小恐龙", names("dt", DT)),
            Family("pg", "企鹅", names("pg", PG)),
        )
    }

    /** 把 `[s:家族:名字]` 解析成 smile CDN 地址；无映射则空。 */
    fun resolveUrl(family: String, name: String): String? {
        val file = fileName(family, name) ?: return null
        return NgaUrls.SMILE_BASE + file
    }

    /**
     * 旧式数字表情 `[s:42]` → ac42.png（与站内 smile 编号一致）。
     * 超出常见 AC 档则空，保留原文。
     */
    fun resolveNumeric(index: Int): String? {
        if (index !in 0..44) return null
        return NgaUrls.SMILE_BASE + "ac$index.png"
    }

    private fun fileName(family: String, name: String): String? {
        val map = when (family.lowercase()) {
            "ac" -> AC_FILES
            "a2" -> A2_FILES
            "pst" -> PST_FILES
            "dt" -> DT_FILES
            "pg" -> PG_FILES
            else -> return null
        }
        return map[name]
    }

    private fun names(family: String, list: List<String>): List<Sticker> =
        list.map { Sticker(family, it) }

    private val AC = listOf(
        "blink", "goodjob", "上", "中枪", "偷笑", "冷", "凌乱", "反对", "吓", "吻",
        "呆", "咦", "哦", "哭", "哭1", "哭笑", "哼", "喘", "喷", "嘲笑",
        "嘲笑1", "囧", "委屈", "心", "忧伤", "怒", "怕", "惊", "愁", "抓狂",
        "抠鼻", "擦汗", "无语", "晕", "汗", "瞎", "羞", "羡慕", "花痴", "茶",
        "衰", "计划通", "赞同", "闪光", "黑枪",
    )

    private val A2 = listOf(
        "goodjob", "诶嘿", "偷笑", "怒", "笑", "那个…", "哦嗬嗬嗬", "舔", "鬼脸", "冷",
        "大哭", "哭", "恨", "中枪", "囧", "你看看你", "doge", "自戳双目", "偷吃", "冷笑",
        "壁咚", "不活了", "不明觉厉", "是在下输了", "你为猴这么", "干杯", "干杯2", "异议", "认真", "你已经死了",
        "你这种人…", "妮可妮可妮", "惊", "抢镜头", "yes", "有何贵干", "病娇", "lucky", "poi", "囧2",
        "威吓", "jojo立", "jojo立2", "jojo立3", "jojo立4", "jojo立5",
    )

    private val NG = listOf(
        "doge", "丧", "别急", "叹气", "吃瓜", "吃饼", "吐舌", "呲牙笑", "呼", "哭",
        "喘", "喷", "困", "大哭", "大惊", "奸笑", "害怕", "寄", "心", "惊",
        "扇笑", "斜眼", "斜眼2", "晕", "晕2", "暴怒", "气愤", "汗", "热", "燃尽",
        "瓜不熟", "瞎", "笑指", "色", "茶", "茶2", "问号", "问号大",
    )

    private val PST = listOf(
        "举手", "亲", "偷笑", "偷笑2", "偷笑3", "傻眼", "傻眼2", "兔子", "发光", "呆",
        "呆2", "呆3", "呕", "呵欠", "哭", "哭2", "哭3", "嘲笑", "基", "宅",
        "安慰", "幸福", "开心", "开心2", "开心3", "怀疑", "怒", "怒2", "怨", "惊吓",
        "惊吓2", "惊呆", "惊呆2", "惊呆3", "惨", "斜眼", "晕", "汗", "泪", "泪2",
        "泪3", "泪4", "满足", "满足2", "火星", "牙疼", "电击", "看戏", "眼袋", "眼镜",
        "笑而不语", "紧张", "美味", "背", "脸红", "脸红2", "腐", "星星眼", "谢", "醉",
        "闷", "闷2", "音乐", "黑脸", "鼻血",
    )

    private val DT = listOf(
        "ROLL", "上", "傲娇", "叉出去", "发光", "呵欠", "哭", "啃古头", "嘲笑", "心",
        "怒", "怒2", "怨", "惊", "惊2", "无语", "星星眼", "星星眼2", "晕", "注意",
        "注意2", "泪", "泪2", "烧", "笑", "笑2", "笑3", "脸红", "药", "衰",
        "鄙视", "闲", "黑脸",
    )

    private val PG = listOf(
        "战斗力", "哈啤", "满分", "衰", "拒绝", "心", "严肃", "吃瓜", "嘣", "嘣2",
        "冻", "谢", "哭", "响指", "转身",
    )

    private val AC_FILES = mapOf(
        "blink" to "ac0.png", "goodjob" to "ac1.png", "上" to "ac2.png", "中枪" to "ac3.png",
        "偷笑" to "ac4.png", "冷" to "ac5.png", "凌乱" to "ac6.png", "反对" to "ac7.png",
        "吓" to "ac8.png", "吻" to "ac9.png", "呆" to "ac10.png", "咦" to "ac11.png",
        "哦" to "ac12.png", "哭" to "ac13.png", "哭1" to "ac14.png", "哭笑" to "ac15.png",
        "哼" to "ac16.png", "喘" to "ac17.png", "喷" to "ac18.png", "嘲笑" to "ac19.png",
        "嘲笑1" to "ac20.png", "囧" to "ac21.png", "委屈" to "ac22.png", "心" to "ac23.png",
        "忧伤" to "ac24.png", "怒" to "ac25.png", "怕" to "ac26.png", "惊" to "ac27.png",
        "愁" to "ac28.png", "抓狂" to "ac29.png", "抠鼻" to "ac30.png", "擦汗" to "ac31.png",
        "无语" to "ac32.png", "晕" to "ac33.png", "汗" to "ac34.png", "瞎" to "ac35.png",
        "羞" to "ac36.png", "羡慕" to "ac37.png", "花痴" to "ac38.png", "茶" to "ac39.png",
        "衰" to "ac40.png", "计划通" to "ac41.png", "赞同" to "ac42.png", "闪光" to "ac43.png",
        "黑枪" to "ac44.png",
    )

    private val A2_FILES = mapOf(
        "goodjob" to "a2_02.png", "诶嘿" to "a2_05.png", "偷笑" to "a2_03.png", "怒" to "a2_04.png",
        "笑" to "a2_07.png", "那个…" to "a2_08.png", "哦嗬嗬嗬" to "a2_09.png", "舔" to "a2_10.png",
        "鬼脸" to "a2_14.png", "冷" to "a2_16.png", "大哭" to "a2_15.png", "哭" to "a2_17.png",
        "恨" to "a2_21.png", "中枪" to "a2_23.png", "囧" to "a2_24.png", "你看看你" to "a2_25.png",
        "doge" to "a2_27.png", "自戳双目" to "a2_28.png", "偷吃" to "a2_30.png", "冷笑" to "a2_31.png",
        "壁咚" to "a2_32.png", "不活了" to "a2_33.png", "不明觉厉" to "a2_36.png",
        "是在下输了" to "a2_51.png", "你为猴这么" to "a2_53.png", "干杯" to "a2_54.png",
        "干杯2" to "a2_55.png", "异议" to "a2_47.png", "认真" to "a2_48.png",
        "你已经死了" to "a2_45.png", "你这种人…" to "a2_49.png", "妮可妮可妮" to "a2_18.png",
        "惊" to "a2_19.png", "抢镜头" to "a2_52.png", "yes" to "a2_26.png",
        "有何贵干" to "a2_11.png", "病娇" to "a2_12.png", "lucky" to "a2_13.png",
        "poi" to "a2_20.png", "囧2" to "a2_22.png", "威吓" to "a2_42.png",
        "jojo立" to "a2_37.png", "jojo立2" to "a2_38.png", "jojo立3" to "a2_39.png",
        "jojo立4" to "a2_41.png", "jojo立5" to "a2_40.png",
    )

    private val PST_FILES = mapOf(
        "举手" to "pt00.png", "亲" to "pt01.png", "偷笑" to "pt02.png", "偷笑2" to "pt03.png",
        "偷笑3" to "pt04.png", "傻眼" to "pt05.png", "傻眼2" to "pt06.png", "兔子" to "pt07.png",
        "发光" to "pt08.png", "呆" to "pt09.png", "呆2" to "pt10.png", "呆3" to "pt11.png",
        "呕" to "pt12.png", "呵欠" to "pt13.png", "哭" to "pt14.png", "哭2" to "pt15.png",
        "哭3" to "pt16.png", "嘲笑" to "pt17.png", "基" to "pt18.png", "宅" to "pt19.png",
        "安慰" to "pt20.png", "幸福" to "pt21.png", "开心" to "pt22.png", "开心2" to "pt23.png",
        "开心3" to "pt24.png", "怀疑" to "pt25.png", "怒" to "pt26.png", "怒2" to "pt27.png",
        "怨" to "pt28.png", "惊吓" to "pt29.png", "惊吓2" to "pt30.png", "惊呆" to "pt31.png",
        "惊呆2" to "pt32.png", "惊呆3" to "pt33.png", "惨" to "pt34.png", "斜眼" to "pt35.png",
        "晕" to "pt36.png", "汗" to "pt37.png", "泪" to "pt38.png", "泪2" to "pt39.png",
        "泪3" to "pt40.png", "泪4" to "pt41.png", "满足" to "pt42.png", "满足2" to "pt43.png",
        "火星" to "pt44.png", "牙疼" to "pt45.png", "电击" to "pt46.png", "看戏" to "pt47.png",
        "眼袋" to "pt48.png", "眼镜" to "pt49.png", "笑而不语" to "pt50.png", "紧张" to "pt51.png",
        "美味" to "pt52.png", "背" to "pt53.png", "脸红" to "pt54.png", "脸红2" to "pt55.png",
        "腐" to "pt56.png", "星星眼" to "pt57.png", "谢" to "pt58.png", "醉" to "pt59.png",
        "闷" to "pt60.png", "闷2" to "pt61.png", "音乐" to "pt62.png", "黑脸" to "pt63.png",
        "鼻血" to "pt64.png",
    )

    private val DT_FILES = mapOf(
        "ROLL" to "dt01.png", "上" to "dt02.png", "傲娇" to "dt03.png", "叉出去" to "dt04.png",
        "发光" to "dt05.png", "呵欠" to "dt06.png", "哭" to "dt07.png", "啃古头" to "dt08.png",
        "嘲笑" to "dt09.png", "心" to "dt10.png", "怒" to "dt11.png", "怒2" to "dt12.png",
        "怨" to "dt13.png", "惊" to "dt14.png", "惊2" to "dt15.png", "无语" to "dt16.png",
        "星星眼" to "dt17.png", "星星眼2" to "dt18.png", "晕" to "dt19.png", "注意" to "dt20.png",
        "注意2" to "dt21.png", "泪" to "dt22.png", "泪2" to "dt23.png", "烧" to "dt24.png",
        "笑" to "dt25.png", "笑2" to "dt26.png", "笑3" to "dt27.png", "脸红" to "dt28.png",
        "药" to "dt29.png", "衰" to "dt30.png", "鄙视" to "dt31.png", "闲" to "dt32.png",
        "黑脸" to "dt33.png",
    )

    private val PG_FILES = mapOf(
        "战斗力" to "pg01.png", "哈啤" to "pg02.png", "满分" to "pg03.png", "衰" to "pg04.png",
        "拒绝" to "pg05.png", "心" to "pg06.png", "严肃" to "pg07.png", "吃瓜" to "pg08.png",
        "嘣" to "pg09.png", "嘣2" to "pg10.png", "冻" to "pg11.png", "谢" to "pg12.png",
        "哭" to "pg13.png", "响指" to "pg14.png", "转身" to "pg15.png",
    )
}
