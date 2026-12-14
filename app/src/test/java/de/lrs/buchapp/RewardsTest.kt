package de.lrs.buchapp

import de.lrs.buchapp.data.ProgressCalculator
import de.lrs.buchapp.data.ReadingSession
import de.lrs.buchapp.data.Rewards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class RewardsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 14)

    private fun session(daysAgo: Long, words: Int, minutes: Double, fast: Int = 0, stars: Int = 0, combo: Int = 0): ReadingSession {
        val start = today.minusDays(daysAgo).atTime(12, 0).toInstant(zone).toEpochMilli()
        return ReadingSession(
            bookId = 1, startedAt = start, endedAt = start, words = words,
            activeMillis = (minutes * 60_000).toLong(), fastWords = fast, bestCombo = combo, stars = stars,
        )
    }

    @Test
    fun baselineUsesLastReadingDayBeforeToday() {
        val s = listOf(session(3, 100, 2.0), session(2, 120, 2.0), session(0, 500, 1.0))
        assertEquals(60.0, Rewards.baselineWpm(s, today, zone)!!, 0.01)
        assertNull(Rewards.baselineWpm(listOf(session(0, 100, 1.0)), today, zone))
    }

    @Test
    fun fastWordsNeedRealReading() {
        val target = Rewards.targetMillisPerWord(60.0) // 1000 ms pro Wort
        assertEquals(1000L, target)
        assertTrue(Rewards.isFast(800, target))
        assertFalse(Rewards.isFast(1200, target))
        assertFalse(Rewards.isFast(50, target)) // bloßes Durchtippen zählt nicht
    }

    @Test
    fun milestones() {
        assertEquals(1, Rewards.comboStars(10))
        assertEquals(0, Rewards.comboStars(11))
        assertEquals(1, Rewards.wordMilestonesCrossed(99, 100))
        assertEquals(0, Rewards.wordMilestonesCrossed(100, 101))
    }

    @Test
    fun turboStreakAndStarsInOverview() {
        val s = listOf(
            session(2, 200, 4.0, fast = 40, stars = 3, combo = 12),
            session(1, 200, 4.0, fast = 31, stars = 2, combo = 30),
            session(0, 50, 1.0, fast = 5, stars = 1, combo = 5),
        )
        val o = ProgressCalculator.compute(s, 0, 300, today, zone)
        assertEquals(2, o.turboStreak) // heute noch kein Turbo-Tag, Serie hält bis gestern
        assertEquals(6, o.totalStars)
        assertEquals(1, o.todayStars)
        assertEquals(30, o.bestCombo)
        assertEquals(5, o.todayFastWords)
    }
}
