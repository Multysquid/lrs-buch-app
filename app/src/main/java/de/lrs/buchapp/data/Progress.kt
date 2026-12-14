package de.lrs.buchapp.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayStat(
    val date: LocalDate,
    val words: Int,
    val activeMillis: Long,
    val fastWords: Int = 0,
    val stars: Int = 0,
    val bestCombo: Int = 0,
) {
    /** Turbo-Tag: genug Wörter schneller als am Vortag gelesen. */
    val isTurboDay: Boolean get() = fastWords >= Rewards.TURBO_DAY_FAST_WORDS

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
    val totalStars: Int = 0,
    val todayStars: Int = 0,
    val bestCombo: Int = 0,
    val todayFastWords: Int = 0,
    val turboStreak: Int = 0,
    val longestTurboStreak: Int = 0,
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
            .mapValues { (date, list) ->
                DayStat(
                    date = date,
                    words = list.sumOf { it.words },
                    activeMillis = list.sumOf { it.activeMillis },
                    fastWords = list.sumOf { it.fastWords },
                    stars = list.sumOf { it.stars },
                    bestCombo = list.maxOf { it.bestCombo },
                )
            }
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
        val turboDays = byDay.filterValues { it.isTurboDay }.keys
        val turboCurrent = currentStreak(turboDays, today)
        val turboLongest = longestStreak(turboDays)
        val totalStars = sessions.sumOf { it.stars }
        val bestCombo = sessions.maxOfOrNull { it.bestCombo } ?: 0
        val achievements = achievements(totalWords, longest, best, finishedBooks, sessions.size, goalDays.size) +
            kidAchievements(bestCombo, totalStars, turboLongest)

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
            totalStars = totalStars,
            todayStars = byDay[today]?.stars ?: 0,
            bestCombo = bestCombo,
            todayFastWords = byDay[today]?.fastWords ?: 0,
            turboStreak = turboCurrent,
            longestTurboStreak = turboLongest,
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

    private fun kidAchievements(bestCombo: Int, totalStars: Int, turboLongest: Int): List<Achievement> {
        fun a(id: String, emoji: String, title: String, desc: String, value: Int, target: Int) =
            Achievement(id, title, desc, emoji, value >= target, (value / target.toFloat()).coerceIn(0f, 1f))
        return listOf(
            a("combo_10", "⚡", "Blitzstart", "Lies 10 Wörter am Stück schneller als gestern.", bestCombo, 10),
            a("combo_50", "🌩️", "Gewitter", "Schaffe eine 50er-Combo.", bestCombo, 50),
            a("combo_100", "🦸", "Superheld", "Schaffe eine 100er-Combo.", bestCombo, 100),
            a("stars_25", "⭐", "Sternsammler", "Sammle 25 Sterne.", totalStars, 25),
            a("stars_100", "🌟", "Sternenhimmel", "Sammle 100 Sterne.", totalStars, 100),
            a("stars_500", "🌌", "Galaxie", "Sammle 500 Sterne.", totalStars, 500),
            a("turbo_3", "🏎️", "Turbo-Serie", "3 Turbo-Tage hintereinander.", turboLongest, 3),
            a("turbo_7", "🚄", "Turbo-Woche", "7 Turbo-Tage hintereinander.", turboLongest, 7),
        )
    }
}

/**
 * Belohnungsregeln für Kinder:
 * - Ein Wort ist „schnell“, wenn es schneller als das Durchschnittstempo vom letzten Lesetag
 *   (normalerweise gestern) gelesen wurde. Schnelle Wörter am Stück ergeben eine Combo.
 * - Combo-Meilensteine und jede 100 Wörter am Tag bringen Sterne.
 * - Ein Turbo-Tag hat mindestens [TURBO_DAY_FAST_WORDS] schnelle Wörter; Turbo-Tage in Folge
 *   bilden die Turbo-Serie.
 */
object Rewards {
    const val TURBO_DAY_FAST_WORDS = 30
    const val WORD_MILESTONE_STEP = 100

    /** Unter dieser Zeit pro Wort wird nicht gelesen, sondern nur getippt. */
    const val MIN_READ_MS = 180L

    /** Tempo, wenn es noch keinen Vortag gibt. */
    const val DEFAULT_BASELINE_WPM = 30.0

    /** Combo-Länge -> Sterne */
    val COMBO_MILESTONES = linkedMapOf(10 to 1, 25 to 2, 50 to 3, 100 to 5, 200 to 10)

    /** Tempo des letzten Lesetags vor heute (mindestens 10 Wörter), sonst null. */
    fun baselineWpm(
        sessions: List<ReadingSession>,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Double? {
        val before = sessions.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate().isBefore(today) }
            .groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .filterValues { list -> list.sumOf { it.words } >= 10 }
        val lastDay = before.keys.maxOrNull() ?: return null
        val list = before.getValue(lastDay)
        val ms = list.sumOf { it.activeMillis }
        return if (ms <= 0) null else list.sumOf { it.words } / (ms / 60_000.0)
    }

    /** Zeit pro Wort, die unterboten werden muss. */
    fun targetMillisPerWord(baselineWpm: Double?): Long =
        (60_000.0 / (baselineWpm ?: DEFAULT_BASELINE_WPM)).toLong().coerceAtLeast(MIN_READ_MS + 1)

    fun isFast(gapMs: Long, targetMs: Long): Boolean = gapMs in MIN_READ_MS until targetMs

    /** Sterne für das Erreichen genau dieser Combo-Länge (0, wenn kein Meilenstein). */
    fun comboStars(combo: Int): Int = COMBO_MILESTONES[combo] ?: 0

    /** Anzahl überschrittener 100-Wörter-Meilensteine beim Schritt von [before] auf [after]. */
    fun wordMilestonesCrossed(before: Int, after: Int): Int =
        (after / WORD_MILESTONE_STEP - before / WORD_MILESTONE_STEP).coerceAtLeast(0)
}
