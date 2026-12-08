package com.ngaair.client.data.topic

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * 怪帖语料金标：classpath 下 post_corpus 目录的 ubb 片段。
 * 新增 BUG → 丢片段进语料 → 登记 must → 改解析 → 跑本类。
 */
@RunWith(Parameterized::class)
class PostContentCorpusTest(
    private val caseId: String,
    private val resource: String,
    private val mustContain: List<String>,
    private val mustNotContain: List<String>,
) {

    @Test
    fun corpus_must_contain_and_not_leak() {
        val raw = PostContentCorpus.loadUbb(resource)
        val blocks = PostContentParser.parse(raw)
        val plain = PostContentCorpus.flatten(blocks)
        for (needle in mustContain) {
            assertTrue(
                "[$caseId] missing «$needle» in ${plain.take(240)}… shape=${PostContentCorpus.shape(blocks)}",
                plain.contains(needle),
            )
        }
        for (bad in mustNotContain) {
            assertFalse(
                "[$caseId] leaked «$bad» in $plain",
                plain.contains(bad, ignoreCase = true),
            )
        }
    }

    companion object {
        data class Case(
            val id: String,
            val resource: String,
            val mustContain: List<String>,
            val mustNotContain: List<String> = emptyList(),
        )

        private val CASES = listOf(
            Case(
                id = "42700039_spiral",
                resource = "tid_42700039_spiral.ubb",
                mustContain = listOf("动画一", "动画二：螺旋", "阿基米德", "动画三", "t <= 3"),
            ),
            Case(
                id = "36465807_table_tr10",
                resource = "tid_36465807_table_tr10.ubb",
                mustContain = listOf(
                    "喊话效果",
                    "标记+名字+光环剩余时间",
                    "声音效果",
                    "位子(左中右)+ 光环剩余时间",
                ),
            ),
            Case(
                id = "46039513_plugin_table",
                resource = "tid_46039513_plugin_table.ubb",
                mustContain = listOf(
                    "可以使用的插件，完全适配或者部分适配",
                    "分类", "插件名称", "更新状态", "功能描述",
                    "NDui", "已更新最新", "HandyNotes", "地图标记",
                ),
            ),
            Case(
                id = "6532472_nested_list",
                resource = "tid_6532472_nested_list.ubb",
                mustContain = listOf("常用的Lua文件", "Settings.lua", "插件列表"),
                mustNotContain = listOf("[/list]", "[list]"),
            ),
            Case(
                id = "36237809_orphan_code",
                resource = "tid_36237809_orphan_code.ubb",
                mustContain = listOf("BW的倒数设置", "local x = 1"),
                mustNotContain = listOf("[/code]", "[/quote]"),
            ),
            Case(
                id = "18364317_size_h",
                resource = "tid_18364317_size_h.ubb",
                mustContain = listOf("其他插件"),
                mustNotContain = listOf("[/size]", "[size"),
            ),
            Case(
                id = "43494269_adjacent_url",
                resource = "tid_43494269_adjacent_url.ubb",
                mustContain = listOf("Curse 178镜像站分流下载"),
                mustNotContain = listOf("Curse178"),
            ),
            Case(
                id = "41367286_flash_video",
                resource = "tid_41367286_flash_video.ubb",
                mustContain = listOf("前", "后", "[video]"),
                mustNotContain = listOf("gif.mp4"),
            ),
            Case(
                id = "24919202_hr_equals",
                resource = "tid_24919202_hr_equals.ubb",
                mustContain = listOf("CVar", "nameplateMotion", "其他", "正文", "Core 文件"),
                mustNotContain = listOf("======", "==="),
            ),
            Case(
                id = "28556705_pm_link",
                resource = "tid_28556705_pm_link.ubb",
                mustContain = listOf("点击这里给我发送私信"),
            ),
            Case(
                id = "6532472_numeric_smile",
                resource = "tid_6532472_numeric_smile.ubb",
                mustContain = listOf("[sticker]", "特别声明"),
                mustNotContain = listOf("[s:42]"),
            ),
            Case(
                id = "34053506_equals_title",
                resource = "tid_34053506_equals_title.ubb",
                mustContain = listOf("1. alaChat", "2. DamageEx", "3. MBB", "最新下载"),
                mustNotContain = listOf("==="),
            ),
            Case(
                id = "47764951_pure_equals",
                resource = "tid_47764951_pure_equals.ubb",
                mustContain = listOf("TinyInspect2026.10.24", "修复CPU"),
                mustNotContain = listOf("====", "==="),
            ),
            Case(
                id = "46106506_list_color",
                resource = "tid_46106506_list_color.ubb",
                mustContain = listOf(
                    "2026.12.03", "2026.12.01", "2026.11.19",
                    "2026.11.13", "2026.11.11", "2026.11.05",
                ),
            ),
            Case(
                id = "28780037_board_header",
                resource = "tid_28780037_board_header.ubb",
                mustContain = listOf(
                    "本版公告", "基础教程", "nGay's UI club",
                    "版务相关", "常用链接", "请尊重作者版权", "排版手册",
                ),
            ),
            Case(
                id = "17326655_board_header",
                resource = "tid_17326655_board_header.ubb",
                mustContain = listOf(
                    "天涯旅店", "萌新休闲", "攻略指引", "版块指南",
                    "版主提示", "通用版规",
                ),
                mustNotContain = listOf("[/td]", "[table]", "[randomblock]"),
            ),
            Case(
                id = "unknown_tag_literal",
                resource = "unknown_tag_literal.ubb",
                mustContain = listOf("前", "[foo]", "中间内容", "[/foo]", "后"),
            ),
            Case(
                id = "3632086_url_img",
                resource = "tid_3632086_url_img.ubb",
                mustContain = listOf("[img]"),
                mustNotContain = listOf("[url", "[/url]", "[/r]"),
            ),
            Case(
                id = "34318074_list_quote",
                resource = "tid_34318074_list_quote.ubb",
                mustContain = listOf(
                    "背包/银行闪一下没了?",
                    "自动售卖灰色物品",
                    "设定在哪里?",
                    "有两种可能",
                ),
                mustNotContain = listOf("[list]", "[*]", "[/list]"),
            ),
            Case(
                id = "46281589_u_equals",
                resource = "tid_46281589_u_equals.ubb",
                mustContain = listOf("下载", "某易DD平台", "前文", "后文"),
                mustNotContain = listOf("======", "==="),
            ),
            Case(
                id = "47754053_b_equals_title",
                resource = "tid_47754053_b_equals_title.ubb",
                mustContain = listOf(
                    "已更新适配无限服~",
                    "主要功能",
                    "具体可以参考视频演示",
                    "安装说明",
                    "祝大家玩得开心",
                ),
                mustNotContain = listOf("======", "==="),
            ),
            Case(
                id = "43015886_equals_date",
                resource = "tid_43015886_equals_date.ubb",
                mustContain = listOf(
                    "2025-03-19 11:11",
                    "2025-04-01 19:02",
                    "2025-11-11 17:12",
                    "增加插件版",
                    "11.2.5之后有时候修改后无法保存",
                ),
                mustNotContain = listOf("======", "==="),
            ),
            Case(
                id = "43009225_collapse_history",
                resource = "tid_43009225_collapse_history.ubb",
                mustContain = listOf(
                    "更新 Ver 3.2",
                    "更新 Ver 3.1",
                    "更新 Ver 3.0",
                    "更新 Ver 2.0",
                    "正式服、巫妖王之怒",
                    "新增恢复模式",
                    "巫妖王之怒",
                ),
                mustNotContain = listOf("[color", "[/color]", "[del]", "[/del]", "[b]", "[/b]"),
            ),
            Case(
                id = "8381804_font",
                resource = "tid_8381804_font.ubb",
                mustContain = listOf("特别感谢各位原作者", "插件整合了Masterplan", "[img]"),
                mustNotContain = listOf("[font", "[/font]"),
            ),
            Case(
                id = "45375610_crossed_size",
                resource = "tid_45375610_crossed_size.ubb",
                mustContain = listOf(
                    "选用地图内嵌的隶书字体",
                    "需要Anyfont插件支持",
                    "如果不喜欢",
                    "请直接忽略这个插件",
                ),
                mustNotContain = listOf("[/size]", "[size", "[/color]", "[color"),
            ),
            Case(
                id = "album_paths",
                resource = "album_paths.ubb",
                mustContain = listOf(
                    "功能介绍",
                    "点进去自己看",
                    "[img][img][img][img][img][img]",
                    "后文",
                ),
                mustNotContain = listOf("[album", "[/album]", "51c41aafd1bd2"),
            ),
            Case(
                id = "outer_color_url",
                resource = "outer_color_url.ubb",
                mustContain = listOf(
                    "WLK版本DEX插件：",
                    "https://wws.lanzoul.com/ilYCM0cgtabe",
                    "21MB主字体详细介绍",
                ),
                mustNotContain = listOf("[color", "[/color]", "[url", "[/url]"),
            ),
        )

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data(): Collection<Array<Any>> =
            CASES.map { c ->
                arrayOf(c.id, c.resource, c.mustContain, c.mustNotContain)
            }
    }
}
