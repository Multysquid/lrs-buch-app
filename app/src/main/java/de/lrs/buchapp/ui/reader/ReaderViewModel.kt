package de.lrs.buchapp.ui.reader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.lrs.buchapp.LrsApp
import de.lrs.buchapp.data.Book
import de.lrs.buchapp.data.ReadingSession
import de.lrs.buchapp.data.Rewards
import de.lrs.buchapp.epub.TextSplitter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ReaderState(
    val loading: Boolean = true,
    val error: String? = null,
    val book: Book? = null,
    val words: List<String> = emptyList(),
    val index: Int = 0,
    val sessionWords: Int = 0,
    val sessionMillis: Long = 0,
    val todayWordsBefore: Int = 0,
    val finished: Boolean = false,
    val celebration: String? = null,
    /** Schnelle Wörter am Stück (schneller als am letzten Lesetag). */
    val combo: Int = 0,
    val sessionFastWords: Int = 0,
    val sessionBestCombo: Int = 0,
    val sessionStars: Int = 0,
    val todayStarsBefore: Int = 0,
    /** Tempo vom letzten Lesetag, null = noch kein Vortag. */
    val baselineWpm: Double? = null,
) {
    val todayStars: Int get() = todayStarsBefore + sessionStars

    val currentWord: String get() = words.getOrNull(index).orEmpty()
    val progress: Float get() = if (words.isEmpty()) 0f else (index + 1) / words.size.toFloat()
    val sessionWpm: Double get() = if (sessionMillis < 5_000) 0.0 else sessionWords / (sessionMillis / 60_000.0)
    val todayWords: Int get() = todayWordsBefore + sessionWords

    /** Bisher gelesener Teil des aktuellen Satzes (höchstens 20 Wörter zurück). */
    val sentenceSoFar: List<String>
        get() {
            if (words.isEmpty()) return emptyList()
            var start = index
            while (start > 0 && index - start < 20 && !TextSplitter.endsSentence(words[start - 1])) start--
            return words.subList(start, index + 1)
        }
}

class ReaderViewModel(app: Application, private val bookId: Long) : AndroidViewModel(app) {
    private val lrs = app as LrsApp
    private val repo = lrs.repository
    val settings = lrs.settings.state

    private val _state = MutableStateFlow(ReaderState())
    val state = _state.asStateFlow()

    private var sessionStart = 0L
    private var lastTapAt = 0L
    private var goalCelebrated = false
    private var targetMs = Rewards.targetMillisPerWord(null)
    val speaker = lrs.speaker

    init {
        speaker.warmUp()
        viewModelScope.launch {
            val book = repo.getBook(bookId)
            if (book == null) {
                _state.update { it.copy(loading = false, error = "Buch nicht gefunden.") }
                return@launch
            }
            val words = runCatching { repo.loadWords(book) }.getOrElse {
                _state.update { s -> s.copy(loading = false, error = "Buchdatei konnte nicht gelesen werden.") }
                return@launch
            }
            val today = LocalDate.now()
            val zone = ZoneId.systemDefault()
            val allSessions = repo.sessions.first()
            val todaySessions = allSessions
                .filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() == today }
            val todayBefore = todaySessions.sumOf { it.words }
            val baseline = Rewards.baselineWpm(allSessions, today, zone)
            targetMs = Rewards.targetMillisPerWord(baseline)
            goalCelebrated = todayBefore >= settings.value.dailyGoalWords
            _state.update {
                it.copy(
                    loading = false,
                    book = book,
                    words = words,
                    index = book.position.coerceIn(0, (words.size - 1).coerceAtLeast(0)),
                    todayWordsBefore = todayBefore,
                    todayStarsBefore = todaySessions.sumOf { it.stars },
                    baselineWpm = baseline,
                    finished = book.finishedAt != null && book.position >= words.size - 1,
                )
            }
            resumeTiming()
        }
    }

    /** Startet die Zeitmessung neu (z. B. nach Rückkehr in die App). */
    fun resumeTiming() {
        val now = System.currentTimeMillis()
        if (sessionStart == 0L) sessionStart = now
        lastTapAt = now
    }

    fun next() {
        val s = _state.value
        if (s.words.isEmpty() || s.finished) return
        val now = System.currentTimeMillis()
        val rawGap = now - lastTapAt
        // Lange Pausen (über 10 Sekunden) zählen nur mit 10 Sekunden, damit Unterbrechungen
        // die Lesegeschwindigkeit nicht verfälschen.
        val gap = rawGap.coerceIn(0, MAX_GAP_MS)
        lastTapAt = now
        if (sessionStart == 0L) sessionStart = now

        val isLast = s.index >= s.words.size - 1
        val newIndex = if (isLast) s.index else s.index + 1

        // Tempo-Combo: schneller als am letzten Lesetag, aber nicht bloß durchgetippt.
        val fast = Rewards.isFast(rawGap, targetMs)
        val combo = if (fast) s.combo + 1 else 0
        var stars = Rewards.comboStars(combo)
        val wordStars = Rewards.wordMilestonesCrossed(s.todayWords, s.todayWords + 1)
        stars += wordStars

        val newState = s.copy(
            index = newIndex,
            sessionWords = s.sessionWords + 1,
            sessionMillis = s.sessionMillis + gap,
            finished = isLast,
            combo = combo,
            sessionFastWords = s.sessionFastWords + if (fast) 1 else 0,
            sessionBestCombo = maxOf(s.sessionBestCombo, combo),
            sessionStars = s.sessionStars + stars,
        )
        var celebration: String? = null
        if (Rewards.comboStars(combo) > 0) {
            celebration = "⚡ $combo Wörter am Stück schneller als ${if (s.baselineWpm == null) "das Starttempo" else "gestern"}! +${Rewards.comboStars(combo)} ⭐"
        }
        if (wordStars > 0) {
            celebration = "📖 ${newState.todayWords} Wörter heute! +$wordStars ⭐"
        }
        if (!goalCelebrated && newState.todayWords >= settings.value.dailyGoalWords) {
            goalCelebrated = true
            celebration = "🎯 Tagesziel erreicht! Deine Serie ist gesichert 🔥"
        }
        if (isLast) celebration = "🎉 Geschafft! Du hast das Buch zu Ende gelesen."
        _state.value = newState.copy(celebration = celebration ?: s.celebration)

        if (settings.value.autoRead && !isLast) speaker.speak(newState.currentWord)

        viewModelScope.launch {
            repo.savePosition(bookId, newIndex)
            if (isLast) repo.markFinished(bookId)
        }
    }

    fun speakCurrent() = speaker.speak(_state.value.currentWord)
    fun downloadVoice() = speaker.downloadVoice()
    fun toggleAutoRead() = lrs.settings.update { it.copy(autoRead = !it.autoRead) }

    fun previous() {
        // Zurückgehen beendet die Combo, damit sie nicht mit schon gelesenen Wörtern wächst.
        _state.update { if (it.index > 0) it.copy(index = it.index - 1, finished = false, combo = 0) else it }
        viewModelScope.launch { repo.savePosition(bookId, _state.value.index) }
    }

    fun restart() {
        _state.update { it.copy(index = 0, finished = false) }
        viewModelScope.launch { repo.savePosition(bookId, 0) }
    }

    fun dismissCelebration() = _state.update { it.copy(celebration = null) }

    fun changeFontSize(delta: Int) = lrs.settings.update {
        it.copy(fontSizeSp = (it.fontSizeSp + delta).coerceIn(24, 120))
    }

    fun toggleContext() = lrs.settings.update { it.copy(showContext = !it.showContext) }
    fun toggleDark() = lrs.settings.update { it.copy(darkReader = !it.darkReader) }

    /** Speichert die laufende Sitzung (beim Verlassen oder Pausieren der App). */
    fun flushSession() {
        val s = _state.value
        if (s.sessionWords > 0) {
            val session = ReadingSession(
                bookId = bookId,
                startedAt = sessionStart,
                endedAt = System.currentTimeMillis(),
                words = s.sessionWords,
                activeMillis = s.sessionMillis,
                fastWords = s.sessionFastWords,
                bestCombo = s.sessionBestCombo,
                stars = s.sessionStars,
            )
            lrs.appScope.launch {
                repo.saveSession(session)
                repo.savePosition(bookId, s.index)
            }
            _state.update {
                it.copy(
                    todayWordsBefore = it.todayWordsBefore + it.sessionWords,
                    todayStarsBefore = it.todayStarsBefore + it.sessionStars,
                    sessionWords = 0,
                    sessionMillis = 0,
                    sessionFastWords = 0,
                    sessionBestCombo = 0,
                    sessionStars = 0,
                    combo = 0,
                )
            }
        }
        sessionStart = 0L
    }

    override fun onCleared() {
        flushSession()
        speaker.stop()
        super.onCleared()
    }

    companion object {
        const val MAX_GAP_MS = 10_000L
    }
}
