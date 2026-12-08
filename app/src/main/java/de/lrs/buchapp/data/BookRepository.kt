package de.lrs.buchapp.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import de.lrs.buchapp.epub.EpubParser
import de.lrs.buchapp.epub.ParsedBook
import de.lrs.buchapp.epub.TextSplitter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val db: AppDatabase,
) {
    private val booksDir = File(context.filesDir, "books").apply { mkdirs() }

    val books = db.books().observeAll()
    val sessions = db.sessions().observeAll()
    val finishedCount = db.books().observeFinishedCount()

    suspend fun getBook(id: Long) = db.books().get(id)

    /** Importiert ein EPUB (oder eine TXT-Datei) und speichert die Wortliste. */
    suspend fun import(uri: Uri): Book = withContext(Dispatchers.IO) {
        val displayName = queryName(uri) ?: "Unbenanntes Buch"
        val parsed: ParsedBook = context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Datei konnte nicht geöffnet werden." }
            if (displayName.endsWith(".txt", ignoreCase = true)) {
                ParsedBook(
                    title = displayName.removeSuffix(".txt").removeSuffix(".TXT"),
                    author = "",
                    words = TextSplitter.split(input.readBytes().toString(Charsets.UTF_8)),
                )
            } else {
                EpubParser.parse(input, fallbackTitle = displayName.substringBeforeLast('.'))
            }
        }
        require(parsed.words.isNotEmpty()) { "In diesem Buch wurde kein Text gefunden." }
        val fileName = UUID.randomUUID().toString() + ".txt"
        File(booksDir, fileName).writeText(parsed.words.joinToString("\n"))
        val book = Book(
            title = parsed.title,
            author = parsed.author,
            fileName = fileName,
            totalWords = parsed.words.size,
        )
        book.copy(id = db.books().insert(book))
    }

    suspend fun loadWords(book: Book): List<String> = withContext(Dispatchers.IO) {
        File(booksDir, book.fileName).readLines().filter { it.isNotEmpty() }
    }

    suspend fun savePosition(bookId: Long, position: Int) =
        db.books().updatePosition(bookId, position, System.currentTimeMillis())

    suspend fun markFinished(bookId: Long) = db.books().markFinished(bookId, System.currentTimeMillis())

    suspend fun saveSession(session: ReadingSession) {
        if (session.words > 0 && session.activeMillis > 0) db.sessions().insert(session)
    }

    suspend fun delete(book: Book) = withContext(Dispatchers.IO) {
        File(booksDir, book.fileName).delete()
        db.books().delete(book.id)
    }

    private fun queryName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
}
