package com.example.aiquotawidget

import androidx.annotation.ColorRes
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

data class AgentQuota(
    val id: String,
    val name: String,
    val usagePercent: Int,
    val resetDay: DayOfWeek,
    val resetHour: Int,
    @ColorRes val colorRes: Int,
    val resetOverride: String? = null
) {
    /**
     * Uses a collector-provided reset label if available, otherwise computes a weekly countdown.
     */
    fun formatResetLabel(now: ZonedDateTime = ZonedDateTime.now()): String {
        if (!resetOverride.isNullOrBlank()) return resetOverride

        val dayLabel = when (resetDay) {
            DayOfWeek.MONDAY -> "월"
            DayOfWeek.TUESDAY -> "화"
            DayOfWeek.WEDNESDAY -> "수"
            DayOfWeek.THURSDAY -> "목"
            DayOfWeek.FRIDAY -> "금"
            DayOfWeek.SATURDAY -> "토"
            DayOfWeek.SUNDAY -> "일"
        }

        val candidate = now
            .with(TemporalAdjusters.nextOrSame(resetDay))
            .withHour(resetHour)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)

        val nextReset = if (candidate.isAfter(now)) candidate else candidate.plusWeeks(1)
        val hoursLeft = Duration.between(now, nextReset).toHours()
        val daysLeft = hoursLeft / 24
        val timeText = String.format("%02d:00", resetHour)

        return if (daysLeft == 0L) {
            "$dayLabel $timeText · ${hoursLeft}h"
        } else {
            "$dayLabel $timeText · D-$daysLeft"
        }
    }
}
