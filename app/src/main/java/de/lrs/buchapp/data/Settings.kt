package de.lrs.buchapp.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReaderSettings(
    val fontSizeSp: Int = 48,
    val showContext: Boolean = true,
    val dailyGoalWords: Int = 300,
    val darkReader: Boolean = false,
    /** Jedes neue Wort automatisch vorlesen. */
    val autoRead: Boolean = false,
)

/** Einfache Einstellungen auf Basis von SharedPreferences. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("einstellungen", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<ReaderSettings> = _state.asStateFlow()

    private fun load() = ReaderSettings(
        fontSizeSp = prefs.getInt("fontSize", 48),
        showContext = prefs.getBoolean("showContext", true),
        dailyGoalWords = prefs.getInt("dailyGoal", 300),
        darkReader = prefs.getBoolean("darkReader", false),
        autoRead = prefs.getBoolean("autoRead", false),
    )

    fun update(transform: (ReaderSettings) -> ReaderSettings) {
        val new = transform(_state.value)
        prefs.edit()
            .putInt("fontSize", new.fontSizeSp)
            .putBoolean("showContext", new.showContext)
            .putInt("dailyGoal", new.dailyGoalWords)
            .putBoolean("darkReader", new.darkReader)
            .putBoolean("autoRead", new.autoRead)
            .apply()
        _state.value = new
    }
}
