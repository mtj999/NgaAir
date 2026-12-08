package com.ngaair.client.data.crash

import android.content.Context
import android.os.Build
import com.ngaair.client.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CrashReportFile(
    val file: File,
    val name: String,
    val modifiedAtMillis: Long,
    val sizeBytes: Long,
)

/** 本地崩溃报告目录：仅落盘，不上网。 */
class CrashReportStore(context: Context) {
    private val dir: File =
        File(context.applicationContext.filesDir, DIR_NAME).also { it.mkdirs() }

    fun listReports(): List<CrashReportFile> {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }.orEmpty()
        return files
            .map {
                CrashReportFile(
                    file = it,
                    name = it.name,
                    modifiedAtMillis = it.lastModified(),
                    sizeBytes = it.length().coerceAtLeast(0L),
                )
            }
            .sortedByDescending { it.modifiedAtMillis }
    }

    fun readText(file: File): String {
        if (!file.exists() || !isUnderDir(file)) return ""
        return runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
    }

    fun clearAll() {
        dir.listFiles()?.forEach { child ->
            if (child.isFile) child.delete()
        }
    }

    fun writeCrash(throwable: Throwable, threadName: String) {
        dir.mkdirs()
        val stamp = FILE_TIME_FMT.format(Date())
        val file = File(dir, "crash_$stamp.txt")
        val body = buildString {
            appendLine("time=$stamp")
            appendLine("thread=$threadName")
            appendLine("version=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("sdk=${Build.VERSION.SDK_INT}")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("---")
            append(stackTraceOf(throwable))
        }
        runCatching { file.writeText(body, Charsets.UTF_8) }
        trimOld()
    }

    private fun trimOld() {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        if (files.size <= MAX_FILES) return
        files.drop(MAX_FILES).forEach { it.delete() }
    }

    private fun isUnderDir(file: File): Boolean {
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return false
        val root = runCatching { dir.canonicalFile }.getOrNull() ?: return false
        return canonical.path.startsWith(root.path)
    }

    private fun stackTraceOf(t: Throwable): String {
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        return sw.toString()
    }

    companion object {
        private const val DIR_NAME = "crash_reports"
        private const val MAX_FILES = 10
        private val FILE_TIME_FMT = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        }
    }
}
