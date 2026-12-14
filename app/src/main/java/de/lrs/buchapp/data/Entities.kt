package de.lrs.buchapp.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    /** Dateiname der Wortliste im internen Speicher (filesDir/books). */
    val fileName: String,
    val totalWords: Int,
    /** Index des aktuell angezeigten Wortes. */
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long? = null,
    val finishedAt: Long? = null,
) {
    val progress: Float get() = if (totalWords == 0) 0f else (position + 1).coerceAtMost(totalWords) / totalWords.toFloat()
}

@Entity(
    tableName = "sessions",
    foreignKeys = [ForeignKey(
        entity = Book::class,
        parentColumns = ["id"],
        childColumns = ["bookId"],
        onDelete = ForeignKey.SET_NULL,
    )],
    indices = [Index("bookId"), Index("startedAt")],
)
data class ReadingSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long?,
    val startedAt: Long,
    val endedAt: Long,
    /** Anzahl der in dieser Sitzung weitergetippten Wörter. */
    val words: Int,
    /** Aktive Lesezeit in Millisekunden (lange Pausen werden nicht mitgezählt). */
    val activeMillis: Long,
    /** Wörter, die schneller als das Tempo von gestern gelesen wurden. */
    val fastWords: Int = 0,
    /** Längste Folge schneller Wörter am Stück. */
    val bestCombo: Int = 0,
    /** In dieser Sitzung verdiente Sterne. */
    val stars: Int = 0,
) {
    val wpm: Double get() = if (activeMillis <= 0) 0.0 else words / (activeMillis / 60_000.0)
}
