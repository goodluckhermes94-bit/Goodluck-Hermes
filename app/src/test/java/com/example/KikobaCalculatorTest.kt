package com.example

import com.example.core.KikobaCalculator
import com.example.core.TzsFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KikobaCalculatorTest {

    @Test
    fun foundingMembers_containsAllTwelveRequiredNames() {
        val names = KikobaCalculator.FOUNDING_MEMBERS.map { it.second.second }
        assertEquals(12, names.size)
        val expected = listOf(
            "Agape", "Bahati", "Daniel Peter", "Daniel Urio",
            "Darya Daniel", "Diana", "Goodluck", "Jenipher",
            "John", "Laura", "Perpetua", "Walter",
        )
        assertEquals(expected, names)
    }

    @Test
    fun lateFineCalculation_onTimeIsZero() {
        val deadline = 1_700_000_000_000L
        val (days, fine) = KikobaCalculator.calculateLateFineTzs(deadline, deadline - 1000L, 500L)
        assertEquals(0, days)
        assertEquals(0L, fine)
    }

    @Test
    fun lateFineCalculation_oneMinuteLateIsOneDay500Tzs() {
        val deadline = 1_700_000_000_000L
        val (days, fine) = KikobaCalculator.calculateLateFineTzs(deadline, deadline + 60_000L, 500L)
        assertEquals(1, days)
        assertEquals(500L, fine)
    }

    @Test
    fun lateFineCalculation_threeDaysLateIs1500Tzs() {
        val deadline = 1_700_000_000_000L
        val (days, fine) = KikobaCalculator.calculateLateFineTzs(
            deadline,
            deadline + 2L * KikobaCalculator.MS_PER_DAY + 3600_000L,
            500L,
        )
        assertEquals(3, days)
        assertEquals(1500L, fine)
    }

    @Test
    fun loanPayableCalculation_appliesInterestAccurately() {
        assertEquals(100_000L, KikobaCalculator.calculateTotalLoanPayable(100_000L, 0.0))
        assertEquals(110_000L, KikobaCalculator.calculateTotalLoanPayable(100_000L, 10.0))
    }

    @Test
    fun deterministicIds_preventDuplicatesAndSatisfyRuleRegex() {
        val id = KikobaCalculator.deterministicContributionId("2026-W51", "m_01_agape")
        assertEquals("2026-W51_m_01_agape", id)
        assertTrue(id.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
    }

    @Test
    fun tzsFormatter_formatsWithCommas() {
        assertEquals("TZS 5,000", TzsFormatter.format(5_000L))
        assertEquals("TZS 125,000", TzsFormatter.format(125_000L))
    }
}
