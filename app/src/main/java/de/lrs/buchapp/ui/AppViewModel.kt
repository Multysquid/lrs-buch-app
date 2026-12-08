package de.lrs.buchapp.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.lrs.buchapp.LrsApp
import de.lrs.buchapp.data.Book
import de.lrs.buchapp.data.Overview
import de.lrs.buchapp.data.ProgressCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Gemeinsames ViewModel für Bibliothek, Statistik und Erfolge. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val lrs = app as LrsApp
    private val repo = lrs.repository
    val settings = lrs.settings.state

    val books: StateFlow<List<Book>> = repo.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val overview: StateFlow<Overview?> = combine(repo.sessions, repo.finishedCount, settings) { s, f, st ->
        ProgressCalculator.compute(s, f, st.dailyGoalWords)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _importing = MutableStateFlow(false)
    val importing = _importing.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun import(uri: Uri) {
        viewModelScope.launch {
            _importing.value = true
            runCatching { repo.import(uri) }
                .onSuccess { _message.value = "„${it.title}“ hinzugefügt (${it.totalWords.deFormat()} Wörter)" }
                .onFailure { _message.value = "Import fehlgeschlagen: ${it.message ?: "unbekannter Fehler"}" }
            _importing.value = false
        }
    }

    fun delete(book: Book) {
        viewModelScope.launch { repo.delete(book) }
    }

    fun setDailyGoal(words: Int) = lrs.settings.update { it.copy(dailyGoalWords = words) }

    fun consumeMessage() { _message.value = null }
}
