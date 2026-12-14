package de.lrs.buchapp

import android.app.Application
import de.lrs.buchapp.data.AppDatabase
import de.lrs.buchapp.data.BookRepository
import de.lrs.buchapp.data.SettingsStore
import de.lrs.buchapp.tts.WordSpeaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LrsApp : Application() {
    /** Für Schreibvorgänge, die das Schließen eines Bildschirms überleben sollen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { AppDatabase.create(this) }
    val repository by lazy { BookRepository(this, database) }
    val settings by lazy { SettingsStore(this) }
    val speaker by lazy { WordSpeaker(this) }
}
