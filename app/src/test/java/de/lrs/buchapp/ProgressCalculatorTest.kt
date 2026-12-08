package de.lrs.buchapp

import de.lrs.buchapp.data.ProgressCalculator
import de.lrs.buchapp.data.ReadingSession
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ProgressCalculatorTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 8)

    private fun session(daysAgo: Long, words: Int, minutes: Double = 1.0): ReadingSession {
        val start = today.minusDays(daysAgo).atTime(12, 0).toInstant(zone).toEpochMilli()
        return ReadingSession(bookId = 1, startedAt = start, endedAt = start, words = words, activeMillis = (minutes * 60_000).toLong())
    }

    @Test
    fun streakCountsGoalDaysAndKeepsYesterday() {
        val s = listOf(session(1, 300), session(2, 300), session(3, 50), session(4, 400), session(5, 400), session(6, 400))
        val o = ProgressCalculator.compute(s, 0, 300, today, zone)
        assertEquals(2, o.currentStreak) // heute noch offen, gestern + vorgestern zählen
        assertEquals(3, o.longestStreak)
        assertEquals(0, o.todayWords)
    }

    @Test
    fun wpmAndLevel() {
        val o = ProgressCalculator.compute(listOf(session(0, 120, 2.0), session(0, 480, 2.0)), 0, 300, today, zone)
        assertEquals(150.0, o.averageWpm, 0.01)
        assertEquals(240.0, o.bestSessionWpm, 0.01)
        assertEquals(1, o.currentStreak)
        assertEquals(2, o.level) // 600 XP: Level 2 ab 500
        assertEquals(100, o.xpInLevel)
    }
}
