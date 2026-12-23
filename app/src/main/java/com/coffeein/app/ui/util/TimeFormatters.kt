package com.coffeein.app.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

object TimeFormatters {
    private val hmFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val monthDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")
    private val fullDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

    fun formatClock(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(hmFormatter)
    }

    fun formatRelativeClock(
        targetMillis: Long,
        referenceMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val targetZdt = Instant.ofEpochMilli(targetMillis).atZone(zoneId)
        val refDate = Instant.ofEpochMilli(referenceMillis).atZone(zoneId).toLocalDate()
        val dayDiff = ChronoUnit.DAYS.between(refDate, targetZdt.toLocalDate())
        val hm = targetZdt.format(hmFormatter)
        return when (dayDiff) {
            0L -> hm
            1L -> "明日 $hm"
            -1L -> "昨日 $hm"
            else -> "${targetZdt.format(monthDayFormatter)} $hm"
        }
    }

    fun formatDayHeader(date: LocalDate, today: LocalDate, compact: Boolean = false): String {
        val relative = when (ChronoUnit.DAYS.between(today, date)) {
            0L -> "今天"
            -1L -> "昨天"
            1L -> "明天"
            else -> return date.format(fullDateFormatter)
        }
        return if (compact) relative else "$relative · ${date.format(monthDayFormatter)}"
    }

    fun formatDurationBetween(fromMillis: Long, toMillis: Long): String {
        val totalMin = abs(toMillis - fromMillis) / 60_000L
        val hours = totalMin / 60
        val minutes = totalMin % 60
        return when {
            hours == 0L -> "${minutes.coerceAtLeast(1)} 分钟"
            minutes == 0L -> "$hours 小时"
            else -> "$hours 小时 $minutes 分"
        }
    }
}
