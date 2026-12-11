package com.ngaair.client.ui.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

private val ZONE_CN: ZoneId = ZoneId.of("Asia/Shanghai")
private val FMT_HMS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val FMT_YMD_HMS: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** 列表 / 历史：今天/昨天/前天 + 时分；更早显示具体时间。 */
fun formatTopicTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val dayDiff = calendarDayDiff(epochSec)
    val hm = formatHm(epochSec)
    return when (dayDiff) {
        0 -> "今天 $hm"
        1 -> "昨天 $hm"
        2 -> "前天 $hm"
        else -> formatYmd(epochSec)
    }
}

/** 详情楼层时间：近时相对；24h 内跨日用昨天；同年无年；跨年带年。 */
fun formatPostDetailTime(epochSec: Long, fallback: String = ""): String {
    if (epochSec <= 0L) return fallback
    val nowSec = System.currentTimeMillis() / 1000
    val delta = nowSec - epochSec
    if (delta < 60) return "刚刚"
    if (delta < 3600) return "${delta / 60}分钟前"
    if (delta < 86_400) {
        return if (calendarDayDiff(epochSec) == 1) {
            "昨天 ${formatHm(epochSec)}"
        } else {
            "${delta / 3600}小时前"
        }
    }
    return if (sameCalendarYear(epochSec)) {
        formatMdHm(epochSec)
    } else {
        formatYmdHm(epochSec)
    }
}

/**
 * 消息 / 通知相对时间（秒）：刚刚 / n 分钟前 / n 小时前 / n 天前 / MM-dd。
 * 私信列表与互动通知共用，避免两处各写一份。
 */
fun formatRelativeTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val now = System.currentTimeMillis() / 1000
    val delta = now - epochSec
    return when {
        delta < 60 -> "刚刚"
        delta < 3600 -> "${delta / 60} 分钟前"
        delta < 86_400 -> "${delta / 3600} 小时前"
        delta < 86_400 * 7 -> "${delta / 86_400} 天前"
        else -> {
            val cal = Calendar.getInstance()
            cal.timeInMillis = epochSec * 1000L
            String.format(
                Locale.CHINA,
                "%02d-%02d",
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH),
            )
        }
    }
}

/** 签到等：东八区时钟 HH:mm:ss（毫秒时间戳）。 */
fun formatClockHms(millis: Long): String {
    if (millis <= 0L) return ""
    return Instant.ofEpochMilli(millis).atZone(ZONE_CN).format(FMT_HMS)
}

/** 崩溃报告等：东八区 yyyy-MM-dd HH:mm:ss（毫秒时间戳）。 */
fun formatYmdHms(millis: Long): String {
    if (millis <= 0L) return ""
    return Instant.ofEpochMilli(millis).atZone(ZONE_CN).format(FMT_YMD_HMS)
}

/** 按本地日历日差：0=今天，1=昨天，2=前天；未来日按 0。 */
private fun calendarDayDiff(epochSec: Long): Int {
    val cal = Calendar.getInstance()
    val todayStart = startOfDayMillis(cal)
    cal.timeInMillis = epochSec * 1000L
    val thenStart = startOfDayMillis(cal)
    val diff = ((todayStart - thenStart) / 86_400_000L).toInt()
    return if (diff < 0) 0 else diff
}

private fun sameCalendarYear(epochSec: Long): Boolean {
    val cal = Calendar.getInstance()
    val thisYear = cal.get(Calendar.YEAR)
    cal.timeInMillis = epochSec * 1000L
    return cal.get(Calendar.YEAR) == thisYear
}

private fun startOfDayMillis(cal: Calendar): Long {
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun formatHm(epochSec: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = epochSec * 1000L
    return String.format(
        Locale.CHINA,
        "%02d:%02d",
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE),
    )
}

private fun formatMdHm(epochSec: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = epochSec * 1000L
    return String.format(
        Locale.CHINA,
        "%d-%d %02d:%02d",
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE),
    )
}

private fun formatYmd(epochSec: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = epochSec * 1000L
    return String.format(
        Locale.CHINA,
        "%d-%d-%d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
    )
}

private fun formatYmdHm(epochSec: Long): String {
    val cal = Calendar.getInstance()
    cal.timeInMillis = epochSec * 1000L
    return String.format(
        Locale.CHINA,
        "%d-%d-%d %02d:%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE),
    )
}
