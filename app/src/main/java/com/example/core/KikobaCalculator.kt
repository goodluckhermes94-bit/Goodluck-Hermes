package com.example.core

import java.util.Calendar
import kotlin.math.ceil

data class SundayCycle(
    val cycleWeek: String,
    val label: String,
    val sundayDateMs: Long,
    val deadlineMs: Long,
)

object KikobaCalculator {
    const val DEFAULT_CONTRIBUTION_TZS = 5_000L
    const val DEFAULT_FINE_PER_DAY_TZS = 500L
    const val DEFAULT_DEADLINE_HOUR_EAT = 18
    const val MS_PER_DAY = 86_400_000L
    const val UNLINKED_UID = "unlinked"

    val FOUNDING_MEMBERS = listOf(
        "m_01_agape" to ("KB-01" to "Agape"),
        "m_02_bahati" to ("KB-02" to "Bahati"),
        "m_03_daniel_peter" to ("KB-03" to "Daniel Peter"),
        "m_04_daniel_urio" to ("KB-04" to "Daniel Urio"),
        "m_05_darya_daniel" to ("KB-05" to "Darya Daniel"),
        "m_06_diana" to ("KB-06" to "Diana"),
        "m_07_goodluck" to ("KB-07" to "Goodluck"),
        "m_08_jenipher" to ("KB-08" to "Jenipher"),
        "m_09_john" to ("KB-09" to "John"),
        "m_10_laura" to ("KB-10" to "Laura"),
        "m_11_perpetua" to ("KB-11" to "Perpetua"),
        "m_12_walter" to ("KB-12" to "Walter"),
    )

    fun currentAndRecentSundays(count: Int = 8, deadlineHour: Int = DEFAULT_DEADLINE_HOUR_EAT, nowMs: Long = System.currentTimeMillis()): List<SundayCycle> {
        val cal = Calendar.getInstance(TzsFormatter.eatTimeZone)
        cal.timeInMillis = nowMs
        // Move to most recent Sunday (or today if today is Sunday)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val daysSinceSunday = if (dayOfWeek == Calendar.SUNDAY) 0 else dayOfWeek - Calendar.SUNDAY
        cal.add(Calendar.DAY_OF_YEAR, -daysSinceSunday)
        cal.set(Calendar.HOUR_OF_DAY, deadlineHour)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        return (0 until count).map { offset ->
            val weekCal = cal.clone() as Calendar
            weekCal.add(Calendar.WEEK_OF_YEAR, -offset)
            val deadlineMs = weekCal.timeInMillis
            val year = weekCal.get(Calendar.YEAR)
            val weekOfYear = weekCal.get(Calendar.WEEK_OF_YEAR)
            val cycleWeek = String.format("%d-W%02d", year, weekOfYear)
            SundayCycle(
                cycleWeek = cycleWeek,
                label = "Sun ${TzsFormatter.formatShortDate(deadlineMs)}",
                sundayDateMs = deadlineMs,
                deadlineMs = deadlineMs,
            )
        }
    }

    fun calculateLateDays(deadlineMs: Long, referenceTimeMs: Long): Int {
        if (referenceTimeMs <= deadlineMs) return 0
        val diff = referenceTimeMs - deadlineMs
        return ceil(diff.toDouble() / MS_PER_DAY.toDouble()).toInt().coerceAtLeast(1)
    }

    fun calculateLateFineTzs(
        deadlineMs: Long,
        referenceTimeMs: Long,
        finePerDayTzs: Long = DEFAULT_FINE_PER_DAY_TZS,
    ): Pair<Int, Long> {
        val daysLate = calculateLateDays(deadlineMs, referenceTimeMs)
        return daysLate to (daysLate.toLong() * finePerDayTzs)
    }

    fun calculateTotalLoanPayable(principalTzs: Long, interestRatePct: Double): Long {
        if (principalTzs <= 0L) return 0L
        if (interestRatePct <= 0.0) return principalTzs
        val interest = Math.round(principalTzs.toDouble() * (interestRatePct / 100.0))
        return principalTzs + interest
    }

    fun deterministicContributionId(cycleWeek: String, memberId: String): String =
        "${cycleWeek}_${memberId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    fun deterministicLateFineId(cycleWeek: String, memberId: String): String =
        "late_${cycleWeek}_${memberId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "item" }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
        }
    }
}
