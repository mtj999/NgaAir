package com.ngaair.client.data.topic

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * TEMP_DEBUG_RAW_DUMP — 临时排查用；入口由隐私设置「正文排查」开关控制（默认关）。
 * 「保存转码正文」：每楼一份进子目录，并重写汇总.md；可连存多楼再一次排查。
 * 路径：…/files/转码正文/tid*_lou*_pid*.md + 汇总.md
 *
 * 作者说「不用转码正文了」时按标记删干净：
 * - 本文件 FloorRawDebugStore.kt
 * - TopicFloorViews 中 TEMP_DEBUG_RAW_DUMP 菜单/对话框
 * - Settings 中 contentRawDumpEnabled + 隐私页开关
 * - 根目录 !拉取转码正文.ps1
 * - D:\nga\转码正文\、转码正文.md、post_raw_pull\（产物）
 * 保留：post_corpus 语料单测、PostContentInspect（正式回归共用）
 */
object FloorRawDebugStore {

    const val DIR_NAME = "转码正文"
    const val SUMMARY_NAME = "汇总.md"

    data class SaveResult(
        val file: File,
        val summary: File,
        val count: Int,
    )

    fun buildReport(tid: String, floor: TopicFloor): String {
        val raw = floor.contentRaw
        val afterBr = com.ngaair.client.data.HtmlBreaks.brToNewlines(raw)
        val visible = afterBr.replace("\r", "").replace("\n", "↵\n")
        val blocks = PostContentParser.parse(raw)
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())
        return buildString {
            appendLine("=== meta ===")
            appendLine("tid=${tid.trim()}")
            appendLine("pid=${floor.pid}")
            appendLine("lou=${floor.lou}")
            appendLine("savedAt=$time")
            appendLine()
            appendLine("=== contentRaw ===")
            appendLine(raw)
            appendLine()
            appendLine("=== HtmlBreaks.brToNewlines（↵=换行）===")
            appendLine(visible)
            appendLine()
            appendLine("=== ubbTagsSeen ===")
            appendLine(PostContentInspect.formatTagsSeen(raw))
            appendLine()
            appendLine("=== parseFlatten ===")
            appendLine(PostContentInspect.flatten(blocks))
            appendLine()
            appendLine("=== parseShape ===")
            append(PostContentInspect.shape(blocks))
        }
    }

    private fun dir(context: Context): File {
        val root = context.applicationContext.getExternalFilesDir(null)
            ?: context.applicationContext.filesDir
        return File(root, DIR_NAME).also { if (!it.exists()) it.mkdirs() }
    }

    private fun pieceName(tid: String, floor: TopicFloor): String {
        val t = tid.trim().ifBlank { "0" }.replace(Regex("""[^\w\-.]"""), "_")
        val p = floor.pid.trim().ifBlank { "0" }.replace(Regex("""[^\w\-.]"""), "_")
        return "tid${t}_lou${floor.lou}_pid${p}.md"
    }

    /**
     * 写入本楼一份（同 tid+lou+pid 再存会覆盖该份）；并重写汇总.md 拼上目录内全部。
     */
    fun save(context: Context, tid: String, floor: TopicFloor): SaveResult {
        val report = buildReport(tid, floor)
        val folder = dir(context)
        val file = File(folder, pieceName(tid, floor))
        file.writeText(report, Charsets.UTF_8)
        val summary = rewriteSummary(folder)
        val count = folder.listFiles { f -> f.isFile && f.name.endsWith(".md") && f.name != SUMMARY_NAME }
            ?.size ?: 0
        return SaveResult(file = file, summary = summary, count = count)
    }

    private fun rewriteSummary(folder: File): File {
        val pieces = folder.listFiles { f ->
            f.isFile && f.name.endsWith(".md") && f.name != SUMMARY_NAME
        }?.sortedBy { it.name }.orEmpty()
        val body = buildString {
            appendLine("=== 汇总 ${pieces.size} 份 ===")
            appendLine(
                "savedAt=${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())}",
            )
            appendLine()
            for (piece in pieces) {
                appendLine("######## FILE ${piece.name} ########")
                appendLine(piece.readText(Charsets.UTF_8).trimEnd())
                appendLine()
            }
        }
        val summary = File(folder, SUMMARY_NAME)
        summary.writeText(body, Charsets.UTF_8)
        return summary
    }
}
