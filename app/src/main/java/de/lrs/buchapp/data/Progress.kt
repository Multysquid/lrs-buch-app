package de.lrs.buchapp.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayStat(
    val date: LocalDate,
    val words: Int,
    val activeMillis: Long,
) {
    val wpm: Double get() = if (activeMillis <= 0) 0.0 else words / (activeMillis / 60_000.0)
}

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val unlocked: Boolean,
    /** Fortschritt 0..1 bis zum Freischalten. */
    val progress: Float,
)

data class Overview(
    val totalWords: Int,
    val totalMillis: Long,
    val averageWpm: Double,
    val bestSessionWpm: Double,
    val sessionCount: Int,
    val todayWords: Int,
    val dailyGoal: Int,
    val currentStreak: Int,
    val longestStreak: Int,
    val level: Int,
    val xpInLevel: Int,
    val xpForNextLevel: Int,
    val days: List<DayStat>,
    val achievements: List<Achievement>,
) {
    val goalProgress: Float get() = (todayWords / dailyGoal.toFloat()).coerceIn(0f, 1f)
    val goalReached: Boolean get() = todayWords >= dailyGoal
}

/** Berechnet Statistik, Streaks, Level und Abzeichen aus den gespeicherten Sitzungen. */
object ProgressCalculator {

    /** Ein Tag zählt für die Serie, sobald das Tagesziel erreicht ist. */
    fun compute(
        sessions: List<ReadingSession>,
        finishedBooks: Int,
        dailyGoal: Int,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Overview {
        val byDay = sessions.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .mapValues { (date, list) -> DayStat(date, list.sumOf { it.words }, list.sumOf { it.activeMillis }) }
        val days = byDay.values.sortedBy { it.date }

        val totalWords = sessions.sumOf { it.words }
        val totalMillis = sessions.sumOf { it.activeMillis }
        val avgWpm = if (totalMillis > 0) totalWords / (totalMillis / 60_000.0) else 0.0
        // Sehr kurze Sitzungen verfälschen den Rekord, daher erst ab 20 Wörtern.
        val best = sessions.filter { it.words >= 20 }.maxOfOrNull { it.wpm } ?: 0.0

        val goalDays = byDay.filterValues { it.words >= dailyGoal }.keys
        val current = currentStreak(goalDays, today)
        val longest = longestStreak(goalDays)

        val (level, xpIn, xpNext) = level(totalWords)

        val todayWords = byDay[today]?.words ?: 0
        val achievements = achievements(totalWords, longest, best, finishedBooks, sessions.size, goalDays.size)

        return Overview(
            totalWords = totalWords,
            totalMillis = totalMillis,
            averageWpm = avgWpm,
            bestSessionWpm = best,
            sessionCount = sessions.size,
            todayWords = todayWords,
            dailyGoal = dailyGoal,
            currentStreak = current,
            longestStreak = longest,
            level = level,
            xpInLevel = xpIn,
            xpForNextLevel = xpNext,
            days = days,
            achievements = achievements,
        )
    }

    /** Serie bis heute; ist heute noch offen, zählt die Serie bis gestern weiter. */
    fun currentStreak(goalDays: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in goalDays) today else today.minusDays(1)
        var count = 0
        while (day in goalDays) {
            count++
            day = day.minusDays(1)
        }
        return count
    }

    fun longestStreak(goalDays: Set<LocalDate>): Int {
        var longest = 0
        for (d in goalDays) {
            if (d.minusDays(1) in goalDays) continue
            var len = 0
            var x = d
            while (x in goalDays) { len++; x = x.plusDays(1) }
            longest = maxOf(longest, len)
        }
        return longest
    }

    /** 1 XP pro Wort. Jedes Level braucht 250 XP mehr als das vorige (500, 750, 1000 …). */
    fun level(xp: Int): Triple<Int, Int, Int> {
        var level = 1
        var remaining = xp
        var needed = 500
        while (remaining >= needed) {
            remaining -= needed
            level++
            needed += 250
        }
        return Triple(level, remaining, needed)
    }

    private fun achievements(
        totalWords: Int,
        longestStreak: Int,
        bestWpm: Double,
        finishedBooks: Int,
        sessions: Int,
        goalDays: Int,
    ): List<Achievement> {
        fun a(id: String, emoji: String, title: String, desc: String, value: Double, target: Double) =
            Achievement(id, title, desc, emoji, value >= target, (value / target).toFloat().coerceIn(0f, 1f))
        return listOf(
            a("first_word", "👣", "Erster Schritt", "Lies dein erstes Wort.", totalWords.toDouble(), 1.0),
            a("words_1k", "📖", "Bücherwurm", "Lies insgesamt 1.000 Wörter.", totalWords.toDouble(), 1_000.0),
            a("words_10k", "📚", "Leseratte", "Lies insgesamt 10.000 Wörter.", totalWords.toDouble(), 10_000.0),
            a("words_50k", "🏰", "Bibliothekar", "Lies insgesamt 50.000 Wörter.", totalWords.toDouble(), 50_000.0),
            a("words_100k", "🐉", "Wortdrache", "Lies insgesamt 100.000 Wörter.", totalWords.toDouble(), 100_000.0),
            a("goal_1", "🎯", "Ziel erreicht", "Schaffe zum ersten Mal dein Tagesziel.", goalDays.toDouble(), 1.0),
            a("streak_3", "🔥", "Warmgelaufen", "Erreiche 3 Tage hintereinander dein Tagesziel.", longestStreak.toDouble(), 3.0),
            a("streak_7", "⚡", "Eine Woche dran", "7 Tage Serie.", longestStreak.toDouble(), 7.0),
            a("streak_30", "🏆", "Monatsmeister", "30 Tage Serie.", longestStreak.toDouble(), 30.0),
            a("sessions_10", "⏱️", "Dranbleiber", "Schließe 10 Lesesitzungen ab.", sessions.toDouble(), 10.0),
            a("wpm_100", "🚀", "Schnellleser", "Lies eine Sitzung mit 100 Wörtern pro Minute.", bestWpm, 100.0),
            a("wpm_200", "🌠", "Turbo", "Lies eine Sitzung mit 200 Wörtern pro Minute.", bestWpm, 200.0),
            a("book_1", "🥇", "Durchgelesen", "Lies ein ganzes Buch bis zum Ende.", finishedBooks.toDouble(), 1.0),
            a("book_5", "👑", "Vielleser", "Lies 5 Bücher bis zum Ende.", finishedBooks.toDouble(), 5.0),
        )
    }
}
